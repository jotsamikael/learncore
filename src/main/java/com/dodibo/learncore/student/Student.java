package com.dodibo.learncore.student;

import com.dodibo.learncore.subscription.SubscriptionType;
import com.dodibo.learncore.user.User;
import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;


/*
 * This class represents the candidate Entity which is also a user of the system
 *  and can therefore login, logout etc. like a normal user
 * */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "students")
public class Student extends User {

    @Column(nullable = false, length = 50)
    private String username;

    @Builder.Default
    private int xp = 0;

    @Builder.Default
    private int level = 1;

    @Builder.Default
    private int streakDays = 0;

    private String refer_code;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private SubscriptionType subscriptionType = SubscriptionType.FREE;

    // Notifications the student wants
    @Column(nullable = false)
    @Builder.Default
    private boolean dailyQuizReminder = true;

    @Column(nullable = false)
    @Builder.Default
    private boolean weeklyQuizOpening = true;

    @Column(nullable = false)
    @Builder.Default
    private boolean resultsAvailable = true;

    private static final int XP_PER_LEVEL = 1000;

    public void addXp(int amount) {
        xp += amount;
        level = xp / XP_PER_LEVEL + 1;
    }

    public int xpToNextLevel() {
        return XP_PER_LEVEL - xp % XP_PER_LEVEL;
    }

    /** Names are optional for students, so the username stands in when they are missing. */
    @Override
    public String fullName() {
        String name = super.fullName();
        return name.isEmpty() ? username : name;
    }
}
