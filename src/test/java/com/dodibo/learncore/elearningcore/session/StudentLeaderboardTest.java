package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.xp.XpEvent;
import com.dodibo.learncore.elearningcore.xp.XpEventRepository;
import com.dodibo.learncore.elearningcore.xp.XpSource;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StudentLeaderboardTest extends QuizTestSupport {

    private static final LocalDateTime NOW = MONDAY.atTime(12, 0);

    @Autowired XpEventRepository xpEventRepository;

    @Test
    void ranksTheStudentsAndSharesTies() throws Exception {
        earn(named("Malo"), 30, NOW);
        Student aicha = named("Aicha");
        earn(aicha, 20, NOW);
        earn(aicha, 20, NOW); // several gains are added up
        earn(named("Victor"), 30, NOW);
        earn(student, 16, NOW);
        named("NoXp");

        leaderboard(student, "WEEK").andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("WEEK"))
                .andExpect(jsonPath("$.top[*].username")
                        .value(contains("Aicha", "Malo", "Victor", student.getUsername())))
                .andExpect(jsonPath("$.top[*].rank").value(contains(1, 2, 2, 4)))
                .andExpect(jsonPath("$.top[*].xp").value(contains(40, 30, 30, 16)))
                .andExpect(jsonPath("$.top[*].me").value(contains(false, false, false, true)))
                .andExpect(jsonPath("$.me.rank").value(4))
                .andExpect(jsonPath("$.me.username").value(student.getUsername()))
                .andExpect(jsonPath("$.me.xp").value(16))
                .andExpect(jsonPath("$.me.xpToNextRank").value(14))
                .andExpect(content().string(not(containsString("@test.local"))));
        leaderboard(aicha, "WEEK")
                .andExpect(jsonPath("$.me.rank").value(1))
                .andExpect(jsonPath("$.me.xpToNextRank").isEmpty());
    }

    @Test
    void eachPeriodCountsItsOwnXp() throws Exception {
        LocalDate thursday = MONDAY.plusDays(3); // 5 March
        todayIs(thursday);
        earn(student, 1, thursday.atStartOfDay());
        earn(student, 10, thursday.atStartOfDay().minusSeconds(1));
        earn(student, 100, MONDAY.atStartOfDay());
        earn(student, 1000, MONDAY.atStartOfDay().minusSeconds(1)); // Sunday 1 March
        earn(student, 10000, LocalDate.of(2026, 2, 28).atTime(23, 59));

        myXp("DAY", 1);
        myXp("WEEK", 111);
        myXp("MONTH", 1111);
        myXp("ALL", 11111);
        mockMvc.perform(get(ApiPaths.BASE + "/student/leaderboard").with(authentication(as(student))))
                .andExpect(jsonPath("$.period").value("WEEK"));
    }

    @Test
    void withoutXpTheStudentIsNotRanked() throws Exception {
        earn(named("Malo"), 30, NOW);
        earn(student, 50, NOW.minusDays(7));

        leaderboard(student, "WEEK")
                .andExpect(jsonPath("$.top.length()").value(1))
                .andExpect(jsonPath("$.me.rank").isEmpty())
                .andExpect(jsonPath("$.me.xp").value(0))
                .andExpect(jsonPath("$.me.xpToNextRank").isEmpty());
        leaderboard(newStudent(newTenant()), "ALL").andExpect(jsonPath("$.top.length()").value(0));
    }

    @Test
    void onlyActiveStudentsOfTheSameTenantAreRanked() throws Exception {
        earn(student, 5, NOW);
        earn(changed(s -> s.setDeleted(true)), 100, NOW);
        earn(changed(s -> s.setAccountLocked(true)), 100, NOW);
        earn(changed(s -> s.setActivated(false)), 100, NOW);
        earn(newStudent(newTenant()), 100, NOW);

        leaderboard(student, "ALL")
                .andExpect(jsonPath("$.top[*].username").value(contains(student.getUsername())))
                .andExpect(jsonPath("$.me.rank").value(1))
                .andExpect(jsonPath("$.me.xpToNextRank").isEmpty());
    }

    @Test
    void aStudentOutsideTheTopStillSeesTheirRank() throws Exception {
        for (int i = 0; i < 51; i++) {
            earn(newStudent(tenant), 100 + i, NOW);
        }
        earn(student, 90, NOW);

        leaderboard(student, "WEEK")
                .andExpect(jsonPath("$.top.length()").value(50))
                .andExpect(jsonPath("$.me.rank").value(52))
                .andExpect(jsonPath("$.me.xpToNextRank").value(10));
    }

    @Test
    void aSubmittedQuizCountsAtOnce() throws Exception {
        Question mcq = newMcq(category, 1);
        newDailyQuiz(MONDAY, mcq);
        submit(uuidOf(start("\"sessionType\":\"DAILY\"")), choice(mcq, 0));

        leaderboard(student, "DAY").andExpect(jsonPath("$.me.xp").value(12)).andExpect(jsonPath("$.me.rank").value(1));
    }

    @Test
    void refusesUnknownPeriodsAndStaff() throws Exception {
        leaderboard(student, "YEAR").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid value for period: YEAR"));
        User staff = userRepository.save(Staff.builder().tenant(tenant).email(UUID.randomUUID() + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
        leaderboard(staff, "WEEK").andExpect(status().isBadRequest());
    }

    private void myXp(String period, int xp) throws Exception {
        leaderboard(student, period)
                .andExpect(jsonPath("$.me.xp").value(xp))
                .andExpect(jsonPath("$.top[0].xp").value(xp));
    }

    private Student named(String username) {
        return changed(s -> s.setUsername(username));
    }

    private Student changed(Consumer<Student> change) {
        Student created = newStudent(tenant);
        change.accept(created);
        return userRepository.save(created);
    }

    private void earn(Student owner, int amount, LocalDateTime date) {
        xpEventRepository.save(XpEvent.builder().student(owner).amount(amount).source(XpSource.QUIZ_SESSION)
                .sourceUuid(UUID.randomUUID().toString()).earnedAt(date).build());
    }

    private ResultActions leaderboard(User user, String period) throws Exception {
        return mockMvc.perform(get(ApiPaths.BASE + "/student/leaderboard").param("period", period)
                .with(authentication(as(user))));
    }

    private static UsernamePasswordAuthenticationToken as(User user) {
        return new UsernamePasswordAuthenticationToken(user, null,
                AuthorityUtils.createAuthorityList(PermissionCodes.TENANT_LEADERBOARD_READ));
    }
}
