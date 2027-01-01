package com.dodibo.learncore.elearningcore.grading;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The points earned, out of the points available. */
public record Grade(BigDecimal score, BigDecimal maxScore) {

    /** Staff may enter criteria such as 3.33 three times for 10 points: a gap of 0.01 still earns everything. */
    private static final BigDecimal ROUNDING_GAP = new BigDecimal("0.01");

    public static Grade allOrNothing(boolean correct, BigDecimal maxScore) {
        return new Grade(correct ? maxScore : BigDecimal.ZERO, maxScore);
    }

    /** For an answer that can earn part of the points. */
    public static Grade ofPoints(BigDecimal points, BigDecimal maxScore) {
        boolean everything = points.signum() > 0 && points.compareTo(maxScore.subtract(ROUNDING_GAP)) >= 0;
        return new Grade(everything ? maxScore : points.setScale(2, RoundingMode.HALF_UP), maxScore);
    }

    public boolean isCorrect() {
        return score.signum() > 0 && score.compareTo(maxScore) >= 0;
    }
}
