package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.permission.Permission;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.role.RoleNames;
import com.dodibo.learncore.role.RoleRepository;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.user.User;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class QuestionReportTest extends QuizTestSupport {

    private static final String ADMIN = "/admin/question-reports";

    @Autowired RoleRepository roleRepository;
    @Autowired TransactionTemplate transactionTemplate;

    private Staff staff;

    @BeforeEach
    void createStaff() {
        staff = newStaff(tenant);
    }

    @Test
    void staffSeeTheMostReportedQuestionFirst() throws Exception {
        Question once = newMcq(category, 1);
        Question twice = newMcq(category, 1);
        newDailyQuiz(MONDAY, once, twice);
        Student other = newStudent(tenant);
        String session = uuidOf(start("\"sessionType\":\"DAILY\""));
        start(other, "\"sessionType\":\"DAILY\"");
        submit(session, choice(once, 0), choice(twice, 1));

        report(student, twice, "WRONG_ANSWER", "\"  B is right \"").andExpect(status().isCreated());
        report(other, twice, "UNCLEAR", "\" \"").andExpect(status().isCreated()); // during the quiz
        report(student, once, "UNREADABLE", "null").andExpect(status().isCreated());

        list(staff, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].questionUuid").value(contains(twice.getUuid(), once.getUuid())))
                .andExpect(jsonPath("$.content[0].questionText").value("Question"))
                .andExpect(jsonPath("$.content[0].categoryUuid").value(category.getUuid()))
                .andExpect(jsonPath("$.content[0].reportCount").value(2))
                .andExpect(jsonPath("$.content[0].studentsAnswered").value(1))
                .andExpect(jsonPath("$.content[0].studentsCorrect").value(0))
                .andExpect(jsonPath("$.content[1].studentsCorrect").value(1))
                .andExpect(jsonPath("$.content[1].mainReason").value("UNREADABLE"))
                .andExpect(jsonPath("$.content[0].reports[*].username")
                        .value(contains(other.getUsername(), student.getUsername())))
                .andExpect(jsonPath("$.content[0].reports[0].comment").isEmpty())
                .andExpect(jsonPath("$.content[0].reports[1].comment").value("B is right"));
        list(staff, "?size=1&page=1").andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].questionUuid").value(contains(once.getUuid())));
    }

    @Test
    void theMainReasonIsTheMostFrequentOne() throws Exception {
        Question question = shown(newMcq(category, 1));
        for (String reason : List.of("UNCLEAR", "UNCLEAR", "OTHER")) {
            Student other = newStudent(tenant);
            start(other, "\"sessionType\":\"DAILY\"");
            report(other, question, reason, "null").andExpect(status().isCreated());
        }
        list(staff, "").andExpect(jsonPath("$.content[0].mainReason").value("UNCLEAR"));
    }

    @Test
    void reportingAgainReplacesTheOpenReport() throws Exception {
        Question question = shown(newMcq(category, 1));
        report(student, question, "UNCLEAR", "\"first\"");
        report(student, question, "WRONG_ANSWER", "\"second\"").andExpect(status().isCreated());

        list(staff, "").andExpect(jsonPath("$.content[0].reportCount").value(1))
                .andExpect(jsonPath("$.content[0].reports[*].comment").value(contains("second")));
    }

    @Test
    void closingMovesEveryOpenReportAndAllowsANewOne() throws Exception {
        Question question = shown(newMcq(category, 1));
        Question untouched = newMcq(category, 1);
        report(student, question, "UNCLEAR", "null");

        close(staff, question, "RESOLVED").andExpect(status().isNoContent());
        close(staff, question, "REJECTED").andExpect(status().isNoContent()); // nothing left to close
        list(staff, "").andExpect(jsonPath("$.totalElements").value(0)).andExpect(jsonPath("$.content").isEmpty());
        list(staff, "?status=RESOLVED").andExpect(jsonPath("$.content[0].reportCount").value(1));
        list(staff, "?status=REJECTED").andExpect(jsonPath("$.totalElements").value(0));

        report(student, question, "WRONG_ANSWER", "null").andExpect(status().isCreated());
        list(staff, "").andExpect(jsonPath("$.content[0].mainReason").value("WRONG_ANSWER"));
        list(staff, "?status=RESOLVED").andExpect(jsonPath("$.content[0].mainReason").value("UNCLEAR"));
        close(staff, untouched, "OPEN").andExpect(status().isBadRequest());
        send(staff, HttpMethod.PATCH, ADMIN + "/" + question.getUuid(), "{}",
                PermissionCodes.TENANT_QUESTION_REPORT_UPDATE).andExpect(status().isBadRequest());
    }

    @Test
    void examQuestionsWaitForTheReview() throws Exception {
        Question question = newMcq(category, 1);
        newWeeklyQuiz(MONDAY, question);
        start("\"sessionType\":\"WEEKLY\"");

        report(student, question, "WRONG_ANSWER", "null").andExpect(status().isNotFound());
        todayIs(MONDAY.plusDays(7)); // late answers are still accepted
        report(student, question, "WRONG_ANSWER", "null").andExpect(status().isNotFound());
        todayIs(MONDAY.plusDays(8));
        report(student, question, "WRONG_ANSWER", "null").andExpect(status().isCreated());
    }

    @Test
    void unfairGradeIsForWrittenAnswersOnly() throws Exception {
        Question written = newWritten(category);
        Question mcq = newMcq(category, 1);
        newWeeklyQuiz(MONDAY, written, mcq);
        start("\"sessionType\":\"WEEKLY\"");
        todayIs(MONDAY.plusDays(8));

        report(student, written, "UNFAIR_GRADE", "null").andExpect(status().isCreated());
        report(student, mcq, "UNFAIR_GRADE", "null").andExpect(status().isBadRequest());
    }

    @Test
    void refusesInvalidReports() throws Exception {
        Question question = shown(newMcq(category, 1));
        report(student, newMcq(category, 1), "OTHER", "null").andExpect(status().isNotFound()); // never shown
        report(newStudent(tenant), question, "OTHER", "null").andExpect(status().isNotFound()); // to this student
        report(newStudent(newTenant()), question, "OTHER", "null").andExpect(status().isNotFound());
        report(student, question, "BORING", "null").andExpect(status().isBadRequest());
        report(student, question, "OTHER", "\"" + "a".repeat(501) + "\"").andExpect(status().isBadRequest());
        report(student, question, "OTHER", "\"" + "a".repeat(500) + "\"").andExpect(status().isCreated());
        send(student, HttpMethod.POST, "/question-reports", "{}", PermissionCodes.TENANT_QUESTION_REPORT_CREATE)
                .andExpect(status().isBadRequest());
        report(staff, question, "OTHER", "null").andExpect(status().isBadRequest());
    }

    @Test
    void otherTenantsAndDeletedQuestionsStayHidden() throws Exception {
        Question question = shown(newMcq(category, 1));
        report(student, question, "OTHER", "null");
        Staff stranger = newStaff(newTenant());

        list(stranger, "").andExpect(jsonPath("$.totalElements").value(0));
        close(stranger, question, "RESOLVED").andExpect(status().isNotFound());
        list(staff, "").andExpect(jsonPath("$.totalElements").value(1));

        question.setDeleted(true);
        questionRepository.save(question);
        list(staff, "").andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void eachRoleGetsItsOwnPermissions() throws Exception {
        send(student, HttpMethod.GET, ADMIN, null, PermissionCodes.TENANT_QUESTION_REPORT_CREATE)
                .andExpect(status().isForbidden());
        assertThat(reportPermissions(RoleNames.STUDENT))
                .containsExactly(PermissionCodes.TENANT_QUESTION_REPORT_CREATE);
        for (String role : List.of(RoleNames.TENANT_ADMIN, RoleNames.QUESTION_EDITOR)) {
            assertThat(reportPermissions(role)).containsExactlyInAnyOrder(
                    PermissionCodes.TENANT_QUESTION_REPORT_READ, PermissionCodes.TENANT_QUESTION_REPORT_UPDATE);
        }
    }

    @Test
    void longListsDoNotCostMoreQueries() throws Exception {
        Question[] questions = new Question[8];
        for (int i = 0; i < questions.length; i++) {
            questions[i] = newMcq(newCategory(tenant, null), 1);
        }
        newDailyQuiz(MONDAY, questions);
        start("\"sessionType\":\"DAILY\"");
        report(student, questions[0], "OTHER", "null");
        long shortList = queriesToList();
        for (Question question : questions) {
            report(student, question, "OTHER", "null").andExpect(status().isCreated());
        }
        list(staff, "").andExpect(jsonPath("$.totalElements").value(8));
        assertThat(queriesToList()).isEqualTo(shortList);
    }

    private long queriesToList() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        list(staff, "").andExpect(status().isOk());
        return statistics.getPrepareStatementCount();
    }

    private List<String> reportPermissions(String role) {
        return transactionTemplate.execute(status -> roleRepository.findByNameAndTenantIsNull(role).orElseThrow()
                .getPermissions().stream().map(Permission::getCode)
                .filter(code -> code.startsWith("tenant.question-report.")).toList());
    }

    /** Shows the question to the student in the daily quiz. */
    private Question shown(Question question) throws Exception {
        newDailyQuiz(MONDAY, question);
        start("\"sessionType\":\"DAILY\"");
        return question;
    }

    private Staff newStaff(Tenant owner) {
        return userRepository.save(Staff.builder().tenant(owner).firstname("A").lastname("B")
                .email(UUID.randomUUID() + "@test.local").password("x").roles(List.of()).build());
    }

    private ResultActions report(User user, Question question, String reason, String comment) throws Exception {
        return send(user, HttpMethod.POST, "/question-reports",
                "{\"questionUuid\":\"%s\",\"reason\":\"%s\",\"comment\":%s}"
                        .formatted(question.getUuid(), reason, comment),
                PermissionCodes.TENANT_QUESTION_REPORT_CREATE);
    }

    private ResultActions list(User user, String query) throws Exception {
        return send(user, HttpMethod.GET, ADMIN + query, null, PermissionCodes.TENANT_QUESTION_REPORT_READ);
    }

    private ResultActions close(User user, Question question, String status) throws Exception {
        return send(user, HttpMethod.PATCH, ADMIN + "/" + question.getUuid(), "{\"status\":\"" + status + "\"}",
                PermissionCodes.TENANT_QUESTION_REPORT_UPDATE);
    }

    private ResultActions send(User user, HttpMethod method, String path, String json, String permission)
            throws Exception {
        var request = request(method, ApiPaths.BASE + path).with(authentication(new UsernamePasswordAuthenticationToken(
                user, null, AuthorityUtils.createAuthorityList(permission))));
        return mockMvc.perform(json == null ? request : request.contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
