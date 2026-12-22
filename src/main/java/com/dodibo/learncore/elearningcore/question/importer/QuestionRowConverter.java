package com.dodibo.learncore.elearningcore.question.importer;

import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.grading.AnswerNormalizer;
import com.dodibo.learncore.elearningcore.question.QuestionTypeValidator;
import com.dodibo.learncore.elearningcore.question.dto.CreateQuestionDto;
import com.dodibo.learncore.elearningcore.question.dto.GradingCriterionRequest;
import com.dodibo.learncore.elearningcore.question.dto.WrittenAnswerConfigRequest;
import com.dodibo.learncore.elearningcore.question.enums.AnswerFormat;
import com.dodibo.learncore.elearningcore.question.enums.DifficultyLevel;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import com.dodibo.learncore.elearningcore.question.enums.KeywordMatchMode;
import com.dodibo.learncore.elearningcore.question.enums.QuestionType;
import com.dodibo.learncore.elearningcore.question.importer.dto.QuestionImportError;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.dodibo.learncore.elearningcore.question.importer.QuestionCsvColumns.*;

/**
 * Converts one CSV row into a question, collecting every problem found so the user can correct a
 * file in one go. Grading rules are not repeated here: they are checked by QuestionTypeValidator,
 * exactly as when a question is created from the form.
 */
@Component
@RequiredArgsConstructor
class QuestionRowConverter {

    private static final int MAX_EXPLANATION = 512;
    private static final int MAX_OPTION_TEXT = 256;
    private static final int MAX_IMAGE_URL = 256;
    /** Longest text the question_text column (MySQL TEXT) can hold, in bytes, is 65535. */
    private static final int MAX_QUESTION_TEXT = 15_000;
    private static final BigDecimal MAX_SCORE = new BigDecimal("1000000");
    private static final Pattern OPTION_REFERENCE = Pattern.compile("(?:option[ _]?)?(?:([1-9]\\d?)|([a-z]))");

    /** API field names used in validator messages, and the CSV column each one comes from. */
    private static final Map<String, String> FIELD_TO_COLUMN = Map.of(
            "minimumScoreThreshold", SIMILARITY_THRESHOLD,
            "acceptedAnswers", ACCEPTED_ANSWERS,
            "gradingInstructions", GRADING_INSTRUCTIONS,
            "numericTolerance", TOLERANCE,
            "answerFormat", ANSWER_FORMAT,
            "referenceAnswer", REFERENCE_ANSWER,
            "gradingStrategy", GRADING_STRATEGY,
            "maxScore", MAXIMUM_SCORE,
            "gradingCriteria", "criterion columns"
    );

    private final QuestionTypeValidator questionTypeValidator;
    private final Validator validator;

    /** Returns the question, or empty after adding at least one error. */
    Optional<ImportedQuestion> convert(QuestionCsvRow row, CategoryLookup categories, List<QuestionImportError> errors) {
        return new Conversion(row, categories, errors).run();
    }

    private final class Conversion {

        private final QuestionCsvRow row;
        private final CategoryLookup categories;
        private final List<QuestionImportError> errors;
        private final int initialErrors;

        private Conversion(QuestionCsvRow row, CategoryLookup categories, List<QuestionImportError> errors) {
            this.row = row;
            this.categories = categories;
            this.errors = errors;
            this.initialErrors = errors.size();
        }

