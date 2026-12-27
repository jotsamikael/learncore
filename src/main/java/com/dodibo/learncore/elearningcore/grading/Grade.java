package com.dodibo.learncore.elearningcore.grading;

import java.math.BigDecimal;

/** The points earned, out of the points available. */
public record Grade(BigDecimal score, BigDecimal maxScore) {

    public static Grade allOrNothing(boolean correct, BigDecimal maxScore) {
        return new Grade(correct ? maxScore : BigDecimal.ZERO, maxScore);
    }

    public boolean isCorrect() {
        return score.signum() > 0 && score.compareTo(maxScore) >= 0;
    }
}
