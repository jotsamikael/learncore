package com.dodibo.learncore.elearningcore.question.importer;

import com.dodibo.learncore.common.tenant.TenantStaffResolver;
import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.grading.AnswerNormalizer;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.QuestionMapper;
import com.dodibo.learncore.elearningcore.question.QuestionRepository;
import com.dodibo.learncore.elearningcore.question.enums.QuestionType;
import com.dodibo.learncore.elearningcore.question.importer.dto.QuestionImportError;
import com.dodibo.learncore.elearningcore.question.importer.dto.QuestionImportResponse;
import com.dodibo.learncore.elearningcore.question_option.QuestionOption;
import com.dodibo.learncore.elearningcore.question_option.QuestionOptionRepository;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.tenant.Tenant;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QuestionImportServiceImpl implements QuestionImportService {

    private static final Resource TEMPLATE = new ClassPathResource("import/question-import-template.csv");

    private final TenantStaffResolver tenantStaffResolver;
    private final QuestionCsvReader csvReader;
    private final QuestionRowConverter rowConverter;
    private final QuestionMapper questionMapper;
    private final CategoryRepository categoryRepository;
    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository questionOptionRepository;

    @Override
    @Transactional
    public QuestionImportResponse importQuestions(MultipartFile file) {
        Tenant tenant = tenantStaffResolver.requireCallerTenant();
        List<QuestionCsvRow> rows = csvReader.read(contentOf(file));
        CategoryLookup categories = new CategoryLookup(categoryRepository.findByTenantIdAndIsDeletedFalse(tenant.getId()));

        List<QuestionImportError> errors = new ArrayList<>();
        List<ImportedQuestion> questions = new ArrayList<>();
        for (QuestionCsvRow row : rows) {
            rowConverter.convert(row, categories, errors).ifPresent(questions::add);
        }
        if (!errors.isEmpty()) {
            return new QuestionImportResponse(rows.size(), 0, List.of(), errors);
        }

        List<Integer> skippedRows = new ArrayList<>();
        Set<QuestionKey> known = existingQuestions(tenant.getId(), questions);
        for (ImportedQuestion question : questions) {
            if (known.add(QuestionKey.of(question))) {
                save(question, tenant);
            } else {
                skippedRows.add(question.row());
            }
        }
        return new QuestionImportResponse(rows.size(), questions.size() - skippedRows.size(), skippedRows, List.of());
    }

    @Override
    public Resource getTemplate() {
        return TEMPLATE;
    }

    private void save(ImportedQuestion imported, Tenant tenant) {
        Question question = questionRepository.save(questionMapper.toEntity(
                imported.question(), tenant, imported.category(), imported.imageUrl()));
        questionOptionRepository.saveAll(imported.options().stream()
                .map(option -> QuestionOption.builder()
                        .question(question)
                        .optionText(option.text())
                        .correct(option.correct())
                        .imageUrl(option.imageUrl())
                        .build())
                .toList());
    }

    /** Keys of the questions already in the bank that share a text with an imported one. */
    private Set<QuestionKey> existingQuestions(Long tenantId, List<ImportedQuestion> imported) {
        Set<String> texts = imported.stream().map(q -> q.question().questionText()).collect(Collectors.toSet());
        List<Question> candidates =
                questionRepository.findByTenantIdAndIsDeletedFalseAndQuestionTextIn(tenantId, texts);
        if (candidates.isEmpty()) {
            return new HashSet<>();
        }
        Map<Long, Set<String>> optionsByQuestion = questionOptionRepository
                .findByQuestion_IdInAndIsDeletedFalse(candidates.stream().map(Question::getId).toList()).stream()
                .collect(Collectors.groupingBy(option -> option.getQuestion().getId(),
                        Collectors.mapping(QuestionOption::getOptionText, Collectors.toSet())));
        return candidates.stream()
                .map(question -> QuestionKey.of(question, optionsByQuestion.getOrDefault(question.getId(), Set.of())))
                .collect(Collectors.toCollection(HashSet::new));
    }

    private static byte[] contentOf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new OperationNotPermittedException("Choose a CSV file to import");
        }
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw new OperationNotPermittedException("The file could not be read: " + exception.getMessage());
        }
    }

    /**
     * What makes a question the same as another. Options and image are included because exams reuse
     * wordings such as "Quel est l'intrus ?" for different questions.
     */
    private record QuestionKey(String categoryUuid, QuestionType type, String text, String imageUrl,
                               Set<String> options, String referenceAnswer) {

        static QuestionKey of(ImportedQuestion imported) {
            var question = imported.question();
            return new QuestionKey(question.categoryUuid(), question.questionType(), question.questionText(),
                    imported.imageUrl(),
                    imported.options().stream().map(ImportedQuestion.Option::text).collect(Collectors.toSet()),
                    question.writtenAnswerConfig() == null ? ""
                            : AnswerNormalizer.normalizeText(question.writtenAnswerConfig().getReferenceAnswer()));
        }

        static QuestionKey of(Question question, Set<String> options) {
            return new QuestionKey(question.getCategory().getUuid(), question.getQuestionType(),
                    question.getQuestionText(), question.getImageUrl(), options,
                    question.getWrittenAnswerConfig() == null ? ""
                            : AnswerNormalizer.normalizeText(question.getWrittenAnswerConfig().getReferenceAnswer()));
        }
    }
}
