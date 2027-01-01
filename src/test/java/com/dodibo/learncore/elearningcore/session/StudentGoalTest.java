package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.goal.OfficialScoreRepository;
import com.dodibo.learncore.elearningcore.goal.StudentGoalRepository;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.student.StudentDataEraser;
import com.dodibo.learncore.user.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StudentGoalTest extends QuizTestSupport {

    private static final LocalDate EXAM = MONDAY.plusDays(18);

    @Autowired StudentGoalRepository goalRepository;
    @Autowired OfficialScoreRepository scoreRepository;
    @Autowired StudentDataEraser studentDataEraser;
    @Autowired TransactionTemplate transactionTemplate;

    @Test
    void savesAndReplacesTheGoal() throws Exception {
        goal(student).andExpect(status().isNotFound());
        home().andExpect(jsonPath("$.goal").isEmpty()).andExpect(jsonPath("$.officialScoreDue").value(false));

        save("\"examDate\":\"" + EXAM + "\",\"targetScore\":400,\"dailyMinutes\":45,\"previousScore\":310")
                .andExpect(status().isOk());
        goal(student).andExpect(status().isOk())
                .andExpect(jsonPath("$.examDate").value(EXAM.toString()))
                .andExpect(jsonPath("$.targetScore").value(400))
                .andExpect(jsonPath("$.dailyMinutes").value(45))
                .andExpect(jsonPath("$.previousScore").value(310));
        home().andExpect(jsonPath("$.goal.examDate").value(EXAM.toString()))
                .andExpect(jsonPath("$.goal.daysLeft").value(18));
        goal(newStudent(tenant)).andExpect(status().isNotFound());

        save("\"dailyMinutes\":15").andExpect(status().isOk())
                .andExpect(jsonPath("$.examDate").isEmpty())
                .andExpect(jsonPath("$.targetScore").isEmpty())
                .andExpect(jsonPath("$.previousScore").isEmpty());
        assertThat(goalRepository.findAll())
                .filteredOn(g -> g.getStudent().getId().equals(student.getId())).hasSize(1);
        home().andExpect(jsonPath("$.goal").isNotEmpty()).andExpect(jsonPath("$.goal.daysLeft").isEmpty())
                .andExpect(jsonPath("$.officialScoreDue").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "\"targetScore\":400", // dailyMinutes is missing
            "\"dailyMinutes\":20",
            "\"dailyMinutes\":30,\"targetScore\":601",
            "\"dailyMinutes\":30,\"previousScore\":-1",
            "\"dailyMinutes\":30,\"examDate\":\"2026-03-01\"", // yesterday
            "\"dailyMinutes\":30,\"examDate\":\"soon\""})
    void refusesAWrongGoal(String fields) throws Exception {
        save(fields).andExpect(status().isBadRequest());
        goal(student).andExpect(status().isNotFound());
    }

    @Test
    void theGoalCanBeEditedAfterTheExam() throws Exception {
        save("\"examDate\":\"" + EXAM + "\",\"dailyMinutes\":45");
        todayIs(EXAM.plusDays(1));
        save("\"examDate\":\"" + EXAM + "\",\"dailyMinutes\":60").andExpect(status().isOk());
        save("\"examDate\":\"" + EXAM.minusDays(1) + "\",\"dailyMinutes\":60").andExpect(status().isBadRequest());
        goal(student).andExpect(jsonPath("$.examDate").value(EXAM.toString()))
                .andExpect(jsonPath("$.dailyMinutes").value(60));
    }

    @Test
    void asksForTheScoreFromTheDayAfterTheExam() throws Exception {
        score(MONDAY.minusDays(30), 300).andExpect(status().isCreated()); // an older exam does not count
        save("\"examDate\":\"" + EXAM + "\",\"dailyMinutes\":45");
        todayIs(EXAM);
        home().andExpect(jsonPath("$.goal.daysLeft").value(0)).andExpect(jsonPath("$.officialScoreDue").value(false));
        todayIs(EXAM.plusDays(3));
        home().andExpect(jsonPath("$.goal.daysLeft").value(0)).andExpect(jsonPath("$.officialScoreDue").value(true));

        score(EXAM.plusDays(1), 412).andExpect(status().isCreated()); // in fact taken a day later
        home().andExpect(jsonPath("$.officialScoreDue").value(false));

        LocalDate next = EXAM.plusDays(60);
        save("\"examDate\":\"" + next + "\",\"dailyMinutes\":45");
        todayIs(next.plusDays(1));
        home().andExpect(jsonPath("$.officialScoreDue").value(true));
    }

    @Test
    void sendingAScoreAgainCorrectsIt() throws Exception {
        score(MONDAY, 412).andExpect(status().isCreated());
        score(MONDAY, 421).andExpect(status().isCreated());
        assertThat(scoreRepository.findByStudent_IdAndExamDate(student.getId(), MONDAY).orElseThrow().getScore())
                .isEqualTo(421);
        assertThat(scoreRepository.findAll()).filteredOn(s -> s.getStudent().getId().equals(student.getId())).hasSize(1);

        score(MONDAY.plusDays(1), 400).andExpect(status().isBadRequest());
        score(MONDAY, 601).andExpect(status().isBadRequest());
        send(student, HttpMethod.POST, "/student/official-scores", "{}").andExpect(status().isBadRequest());
    }

    @Test
    void onlyForSignedInStudents() throws Exception {
        Staff staff = userRepository.save(Staff.builder().tenant(tenant).email(UUID.randomUUID() + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
        send(staff, HttpMethod.PUT, "/student/goal", "{\"dailyMinutes\":30}").andExpect(status().isBadRequest());
        send(staff, HttpMethod.POST, "/student/official-scores", "{\"examDate\":\"" + MONDAY + "\",\"score\":400}")
                .andExpect(status().isBadRequest());
        goal(staff).andExpect(status().isNotFound());
        mockMvc.perform(get(ApiPaths.BASE + "/student/goal")).andExpect(status().is4xxClientError());
    }

    @Test
    void deletingTheAccountErasesThem() throws Exception {
        save("\"dailyMinutes\":30").andExpect(status().isOk());
        score(MONDAY, 412).andExpect(status().isCreated());
        transactionTemplate.executeWithoutResult(status -> studentDataEraser.erase(student.getId()));
        assertThat(goalRepository.findByStudent_Id(student.getId())).isEmpty();
        assertThat(scoreRepository.findByStudent_IdAndExamDate(student.getId(), MONDAY)).isEmpty();
    }

    private ResultActions goal(User user) throws Exception {
        return send(user, HttpMethod.GET, "/student/goal", null);
    }

    private ResultActions home() throws Exception {
        return send(student, HttpMethod.GET, "/student/home", null, PermissionCodes.TENANT_SESSION_READ);
    }

    private ResultActions save(String fields) throws Exception {
        return send(student, HttpMethod.PUT, "/student/goal", "{" + fields + "}");
    }

    private ResultActions score(LocalDate examDate, int score) throws Exception {
        return send(student, HttpMethod.POST, "/student/official-scores",
                "{\"examDate\":\"" + examDate + "\",\"score\":" + score + "}");
    }

    private ResultActions send(User user, HttpMethod method, String path, String json, String... permissions)
            throws Exception {
        var request = request(method, ApiPaths.BASE + path);
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mockMvc.perform(request.with(authentication(new UsernamePasswordAuthenticationToken(
                user, null, AuthorityUtils.createAuthorityList(permissions)))));
    }
}
