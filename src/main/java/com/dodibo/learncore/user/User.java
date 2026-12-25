package com.dodibo.learncore.user;

import com.dodibo.learncore.common.UuidGenerator;
import com.dodibo.learncore.permission.Permission;
import com.dodibo.learncore.role.Role;
import com.dodibo.learncore.subscription.SubscriptionType;
import com.dodibo.learncore.tenant.Tenant;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import javax.security.auth.Subject;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.util.StringUtils;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@SuperBuilder
@Entity
@Inheritance(strategy = InheritanceType.JOINED)
// The migrated MySQL index also covers platform users (tenant_id IS NULL), see V4
@Table(name = "users", uniqueConstraints =
        @UniqueConstraint(name = "uk_users_tenant_email", columnNames = {"tenant_id", "email"}))
@EntityListeners(AuditingEntityListener.class)
public class User implements UserDetails, Principal {

    @Id
    @GeneratedValue
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private String uuid;

    @PrePersist
    private void generateUuid() {
        if (this.uuid == null) {
            this.uuid = UuidGenerator.generate("us");
        }
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id")
    private Tenant tenant;

    private String firstname;
    private String lastname;
    private String dateOfBirth;



    @Column(nullable = false, length = 150)
    private String email;

    @Column(nullable = false)
    private String password;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    private List<Role> roles;

    /** Blocked by an admin. Independent of {@link #activated}. */
    private boolean accountLocked;

    /** The email address was confirmed with an activation code, or an admin vouched for the account. */
    @Column(nullable = false)
    private boolean activated;

    @Version
    private Long version;


    private String avatarUrl;


    @Builder.Default
    private boolean isDeleted = false;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdDate;

    @LastModifiedDate
    @Column(insertable = false)
    private LocalDateTime lastModifiedDate;

    @CreatedBy
    @Column(updatable = false)
    private Long createdBy;

    @LastModifiedBy
    @Column(insertable = true)
    private Long lastModifiedBy;

    public Long getTenantId() {
        return tenant != null ? tenant.getId() : null;
    }

    public boolean isPlatformUser() {
        return tenant == null;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        if (roles == null || roles.isEmpty()) {
            return List.of();
        }

        Set<GrantedAuthority> authorities = new LinkedHashSet<>();
        for (Role role : roles) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role.getName()));
            if (role.getPermissions() != null) {
                for (Permission permission : role.getPermissions()) {
                    authorities.add(new SimpleGrantedAuthority(permission.getCode()));
                }
            }
        }
        return new ArrayList<>(authorities);
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !accountLocked;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return activated;
    }



    @Override
    public String getName() {
        return email;
    }

    @Override
    public boolean implies(Subject subject) {
        return Principal.super.implies(subject);
    }

    /** The first and last name, or whichever is known. Empty when neither is. */
    public String fullName() {
        return Stream.of(firstname, lastname)
                .filter(StringUtils::hasText)
                .collect(Collectors.joining(" "));
    }
}
