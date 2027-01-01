package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.question.enums.DifficultyLevel;
import com.dodibo.learncore.elearningcore.session.QuizQuestionRepository.SubjectQuestion;
import com.dodibo.learncore.elearningcore.session.dto.StartQuizSessionRequest;
import com.dodibo.learncore.elearningcore.session.enums.TrainingMode;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuiz;
import com.dodibo.learncore.student.Student;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Draws the questions of a training session or a mini-game. */
@Component
@RequiredArgsConstructor
public class QuizQuestionPicker {

    private static final int DEFAULT_QUESTION_COUNT = 15;
    private static final int DIAGNOSTIC_PER_SUBJECT = 4;
    private static final int DIAGNOSTIC_MAX = 60;

    private final QuizQuestionRepository quizQuestionRepository;
    private final CategoryRepository categoryRepository;
    private final Clock clock;

    /** @param category null for every category; otherwise its sub-categories are included */
    public List<Long> drawTrainingQuestions(Student student, Category category, StartQuizSessionRequest request) {
        int wanted = request.questionCount() == null ? DEFAULT_QUESTION_COUNT : request.questionCount();
        return draw(student, category, request.difficulty(), request.mode(), wanted);
    }

    /** Same questions as a training session in RANDOM mode. */
    public List<Long> drawRandomQuestions(Student student, Category category, int wanted) {
        return draw(student, category, null, TrainingMode.RANDOM, wanted);
    }

    /** Same questions as a training session in REVIEW mode. */
    public List<Long> drawQuestionsToReview(Student student, int wanted) {
        return draw(student, null, null, TrainingMode.REVIEW, wanted);
    }

    /** How many questions a training session in this mode can choose from. */
    public int countTrainingQuestions(Student student, Category category, TrainingMode mode) {
        return findTrainingQuestions(student, category, null, mode).size();
    }

    /**
     * 4 questions of each subject, one subject after the other. With more than 15 subjects, each one gets
     * fewer, so that the test stays short enough to be finished.
     */
    public List<Long> drawDiagnosticQuestions(Student student) {
        List<SubjectQuestion> candidates = quizQuestionRepository.findDiagnosticQuestions(
                student.getTenantId(), WeeklyQuiz.oldestSecretWeekStart(LocalDate.now(clock)));
        Map<Long, List<Long>> bySubject = candidates.stream().collect(Collectors.groupingBy(
                SubjectQuestion::subjectId, LinkedHashMap::new,
                Collectors.mapping(SubjectQuestion::questionId, Collectors.toList())));
        int perSubject = Math.clamp(DIAGNOSTIC_MAX / Math.max(1, bySubject.size()), 1, DIAGNOSTIC_PER_SUBJECT);

        return bySubject.values().stream()
                .peek(Collections::shuffle)
                .flatMap(questions -> questions.stream().limit(perSubject))
                .limit(DIAGNOSTIC_MAX)
                .toList();
    }

    private List<Long> draw(
            Student student, Category category, DifficultyLevel difficulty, TrainingMode mode, int wanted) {
        // Shuffled here rather than with ORDER BY RAND(), which only exists in MySQL and sorts full rows
        List<Long> candidates = new ArrayList<>(findTrainingQuestions(student, category, difficulty, mode));
        Collections.shuffle(candidates);
        return candidates.subList(0, Math.min(wanted, candidates.size()));
    }

    private List<Long> findTrainingQuestions(
            Student student, Category category, DifficultyLevel difficulty, TrainingMode mode) {
        LocalDate today = LocalDate.now(clock);
        return quizQuestionRepository.findTrainingQuestionIds(
                student.getTenantId(),
                student.getId(),
                category == null,
                category == null ? List.of() : withSubCategories(category, student.getTenantId()),
                difficulty,
                WeeklyQuiz.oldestSecretWeekStart(today),
                mode == TrainingMode.MISTAKES,
                mode == TrainingMode.BOOKMARKS,
                mode == TrainingMode.REVIEW,
                today.plusDays(1).atStartOfDay());
    }

    private List<Long> withSubCategories(Category category, Long tenantId) {
        List<Category> all = categoryRepository.findByTenantIdAndIsDeletedFalse(tenantId);
        List<Long> ids = new ArrayList<>(List.of(category.getId()));
        // The list grows while it is read, so that children of children are found too
        for (int i = 0; i < ids.size(); i++) {
            Long parentId = ids.get(i);
            all.stream()
                    .filter(c -> c.getParent() != null && c.getParent().getId().equals(parentId))
                    .map(Category::getId)
                    .filter(id -> !ids.contains(id))
                    .toList()
                    .forEach(ids::add);
        }
        return ids;
    }
}