        private Optional<ImportedQuestion> run() {
            if (row.hasExtraCells()) {
                // Every value after the stray separator is in the wrong column: other errors would mislead.
                error(null, "This row has more cells than the header. A text that contains the separator "
                        + "must be wrapped in double quotes (\")");
                return Optional.empty();
            }

            Category category = category();
            QuestionType type = requiredEnum(QUESTION_TYPE, QuestionType.class);
            DifficultyLevel difficulty = requiredEnum(DIFFICULTY, DifficultyLevel.class);
            String questionText = html(QUESTION_TEXT, required(QUESTION_TEXT), MAX_QUESTION_TEXT);
            String explanation = html(EXPLANATION, row.get(EXPLANATION), MAX_EXPLANATION);
            String imageUrl = imageUrl(QUESTION_IMAGE_URL);

            List<ImportedQuestion.Option> options = List.of();
            WrittenAnswerConfigRequest config = null;
            if (type != null) {
                if (questionTypeValidator.isChoiceType(type)) {
                    rejectWrittenColumns(type);
                    options = options(type, category);
                } else {
                    rejectOptionColumns(type);
                    config = writtenConfig();
                }
            }
            if (hasErrors()) {
                return Optional.empty();
            }

            CreateQuestionDto question = new CreateQuestionDto(
                    difficulty, type, questionText, explanation, category.getUuid(), config);
            validate(question);
            return hasErrors()
                    ? Optional.empty()
                    : Optional.of(new ImportedQuestion(row.number(), question, category, imageUrl, options));
        }

        private Category category() {
            String reference = required(CATEGORY);
            if (reference == null) {
                return null;
            }
            try {
                return categories.find(reference, row.get(LANGUAGE));
            } catch (IllegalArgumentException exception) {
                error(CATEGORY, exception.getMessage());
                return null;
            }
        }

        // ---- choice questions

        private List<ImportedQuestion.Option> options(QuestionType type, Category category) {
            boolean trueOrFalse = type == QuestionType.TRUE_OR_FALSE;
            Map<Integer, String> texts = new TreeMap<>();
            row.numbersOf(OPTION).forEach(number -> texts.put(number, row.get(option(number))));
            if (trueOrFalse && texts.isEmpty()) {
                boolean french = category != null && category.getLanguage() != null
                        && category.getLanguage().getCode().toLowerCase(Locale.ROOT).startsWith("fr");
                texts.put(1, french ? "Vrai" : "True");
                texts.put(2, french ? "Faux" : "False");
            }

            if (trueOrFalse && !texts.keySet().equals(Set.of(1, 2))) {
                error("option_1", "TRUE_OR_FALSE needs exactly option_1 and option_2 (or leave both empty)");
                return List.of();
            }
            if (texts.size() < 2) {
                error("option_1", "MCQ needs at least two options");
                return List.of();
            }
            for (int number : row.numbersOf(OPTION_IMAGE)) {
                if (!texts.containsKey(number)) {
                    error(optionImage(number), "This image has no " + option(number) + " text");
                }
            }

            Set<Integer> correct = correctOptions(trueOrFalse, texts);
            List<ImportedQuestion.Option> options = new ArrayList<>();
            texts.forEach((number, text) -> options.add(new ImportedQuestion.Option(
                    html(option(number), text, MAX_OPTION_TEXT),
                    correct.contains(number),
                    imageUrl(optionImage(number)))));
            return options;
        }

        private Set<Integer> correctOptions(boolean trueOrFalse, Map<Integer, String> texts) {
            String value = required(CORRECT_OPTIONS);
            if (value == null) {
                return Set.of();
            }
            SortedSet<Integer> correct = new TreeSet<>();
            for (String reference : list(value)) {
                Integer number = optionNumber(reference, trueOrFalse, texts);
                if (number == null || !texts.containsKey(number)) {
                    error(CORRECT_OPTIONS, "\"" + reference + "\" is not one of the options. "
                            + "Use option numbers separated by |, for example 2 or 1|3");
                    return Set.of();
                }
                correct.add(number);
            }
            if (trueOrFalse && correct.size() != 1) {
                error(CORRECT_OPTIONS, "TRUE_OR_FALSE must have exactly one correct option");
            }
            return correct;
        }

