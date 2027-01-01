package com.dodibo.learncore.elearningcore.grading.ai;

import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.WrittenAnswerConfig;

import java.math.BigDecimal;
import java.util.List;

/**
 * Everything the AI receives about one answer. It holds nothing about the student: no name, no email, no id.
 *
 * @param questionText as saved, so it can contain HTML
 * @param instructions null when there are none
 */
public record AiGradingTask(
        String questionText,
        String referenceAnswer,
        List<String> acceptedAnswers,
        String instructions,
        BigDecimal maxScore,
        List<Criterion> criteria,
        String answer
) {

    public record Criterion(long id, String title, String description, BigDecimal score) {
    }

    /** A question without criteria is graded on a single one: agreeing with the reference answer. */
    public static AiGradingTask of(Question question, String answer) {
        WrittenAnswerConfig config = question.getWrittenAnswerConfig();
        List<Criterion> criteria = config.getGradingCriteria().stream()
                .map(c -> new Criterion(c.getId(), c.getTitle(), c.getDescription(), c.getScore()))
                .toList();
        if (criteria.isEmpty()) {
            criteria = List.of(new Criterion(1, "Correct answer",
                    "The answer expresses the essential ideas of the reference answer.", config.getMaxScore()));
        }
        return new AiGradingTask(question.getQuestionText(), config.getReferenceAnswer(),
                List.copyOf(config.getAcceptedAnswers()), config.getGradingInstructions(), config.getMaxScore(),
                criteria, answer);
    }
}
