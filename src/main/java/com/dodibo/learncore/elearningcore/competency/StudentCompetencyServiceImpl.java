package com.dodibo.learncore.elearningcore.competency;

import com.dodibo.learncore.common.tenant.TenantMemberResolver;
import com.dodibo.learncore.elearningcore.ai.UserQuestionStatisticsRepository;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.category.dto.CategoryCount;
import com.dodibo.learncore.elearningcore.competency.dto.CompetencyStatus;
import com.dodibo.learncore.elearningcore.competency.dto.SubjectCompetenciesResponse;
import com.dodibo.learncore.elearningcore.competency.dto.SubjectCompetenciesResponse.Competency;
import com.dodibo.learncore.elearningcore.profile.dto.CategoryMastery;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.student.Student;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudentCompetencyServiceImpl implements StudentCompetencyService {

    private static final Comparator<Competency> WEAKEST_FIRST = Comparator
            .comparing(Competency::percentage, Comparator.nullsLast(Comparator.<BigDecimal>naturalOrder()))
            .thenComparing(Competency::name, String.CASE_INSENSITIVE_ORDER);

    private final CategoryRepository categoryRepository;
    private final UserQuestionStatisticsRepository statisticsRepository;
    private final TenantMemberResolver tenantMemberResolver;

    /** Competencies without any question are left out: there is nothing to train on yet. */
    @Override
    public List<SubjectCompetenciesResponse> getCompetencies() {
        if (!(tenantMemberResolver.requireCurrentUser() instanceof Student student)) {
            throw new OperationNotPermittedException("Only students have competencies");
        }
        Map<Long, Category> categories = categoryRepository
                .findByTenantIdAndIsDeletedFalse(student.getTenantId()).stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));
        Set<Long> withQuestions = categoryRepository.countQuestions(student.getTenantId()).stream()
                .map(CategoryCount::categoryId).collect(Collectors.toSet());
        Map<String, CategoryMastery> masteries = statisticsRepository.findMasteryByCompetency(student.getId()).stream()
                .collect(Collectors.toMap(CategoryMastery::categoryUuid, Function.identity()));

        Map<Long, List<Competency>> bySubject = categories.values().stream()
                .filter(category -> category.isCompetency() && withQuestions.contains(category.getId()))
                .collect(Collectors.groupingBy(category -> category.getParent().getId(), Collectors.mapping(
                        category -> toCompetency(category, masteries.get(category.getUuid())), Collectors.toList())));

        return bySubject.entrySet().stream()
                .filter(entry -> categories.containsKey(entry.getKey())) // not in a deleted subject
                .map(entry -> new SubjectCompetenciesResponse(
                        categories.get(entry.getKey()).getUuid(),
                        categories.get(entry.getKey()).getName().strip(),
                        entry.getValue().stream().sorted(WEAKEST_FIRST).toList()))
                .sorted(Comparator.comparing(
                        SubjectCompetenciesResponse::categoryName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** @param mastery null when the student has not answered any of its questions */
    private static Competency toCompetency(Category category, CategoryMastery mastery) {
        String name = category.getName().strip();
        if (mastery == null) {
            return new Competency(category.getUuid(), name, CompetencyStatus.UNKNOWN, null, 0);
        }
        return new Competency(category.getUuid(), name, CompetencyStatus.of(mastery),
                mastery.reliable() ? mastery.percentage() : null, mastery.answered());
    }
}
