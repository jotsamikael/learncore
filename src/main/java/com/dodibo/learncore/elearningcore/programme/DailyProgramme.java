package com.dodibo.learncore.elearningcore.programme;

import com.dodibo.learncore.student.Student;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** What one student is asked to do on one day. */
@Entity
@Table(
        name = "daily_programmes",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_daily_programme_student_date", columnNames = {"student_id", "programme_date"})
)
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DailyProgramme {

    @Id
    @GeneratedValue
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(name = "programme_date", nullable = false)
    private LocalDate date;

    @OneToMany(mappedBy = "programme", cascade = CascadeType.ALL)
    @OrderBy("displayOrder")
    @Builder.Default
    private List<DailyProgrammeItem> items = new ArrayList<>();
}