        /** Accepts 2, B, "option 2" and, for TRUE_OR_FALSE, the option's own text. */
        private Integer optionNumber(String reference, boolean trueOrFalse, Map<Integer, String> texts) {
            String normalized = AnswerNormalizer.normalizeText(reference);
            if (trueOrFalse) {
                for (Map.Entry<Integer, String> option : texts.entrySet()) {
                    if (normalized.equals(AnswerNormalizer.normalizeText(option.getValue()))) {
                        return option.getKey();
                    }
                }
            }
            Matcher matcher = OPTION_REFERENCE.matcher(normalized);
            if (!matcher.matches()) {
                return null;
            }
            return matcher.group(1) != null
                    ? Integer.valueOf(matcher.group(1))
                    : Integer.valueOf(matcher.group(2).charAt(0) - 'a' + 1);
        }

        private void rejectWrittenColumns(QuestionType type) {
            WRITTEN_ONLY.stream().filter(row::has).forEach(column -> rejectColumn(column, type));
            for (int number : row.numbersOf(CRITERION)) {
                rejectColumn("criterion_" + number, type);
            }
        }

        private void rejectOptionColumns(QuestionType type) {
            row.numbersOf(OPTION).forEach(number -> rejectColumn(option(number), type));
            row.numbersOf(OPTION_IMAGE).forEach(number -> rejectColumn(optionImage(number), type));
            if (row.has(CORRECT_OPTIONS)) {
                rejectColumn(CORRECT_OPTIONS, type);
            }
        }

        private void rejectColumn(String column, QuestionType type) {
            error(column, "Leave this empty: it is not used by " + type + " questions");
        }

        // ---- written questions

        private WrittenAnswerConfigRequest writtenConfig() {
            WrittenAnswerConfigRequest config = new WrittenAnswerConfigRequest();
            config.setReferenceAnswer(required(REFERENCE_ANSWER));
            config.setGradingStrategy(requiredEnum(GRADING_STRATEGY, GradingStrategy.class));
            config.setMaxScore(score(MAXIMUM_SCORE));
            BigDecimal threshold = number(SIMILARITY_THRESHOLD);
            config.setMinimumScoreThreshold(threshold == null ? null : threshold.doubleValue());
            config.setAnswerFormat(optionalEnum(ANSWER_FORMAT, AnswerFormat.class));
            config.setNumericTolerance(tolerance());
            config.setAcceptedAnswers(list(row.get(ACCEPTED_ANSWERS)));
            config.setGradingInstructions(row.get(GRADING_INSTRUCTIONS));
            config.setGradingCriteria(criteria());
            return config;
        }

        private List<GradingCriterionRequest> criteria() {
            SortedSet<Integer> numbers = row.numbersOf(CRITERION);
            if (!numbers.isEmpty() && numbers.last() != numbers.size()) {
                error("criterion_" + numbers.last(), "Fill the criteria in order, starting with criterion_1");
                return List.of();
            }
            return numbers.stream().map(this::criterion).toList();
        }

        private GradingCriterionRequest criterion(int number) {
            GradingCriterionRequest criterion = new GradingCriterionRequest();
            criterion.setTitle(required(QuestionCsvColumns.criterion(number, "title")));
            criterion.setScore(score(QuestionCsvColumns.criterion(number, "score")));
            criterion.setDescription(required(QuestionCsvColumns.criterion(number, "description")));
            criterion.setKeywords(new LinkedHashSet<>(list(row.get(QuestionCsvColumns.criterion(number, "keywords")))));
            criterion.setKeywordMatchMode(keywordMatchMode(QuestionCsvColumns.criterion(number, "keyword_matching")));
            criterion.setForbiddenKeywords(new LinkedHashSet<>(
                    list(row.get(QuestionCsvColumns.criterion(number, "forbidden_keywords")))));
            return criterion;
        }

        /** Also accepts the labels shown in the form: "Any keyword (synonyms)", "All keywords required". */
        private KeywordMatchMode keywordMatchMode(String column) {
            String value = AnswerNormalizer.normalizeText(row.get(column));
            if (value.startsWith("any keyword")) {
                return KeywordMatchMode.ANY;
            }
            if (value.startsWith("all keyword")) {
                return KeywordMatchMode.ALL;
            }
            return optionalEnum(column, KeywordMatchMode.class);
        }

        // ---- shared rules

