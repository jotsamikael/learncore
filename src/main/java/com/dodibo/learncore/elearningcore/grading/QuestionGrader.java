package com.dodibo.learncore.elearningcore.grading;

import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.WrittenAnswerConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Finds the grader that suits a question and lets it correct the answer. */
@Component
@RequiredArgsConstructor
public class QuestionGrader {

    private final List<AnswerGrader> graders;

    /** Empty when no grader supports this question yet: its answer must be corrected later. */
    public Optional<Grade> grade(Question question, GivenAnswer answer) {
        if (answer.isBlank()) {
            return Optional.of(new Grade(BigDecimal.ZERO, maxScore(question)));
        }
        return graders.stream()
                .filter(grader -> grader.supports(question))
                .findFirst()
                .map(grader -> grader.grade(question, answer));
    }

    private static BigDecimal maxScore(Question question) {
        WrittenAnswerConfig written = question.getWrittenAnswerConfig();
        return written == null ? BigDecimal.ONE : written.getMaxScore();
    }
}
