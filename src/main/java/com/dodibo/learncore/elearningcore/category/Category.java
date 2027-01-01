package com.dodibo.learncore.elearningcore.category;

import com.dodibo.learncore.common.BaseEntity;
import com.dodibo.learncore.elearningcore.language.Language;
import com.dodibo.learncore.tenant.Tenant;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_category_tenant_slug", columnNames = {"tenant_id", "slug"}))
@EntityListeners(AuditingEntityListener.class)
public class Category extends BaseEntity {
    @Override
    protected String uuidPrefix() {
        return "ca";
    }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 150)
    private String slug;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Category parent;

    /** A skill inside its parent, the subject: "Pourcentages" in "Calcul". Results count for the subject too. */
    @Column(nullable = false)
    private boolean competency;

    @ManyToOne(fetch = FetchType.LAZY) //Many categories can be linked to a category
    @JoinColumn(name = "language_id")
    private Language language;

    private String description;

    private String imageUrl;

    @OneToMany(mappedBy = "parent")
    @Builder.Default
    private java.util.List<Category> children = new java.util.ArrayList<>();

}
