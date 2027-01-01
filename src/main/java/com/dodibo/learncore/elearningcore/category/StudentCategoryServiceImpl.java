package com.dodibo.learncore.elearningcore.category;

import com.dodibo.learncore.common.tenant.TenantMemberResolver;
import com.dodibo.learncore.elearningcore.category.dto.CategoryCount;
import com.dodibo.learncore.elearningcore.category.dto.StudentCategoryResponse;
import com.dodibo.learncore.elearningcore.lesson.LessonRepository;
import com.dodibo.learncore.elearningcore.lesson.dto.CategoryLessonCount;
import com.dodibo.learncore.elearningcore.session.QuizQuestionRepository;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuiz;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.student.Student;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudentCategoryServiceImpl implements StudentCategoryService {

    private final CategoryRepository categoryRepository;
    private final LessonRepository lessonRepository;
    private final QuizQuestionRepository quizQuestionRepository;
    private final TenantMemberResolver tenantMemberResolver;
    private final Clock clock;

    /**
     * The categories a student can open: those without sub-categories, where the lessons are, and any other
     * one that has lessons of its own. The levels above ("Tage Mage", then its sections) only group them.
     * Competencies are not listed: they are inside their subject.
     */
    @Override
    public List<StudentCategoryResponse> getCategories() {
        if (!(tenantMemberResolver.requireCurrentUser() instanceof Student student)) {
            throw new OperationNotPermittedException("Only students can access their categories");
        }
        Map<Long, Category> categories = categoryRepository
                .findByTenantIdAndIsDeletedFalse(student.getTenantId()).stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));
        Set<Long> parentIds = categories.values().stream()
                .filter(category -> category.getParent() != null && !category.isCompetency())
                .map(category -> category.getParent().getId())
                .collect(Collectors.toSet());
        Map<Long, CategoryLessonCount> lessons = lessonRepository
                .countByCategory(student.getTenantId(), student.getId()).stream()
                .collect(Collectors.toMap(CategoryLessonCount::categoryId, Function.identity()));
        LocalDate today = LocalDate.now(clock);
        LocalDate examsFrom = WeeklyQuiz.oldestSecretWeekStart(today);
        Map<Long, Long> mistakes = withSubCategories(categories, quizQuestionRepository
                .countMistakesByCategory(student.getTenantId(), student.getId(), examsFrom));
        Map<Long, Long> toReview = withSubCategories(categories, quizQuestionRepository.countDueByCategory(
                student.getTenantId(), student.getId(), examsFrom, today.plusDays(1).atStartOfDay()));

        return categories.values().stream()
                .filter(category -> !category.isCompetency())
                .filter(category -> !parentIds.contains(category.getId()) || lessons.containsKey(category.getId()))
                .map(category -> toResponse(category, categories,
                        lessons.getOrDefault(category.getId(), new CategoryLessonCount(category.getId(), 0, 0)),
                        mistakes.getOrDefault(category.getId(), 0L),
                        toReview.getOrDefault(category.getId(), 0L)))
                .sorted(Comparator.comparing(StudentCategoryResponse::sectionName,
                                Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(StudentCategoryResponse::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Each category also counts the questions of its sub-categories, because training on it includes them. */
    private static Map<Long, Long> withSubCategories(Map<Long, Category> categories, List<CategoryCount> counts) {
        Map<Long, Long> totals = new HashMap<>();
        for (CategoryCount own : counts) {
            Set<Long> visited = new HashSet<>(); // stops if two categories were ever each other's parent
            Category category = categories.get(own.categoryId());
            while (category != null && visited.add(category.getId())) {
                totals.merge(category.getId(), own.count(), Long::sum);
                category = parentOf(category, categories);
            }
        }
        return totals;
    }

    private static StudentCategoryResponse toResponse(
            Category category, Map<Long, Category> categories, CategoryLessonCount lessons,
            long mistakes, long toReview) {
        Category section = parentOf(category, categories);
        return new StudentCategoryResponse(category.getUuid(), category.getName().strip(), category.getSlug(),
                category.getImageUrl(), section == null ? null : section.getName().strip(),
                lessons.completed(), lessons.total(), mistakes, toReview);
    }

    /** Null at the top level, or when the parent was deleted. */
    private static Category parentOf(Category category, Map<Long, Category> categories) {
        return category.getParent() == null ? null : categories.get(category.getParent().getId());
    }
}
