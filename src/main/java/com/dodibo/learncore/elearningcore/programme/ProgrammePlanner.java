package com.dodibo.learncore.elearningcore.programme;

import com.dodibo.learncore.elearningcore.ai.UserQuestionStatisticsRepository;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuiz;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuizRepository;
import com.dodibo.learncore.elearningcore.lesson.LessonRepository;
import com.dodibo.learncore.elearningcore.lesson.NextLessonFinder;
import com.dodibo.learncore.elearningcore.profile.dto.CategoryMastery;
import com.dodibo.learncore.elearningcore.programme.enums.ProgrammeItemType;
import com.dodibo.learncore.elearningcore.session.QuizQuestionPicker;
import com.dodibo.learncore.elearningcore.session.QuizQuestionRepository;
import com.dodibo.learncore.elearningcore.session.QuizSessionRepository;
import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.session.enums.TrainingMode;
import com.dodibo.learncore.student.Student;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Chooses the steps of a programme, in this order, until the student's daily time is used: the questions to
 * review, the weakest competency, the next lesson, the daily quiz.
 */
@Component
@RequiredArgsConstructor
class ProgrammePlanner {

    private static final int SECONDS_PER_QUESTION = 80; // the pace of the real exam: 15 questions in 20 minutes
    private static final int MIN_QUESTIONS = 5;
    private static final int MAX_QUESTIONS = 10;
    /** A step may go over the daily time by this much. Without it, 30 minutes would never leave room for a lesson. */
    private static final int TOLERANCE_MINUTES = 5;

    private final QuizQuestionPicker quizQuestionPicker;
    private final QuizQuestionRepository quizQuestionRepository;
    private final QuizSessionRepository quizSessionRepository;
    private final UserQuestionStatisticsRepository statisticsRepository;
    private final CategoryRepository categoryRepository;
    private final NextLessonFinder nextLessonFinder;
    private final LessonRepository lessonRepository;
    private final DailyQuizRepository dailyQuizRepository;

    /** @return the steps without their programme and their order; empty when there is nothing to do */
    List<DailyProgrammeItem> plan(Student student, int dailyMinutes, LocalDate today) {
        List<DailyProgrammeItem> items = new ArrayList<>();
        addIfItFits(items, review(student, timeLeft(items, dailyMinutes)), dailyMinutes);
        if (timeLeft(items, dailyMinutes) > 0) {
            addIfItFits(items, weakest(student, timeLeft(items, dailyMinutes)), dailyMinutes);
        }
        if (timeLeft(items, dailyMinutes) > 0) {
            addIfItFits(items, lesson(student), dailyMinutes);
        }
        if (timeLeft(items, dailyMinutes) > 0) {
            addIfItFits(items, dailyQuiz(student, today), dailyMinutes);
        }
        return items;
    }

    private static int timeLeft(List<DailyProgrammeItem> items, int dailyMinutes) {
        return dailyMinutes - items.stream().mapToInt(DailyProgrammeItem::getMinutes).sum();
    }

    /** The first step is always kept: a long lesson is better than an empty day. */
    private static void addIfItFits(
            List<DailyProgrammeItem> items, Optional<DailyProgrammeItem> item, int dailyMinutes) {
        item.filter(step -> items.isEmpty()
                        || step.getMinutes() <= timeLeft(items, dailyMinutes) + TOLERANCE_MINUTES)
                .ifPresent(items::add);
    }

    private Optional<DailyProgrammeItem> review(Student student, int timeLeft) {
        return questions(ProgrammeItemType.REVIEW, null,
                quizQuestionPicker.countTrainingQuestions(student, null, TrainingMode.REVIEW), timeLeft);
    }

    private Optional<DailyProgrammeItem> weakest(Student student, int timeLeft) {
        return weakestFirst(student)
                .map(category -> questions(ProgrammeItemType.COMPETENCY, category,
                        quizQuestionPicker.countTrainingQuestions(student, category, TrainingMode.RANDOM), timeLeft))
                .flatMap(Optional::stream)
                .findFirst();
    }

