package com.dodibo.learncore.elearningcore.question;

import com.dodibo.learncore.common.BaseEntity;
import com.dodibo.learncore.elearningcore.question.enums.AnswerFormat;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

//@ This entity contains the reference answer and instructions for grading.
@Entity
@Table(name = "written_answer_configs")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WrittenAnswerConfig extends BaseEntity {

    @Override
    protected String uuidPrefix() {
        return "wac";
    }

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false, unique = true)
    private Question question;

    /**
     * The ideal/reference answer provided by the question creator.
     */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String referenceAnswer;

    /**
     * Maximum score available for this question.
     */
    @Column(nullable = false)
    private BigDecimal maxScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private GradingStrategy gradingStrategy;

    /**
     * SEMANTIC_SIMILARITY only (required there, null otherwise): minimum similarity, between 0 and 1,
     * for the answer to be accepted. Example: 0.70 means 70% similarity is required.
     */
    private Double minimumScoreThreshold;

    /**
     * EXACT_MATCH only: compare as text (ignoring case, accents and extra whitespace) or as a number.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private AnswerFormat answerFormat = AnswerFormat.TEXT;

    /**
     * EXACT_MATCH with NUMBER format only: largest accepted difference from the reference value.
     * Null means the number must be exactly equal.
     */
    @Column(precision = 12, scale = 4)
    private BigDecimal numericTolerance;

    /**
     * EXACT_MATCH and SEMANTIC_SIMILARITY: other answers accepted besides referenceAnswer
     * (e.g. "1/2" and "50%" next to "0.5").
     */
    @ElementCollection
    @CollectionTable(
            name = "written_answer_accepted_answers",
            joinColumns = @JoinColumn(name = "written_answer_config_id")
    )
    @OrderColumn(name = "position")
    @Column(name = "answer", nullable = false, length = 500)
    @Builder.Default
    private List<String> acceptedAnswers = new ArrayList<>();

    /**
     * RUBRIC and AI only: guidance for whoever (or whatever) grades, e.g. "ignore spelling mistakes".
     */
    @Column(columnDefinition = "TEXT")
    private String gradingInstructions;

    @BatchSize(size = 100)
    @OneToMany(
            mappedBy = "writtenAnswerConfig",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @Builder.Default
    private List<GradingCriterion> gradingCriteria = new ArrayList<>();
}
