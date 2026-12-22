package com.dodibo.learncore.elearningcore.question.importer;

import com.dodibo.learncore.elearningcore.grading.AnswerNormalizer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Columns of the question import file. The template (resources/import/question-import-template.csv)
 * lists them in the same order as the question creation form.
 */
final class QuestionCsvColumns {

    static final String CATEGORY = "category";
    static final String LANGUAGE = "language";
    static final String QUESTION_TYPE = "question_type";
    static final String DIFFICULTY = "difficulty";
    static final String QUESTION_TEXT = "question_text";
    static final String QUESTION_IMAGE_URL = "question_image_url";
    static final String CORRECT_OPTIONS = "correct_options";
    static final String REFERENCE_ANSWER = "reference_answer";
    static final String GRADING_STRATEGY = "grading_strategy";
    static final String MAXIMUM_SCORE = "maximum_score";
    static final String SIMILARITY_THRESHOLD = "similarity_threshold";
    static final String ANSWER_FORMAT = "answer_format";
    static final String TOLERANCE = "tolerance";
    static final String ACCEPTED_ANSWERS = "accepted_answers";
    static final String GRADING_INSTRUCTIONS = "grading_instructions";
    static final String EXPLANATION = "explanation";

    static final List<String> REQUIRED = List.of(CATEGORY, QUESTION_TYPE, DIFFICULTY, QUESTION_TEXT);

    /** Columns that configure how a written answer is graded; unused by MCQ and TRUE_OR_FALSE. */
    static final List<String> WRITTEN_ONLY = List.of(REFERENCE_ANSWER, GRADING_STRATEGY, MAXIMUM_SCORE,
            SIMILARITY_THRESHOLD, ANSWER_FORMAT, TOLERANCE, ACCEPTED_ANSWERS, GRADING_INSTRUCTIONS);

    /** option_1, option_2... The file may contain as many as needed. */
    static final Pattern OPTION = Pattern.compile("option_([1-9]\\d?)");
    static final Pattern OPTION_IMAGE = Pattern.compile("option_([1-9]\\d?)_image_url");
    /** criterion_1_title, criterion_1_score... */
    static final Pattern CRITERION = Pattern.compile(
            "criterion_([1-9]\\d?)_(?:title|score|description|keywords|keyword_matching|forbidden_keywords)");

    private static final Set<String> FIXED = Set.of(CATEGORY, LANGUAGE, QUESTION_TYPE, DIFFICULTY, QUESTION_TEXT,
            QUESTION_IMAGE_URL, CORRECT_OPTIONS, REFERENCE_ANSWER, GRADING_STRATEGY, MAXIMUM_SCORE,
            SIMILARITY_THRESHOLD, ANSWER_FORMAT, TOLERANCE, ACCEPTED_ANSWERS, GRADING_INSTRUCTIONS, EXPLANATION);

    /** Names used by the first version of the import spreadsheet. */
    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("category_or_subcategory_id", CATEGORY),
            Map.entry("language_id", LANGUAGE),
            Map.entry("question", QUESTION_TEXT),
            Map.entry("option_answer", CORRECT_OPTIONS),
            Map.entry("difficulty_level", DIFFICULTY),
            Map.entry("image_url", QUESTION_IMAGE_URL),
            Map.entry("grading_startegy", GRADING_STRATEGY),
            Map.entry("pass_threshold", SIMILARITY_THRESHOLD)
    );

    private QuestionCsvColumns() {
    }

    static String option(int number) {
        return "option_" + number;
    }

    static String optionImage(int number) {
        return "option_" + number + "_image_url";
    }

    static String criterion(int number, String field) {
        return "criterion_" + number + "_" + field;
    }

    /** "Option 1 " becomes "option_1". Empty when the header is not a known column. */
    static Optional<String> canonicalName(String header) {
        String name = AnswerNormalizer.normalizeText(header).replaceAll("[\\s\\-]+", "_");
        name = ALIASES.getOrDefault(name, name);
        boolean known = FIXED.contains(name)
                || OPTION.matcher(name).matches()
                || OPTION_IMAGE.matcher(name).matches()
                || CRITERION.matcher(name).matches();
        return known ? Optional.of(name) : Optional.empty();
    }
}