        private void validate(CreateQuestionDto question) {
            validator.validate(question).forEach(violation ->
                    error(null, toColumnNames(violation.getMessage())));
            if (hasErrors()) {
                return;
            }
            try {
                questionTypeValidator.validateWrittenAnswerConfig(question.questionType(), question.writtenAnswerConfig());
            } catch (OperationNotPermittedException exception) {
                error(null, toColumnNames(exception.getMessage()));
            }
        }

        // ---- cell readers

        private String required(String column) {
            String value = row.get(column);
            if (value == null) {
                error(column, "This is required");
            }
            return value;
        }

        private <E extends Enum<E>> E requiredEnum(String column, Class<E> type) {
            return required(column) == null ? null : optionalEnum(column, type);
        }

        /** "Keyword match" and "KEYWORD_MATCH" are the same value. */
        private <E extends Enum<E>> E optionalEnum(String column, Class<E> type) {
            String value = row.get(column);
            if (value == null) {
                return null;
            }
            String name = value.toUpperCase(Locale.ROOT).replaceAll("[\\s\\-]+", "_");
            for (E constant : type.getEnumConstants()) {
                if (constant.name().equals(name)) {
                    return constant;
                }
            }
            error(column, "\"" + value + "\" is not valid. Use "
                    + Arrays.stream(type.getEnumConstants()).map(Enum::name).collect(Collectors.joining(", ")));
            return null;
        }

        private BigDecimal number(String column) {
            String value = row.get(column);
            if (value == null) {
                return null;
            }
            Optional<BigDecimal> number = AnswerNormalizer.parseNumber(value);
            if (number.isEmpty()) {
                error(column, "\"" + value + "\" is not a number");
            }
            return number.orElse(null);
        }

        /** Scores are stored with two decimals; anything finer would be rounded silently. */
        private BigDecimal score(String column) {
            BigDecimal score = required(column) == null ? null : number(column);
            if (score == null) {
                return null;
            }
            if (score.signum() <= 0 || score.compareTo(MAX_SCORE) > 0 || score.stripTrailingZeros().scale() > 2) {
                error(column, "Use a score above 0 with at most 2 decimals");
            }
            return score;
        }

        private BigDecimal tolerance() {
            BigDecimal tolerance = number(TOLERANCE);
            if (tolerance != null && (tolerance.signum() < 0 || tolerance.compareTo(MAX_SCORE) > 0
                    || tolerance.stripTrailingZeros().scale() > 4)) {
                error(TOLERANCE, "Use a tolerance of 0 or more with at most 4 decimals");
            }
            return tolerance;
        }

        /** Displayed as an image source, so only web addresses are accepted. */
        private String imageUrl(String column) {
            String value = row.get(column);
            if (value == null) {
                return null;
            }
            if (value.length() > MAX_IMAGE_URL) {
                error(column, "Image addresses are limited to " + MAX_IMAGE_URL + " characters");
                return null;
            }
            try {
                URI uri = URI.create(value);
                if (uri.getHost() != null
                        && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))) {
                    return value;
                }
            } catch (IllegalArgumentException ignored) {
                // reported below
            }
            error(column, "\"" + value + "\" is not a web address. Use one that starts with https://");
            return null;
        }

        private String html(String column, String text, int maxLength) {
            String html = RichTextFormatter.toHtml(text);
            if (html != null && html.length() > maxLength) {
                error(column, "Too long: " + html.length() + " characters once formatted, the limit is " + maxLength);
            }
            return html;
        }

        private List<String> list(String value) {
            return value == null
                    ? List.of()
                    : Arrays.stream(value.split("\\|")).map(String::strip).filter(s -> !s.isEmpty()).toList();
        }

        private void error(String column, String message) {
            errors.add(new QuestionImportError(row.number(), column, message));
        }

        private boolean hasErrors() {
            return errors.size() > initialErrors;
        }
    }

    private static String toColumnNames(String message) {
        String result = message;
        for (Map.Entry<String, String> entry : FIELD_TO_COLUMN.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue());
        }
        return result;
    }
}
