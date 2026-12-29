package com.dodibo.learncore.elearningcore.lesson;

import com.dodibo.learncore.elearningcore.lesson.dto.CategoryActivity;
import com.dodibo.learncore.elearningcore.lesson.dto.LessonOutline;
import com.dodibo.learncore.elearningcore.lesson.dto.LessonPathStatus;
import com.dodibo.learncore.elearningcore.lesson.dto.NextLessonResponse;
import com.dodibo.learncore.elearningcore.session.QuizSessionRepository;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.subscription.SubscriptionType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Chooses the lesson to suggest: the next available one in the subject the student worked on last. If that
 * subject has none left, the subject worked on before it, and finally the subjects never opened, by name.
 */
@Component
@RequiredArgsConstructor
public class NextLessonFinder {

    private final LessonRepository lessonRepository;
    private final UserLessonProgressRepository userLessonProgressRepository;
    private final QuizSessionRepository quizSessionRepository;

    public Optional<NextLessonResponse> find(Student student) {
        Set<Long> completedIds = userLessonProgressRepository.findCompletedLessonIds(student.getId());
        return bySubject(student).stream()
                .flatMap(lessons -> nextIn(lessons, completedIds, student).stream())
                .findFirst();
    }

    /** The lessons of each subject, most recently worked subject first. */
    private List<List<LessonOutline>> bySubject(Student student) {
        Map<Long, LocalDateTime> lastWorked = new HashMap<>();
        Stream.concat(
                        userLessonProgressRepository.findLastActivityByCategory(student.getId()).stream(),
                        quizSessionRepository.findLastActivityByCategory(student.getId()).stream())
                .forEach(activity -> lastWorked.merge(activity.categoryId(), activity.lastAt(),
                        (a, b) -> a.isAfter(b) ? a : b));

        // The query sorts by subject name, and the sort below keeps that order between subjects never opened
        List<List<LessonOutline>> subjects = new ArrayList<>(lessonRepository.findOutlines(student.getTenantId())
                .stream()
                .collect(Collectors.groupingBy(LessonOutline::categoryId, LinkedHashMap::new, Collectors.toList()))
                .values());
        subjects.sort(Comparator.comparing(
                (List<LessonOutline> lessons) -> lastWorked.get(lessons.get(0).categoryId()),
                Comparator.nullsLast(Comparator.reverseOrder())));
        return subjects;
    }

    private static Optional<NextLessonResponse> nextIn(
            List<LessonOutline> lessons, Set<Long> completedIds, Student student) {
        for (int i = 0; i < lessons.size(); i++) {
            LessonOutline lesson = lessons.get(i);
            LessonOutline previous = i == 0 ? null : lessons.get(i - 1);
            LessonPathStatus status = LessonPathStatus.of(
                    completedIds.contains(lesson.id()),
                    Boolean.TRUE.equals(lesson.premium()) && student.getSubscriptionType() == SubscriptionType.FREE,
                    () -> previous == null || completedIds.contains(previous.id()));
            if (status == LessonPathStatus.AVAILABLE) {
                return Optional.of(new NextLessonResponse(lesson.uuid(), lesson.title(), lesson.categoryUuid(),
                        lesson.categoryName(), i + 1, lessons.size(), lesson.completionTime()));
            }
        }
        return Optional.empty();
    }
}
