package com.dodibo.learncore.elearningcore.mini_game;

import com.dodibo.learncore.common.BaseEntity;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.mini_game.enums.MiniGameType;
import com.dodibo.learncore.elearningcore.mini_game.enums.Operation;
import com.dodibo.learncore.tenant.Tenant;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.util.List;

/** A game offered by one tenant: a type known by the app, and this tenant's content. */
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "mini_games")
@EntityListeners(AuditingEntityListener.class)
public class MiniGame extends BaseEntity {
    @Override
    protected String uuidPrefix() {
        return "mg";
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "game_type", nullable = false, length = 20)
    private MiniGameType type;

    @Column(name = "duration_seconds", nullable = false)
    private int durationSeconds;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    /** SPEED_QUIZ only: where the questions come from, sub-categories included. Null for every category. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    /** CALCULATION only. */
    @Convert(converter = OperationsConverter.class)
    @Column(length = 60)
    private List<Operation> operations;

    /** CALCULATION only: the largest number a sum can contain. */
    @Column(name = "max_number")
    private Integer maxNumber;
}