    /**
     * The competencies with enough answers, and the subjects that have none of these: a new student has only
     * answered the starting test, which says something about each subject but not about each competency.
     */
    private Stream<Category> weakestFirst(Student student) {
        Map<String, Category> categories = categoryRepository
                .findByTenantIdAndIsDeletedFalse(student.getTenantId()).stream()
                .collect(Collectors.toMap(Category::getUuid, Function.identity()));
        List<CategoryMastery> competencies = statisticsRepository.findMasteryByCompetency(student.getId()).stream()
                .filter(CategoryMastery::reliable)
                .filter(mastery -> categories.containsKey(mastery.categoryUuid()))
                .toList();
        Set<Long> knownSubjects = competencies.stream()
                .map(mastery -> categories.get(mastery.categoryUuid()).getParent().getId())
                .collect(Collectors.toSet());
        Stream<CategoryMastery> subjects = statisticsRepository.findMasteryBySubject(student.getId()).stream()
                .filter(mastery -> categories.containsKey(mastery.categoryUuid()))
                .filter(mastery -> !knownSubjects.contains(categories.get(mastery.categoryUuid()).getId()));

        return Stream.concat(competencies.stream(), subjects)
                .sorted(Comparator.comparing(CategoryMastery::percentage)
                        .thenComparing(CategoryMastery::answered, Comparator.reverseOrder())
                        .thenComparing(CategoryMastery::categoryName))
                .map(mastery -> categories.get(mastery.categoryUuid()));
    }

    /** As many questions as the time left allows, between 5 and 10, or fewer when there are not enough. */
    private static Optional<DailyProgrammeItem> questions(
            ProgrammeItemType type, Category category, int available, int timeLeft) {
        if (available == 0) {
            return Optional.empty();
        }
        int count = Math.min(available, Math.clamp(timeLeft * 60L / SECONDS_PER_QUESTION, MIN_QUESTIONS, MAX_QUESTIONS));
        return Optional.of(DailyProgrammeItem.builder().type(type).category(category)
                .questionCount(count).minutes(minutesFor(count)).build());
    }

    private Optional<DailyProgrammeItem> lesson(Student student) {
        return nextLessonFinder.find(student).flatMap(next -> lessonRepository
                .findByUuidAndTenant_IdAndIsDeletedFalse(next.uuid(), student.getTenantId())
                .map(lesson -> DailyProgrammeItem.builder().type(ProgrammeItemType.LESSON).lesson(lesson)
                        .minutes(Math.max(1, next.estimatedReadMinutes())).build()));
    }

    /** Nothing once the student has already sent it, or when it has no usable question. */
    private Optional<DailyProgrammeItem> dailyQuiz(Student student, LocalDate today) {
        Optional<DailyQuiz> quiz = dailyQuizRepository.findByTenant_IdAndQuizDate(student.getTenantId(), today)
                .filter(daily -> !daily.isDeleted())
                .filter(daily -> quizSessionRepository.findByUser_IdAndDailyQuiz_Id(student.getId(), daily.getId())
                        .filter(session -> session.getStatus() != SessionStatus.IN_PROGRESS).isEmpty());
        if (quiz.isEmpty()) {
            return Optional.empty();
        }
        int count = (int) quizQuestionRepository.countUsableDailyQuestions(quiz.get().getId());
        return count == 0 ? Optional.empty()
                : Optional.of(DailyProgrammeItem.builder().type(ProgrammeItemType.DAILY_QUIZ).dailyQuiz(quiz.get())
                        .questionCount(count).minutes(minutesFor(count)).build());
    }

    private static int minutesFor(int questions) {
        return Math.max(1, Math.round(questions * SECONDS_PER_QUESTION / 60f));
    }
}
