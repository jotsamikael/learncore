package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.question.enums.DifficultyLevel;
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
import java.util.List;

/** Draws the questions of a training session or a mini-game. */
@Component
@RequiredArgsConstructor
public class QuizQuestionPicker {

    private static final int DEFAULT_QUESTION_COUNT = 15;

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

    private List<Long> draw(
            Student student, Category category, DifficultyLevel difficulty, TrainingMode mode, int wanted) {
        List<Long> candidates = new ArrayList<>(quizQuestionRepository.findTrainingQuestionIds(
                student.getTenantId(),
                student.getId(),
                category == null,
                category == null ? List.of() : withSubCategories(category, student.getTenantId()),
                difficulty,
                WeeklyQuiz.oldestSecretWeekStart(LocalDate.now(clock)),
                mode == TrainingMode.MISTAKES,
                mode == TrainingMode.BOOKMARKS));

        // Shuffled here rather than with ORDER BY RAND(), which only exists in MySQL and sorts full rows
        Collections.shuffle(candidates);
        return candidates.subList(0, Math.min(wanted, candidates.size()));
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
