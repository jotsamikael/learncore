package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.goal.OfficialScore;
import com.dodibo.learncore.elearningcore.goal.OfficialScoreRepository;
import com.dodibo.learncore.elearningcore.goal.StudentGoal;
import com.dodibo.learncore.elearningcore.goal.StudentGoalRepository;
import com.dodibo.learncore.elearningcore.lesson.Lesson;
import com.dodibo.learncore.elearningcore.lesson.UserLessonProgress;
import com.dodibo.learncore.elearningcore.lesson.UserLessonProgressRepository;
import com.dodibo.learncore.elearningcore.programme.DailyProgramme;
import com.dodibo.learncore.elearningcore.programme.DailyProgrammeItem;
import com.dodibo.learncore.elearningcore.programme.DailyProgrammeRepository;
import com.dodibo.learncore.elearningcore.programme.enums.ProgrammeItemType;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.user.User;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StudentFollowUpTest extends QuizTestSupport {

    private static final LocalDateTime NOW = MONDAY.atTime(12, 0);

    @Autowired StudentGoalRepository goalRepository;
    @Autowired OfficialScoreRepository scoreRepository;
    @Autowired UserLessonProgressRepository progressRepository;
    @Autowired DailyProgrammeRepository programmeRepository;
    @Autowired JdbcTemplate jdbc;

    private Staff staff;

    @BeforeEach
    void prepare() {
        staff = newStaff(tenant);
        registeredOn(student, MONDAY.minusDays(60));
    }

    // ---- The list ----

    @Test
    void sortsTheStudentsByUrgency() throws Exception {
        student.setUsername("Victor");
        userRepository.save(student);
        quiz(student, NOW.minusDays(4));
        Student jeanne = student("Jeanne");
        quiz(jeanne, NOW.minusDays(6));
        goal(jeanne, MONDAY.plusDays(12));
        score(jeanne, MONDAY.minusDays(90), 290);
        score(jeanne, MONDAY.minusDays(30), 310);
        Student samir = student("Samir");
        quiz(samir, NOW.minusDays(1));
        goal(samir, null);
        programme(samir, MONDAY.minusDays(10), true);
        programme(samir, MONDAY.minusDays(6), true);
        programme(samir, MONDAY.minusDays(1), true);
        programme(samir, MONDAY, false);
        Student ines = student("Ines");
        quiz(ines, NOW);
        goal(ines, MONDAY.plusDays(38));
        for (int i = 4; i <= 6; i++) {
            programme(ines, MONDAY.minusDays(i), true);
        }
        Student malo = student("Malo");
        quiz(malo, NOW);
        Student locked = student("Locked");
        locked.setAccountLocked(true);
        userRepository.save(locked);
        newStudent(newTenant());

        followUp("").andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.INACTIVE").value(2))
                .andExpect(jsonPath("$.summary.BEHIND").value(1))
                .andExpect(jsonPath("$.summary.ON_TRACK").value(1))
                .andExpect(jsonPath("$.summary.NO_GOAL").value(1))
                .andExpect(jsonPath("$.students.content[*].username",
                        contains("Jeanne", "Victor", "Samir", "Ines", "Malo")))
                .andExpect(jsonPath("$.students.content[*].status",
                        contains("INACTIVE", "INACTIVE", "BEHIND", "ON_TRACK", "NO_GOAL")))
                .andExpect(jsonPath("$.students.content[*].programmeDaysDone", contains(0, 0, 2, 3, 0)))
                .andExpect(jsonPath("$.students.content[*].daysLeft", contains(12, null, null, 38, null)))
                .andExpect(jsonPath("$.students.content[*].officialScore", contains(310, null, null, null, null)))
                .andExpect(jsonPath("$.students.content[0].email").value(jeanne.getEmail()))
                .andExpect(jsonPath("$.students.content[0].lastActivityAt").value(NOW.minusDays(6) + ":00"));
        followUp("?status=INACTIVE&size=1&page=1")
                .andExpect(jsonPath("$.students.content[*].username", contains("Victor")))
                .andExpect(jsonPath("$.students.totalElements").value(2))
                .andExpect(jsonPath("$.summary.ON_TRACK").value(1));
    }

    @Test
    void aNewStudentGetsTimeBeforeBeingFlagged() throws Exception {
        goal(student, null);
        registeredOn(student, MONDAY.minusDays(2));
        expect("ON_TRACK");
        registeredOn(student, MONDAY.minusDays(3));
        expect("INACTIVE").andExpect(jsonPath("$.students.content[0].lastActivityAt").isEmpty());

        // Active, but the programme started less than 7 days ago
        quiz(student, NOW);
        programme(student, MONDAY.minusDays(5), false);
        expect("ON_TRACK");
        programme(student, MONDAY.minusDays(6), false);
        expect("BEHIND");
    }

    @Test
    void completingALessonIsAnActivity() throws Exception {
        completeOn(newLesson(1, newMcq(category, 1)), NOW.minusDays(2));
        quiz(student, NOW.minusDays(8));
        expect("NO_GOAL").andExpect(jsonPath("$.students.content[0].lastActivityAt").value(NOW.minusDays(2) + ":00"));
    }

    @Test
    void aProgrammeIsDoneWhenEveryStepIs() throws Exception {
        Question daily = newMcq(category, 1);
        newDailyQuiz(MONDAY, daily);
        Lesson lesson = newLesson(1, newMcq(category, 1));
        var quiz = dailyQuizRepository.findByTenant_IdAndQuizDate(tenant.getId(), MONDAY).orElseThrow();
        DailyProgramme programme = DailyProgramme.builder().student(student).date(MONDAY).build();
        QuizSession session = quiz(student, null);
        add(programme, DailyProgrammeItem.builder().type(ProgrammeItemType.REVIEW).reviewedElsewhere(true));
        add(programme, DailyProgrammeItem.builder().type(ProgrammeItemType.COMPETENCY).category(category)
                .quizSession(session));
        add(programme, DailyProgrammeItem.builder().type(ProgrammeItemType.LESSON).lesson(lesson));
        add(programme, DailyProgrammeItem.builder().type(ProgrammeItemType.DAILY_QUIZ).dailyQuiz(quiz));
        programmeRepository.save(programme);
        done(0);

        session.setStatus(SessionStatus.GRADED);
        session.setCompletedAt(NOW);
        sessionRepository.save(session);
        submit(uuidOf(start("\"sessionType\":\"DAILY\"")), choice(daily, 0));
        done(0);
        completeOn(lesson, NOW.plusDays(1)); // too late for that day
        done(0);
        progressRepository.deleteAll(progressRepository.findByUser_IdAndLesson_IdIn(
                student.getId(), List.of(lesson.getId())));
        completeOn(lesson, NOW);
        done(1);
        progressRepository.deleteAll(progressRepository.findByUser_IdAndLesson_IdIn(
                student.getId(), List.of(lesson.getId())));
        lesson = lessonRepository.findById(lesson.getId()).orElseThrow();
        lesson.setDeleted(true); // can no longer be done, so it is not held against the student
        lessonRepository.save(lesson);
        done(1);
    }

    @Test
    void remembersAReviewDoneInAnotherTraining() throws Exception {
        Question due = newMcq(category, 1);
        var statistics = statistics(due, 1, 1);
        statistics.setNextReviewAt(NOW.minusDays(1));
        statisticsRepository.save(statistics);
        programmeOfToday().andExpect(jsonPath("$.items", hasSize(2))); // REVIEW and COMPETENCY
        submit(uuidOf(start("\"sessionType\":\"TRAINING\"")), choice(due, 0));
        programmeOfToday().andExpect(jsonPath("$.items[0].done").value(true));
        var programme = programmeRepository.findByStudent_IdAndDate(student.getId(), MONDAY).orElseThrow();
        assertThat(programme.getItems().getFirst().isReviewedElsewhere()).isTrue();
    }

    @Test
    void numberOfQueriesDoesNotDependOnTheNumberOfStudents() throws Exception {
        long small = queries();
        for (int i = 0; i < 6; i++) {
            Student other = student("Student " + i);
            goal(other, MONDAY);
            quiz(other, NOW);
            score(other, MONDAY, 300);
            programme(other, MONDAY, true);
        }
        assertThat(queries()).isEqualTo(small);
    }

    // ---- One student ----

    @Test
    void showsTheProgressOfOneStudent() throws Exception {
        goal(student, MONDAY.plusDays(12));
        score(student, MONDAY.minusDays(90), 290);
        score(student, MONDAY.minusDays(30), 310);
        for (int i = 0; i < 6; i++) { // from 0 to 5 right answers out of 5
            Category competency = categoryRepository.save(Category.builder().tenant(tenant).parent(category)
                    .name("Skill " + i).slug("skill-" + UUID.randomUUID()).competency(true).build());
            for (int j = 0; j < 5; j++) {
                statisticsRepository.save(statistics(newMcq(competency, 1), 1, j < i ? 1 : 0));
            }
        }
        for (int i = 0; i < 12; i++) {
            quiz(student, NOW.minusDays(i));
        }

        progress(staff, student).andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(student.getUsername()))
                .andExpect(jsonPath("$.goal.targetScore").value(380))
                .andExpect(jsonPath("$.officialScores[*].score", contains(310, 290)))
                .andExpect(jsonPath("$.mastery", hasSize(1)))
                .andExpect(jsonPath("$.mastery[0].percentage").value(50.0))
                .andExpect(jsonPath("$.weakestCompetencies[*].categoryName",
                        contains("Skill 0", "Skill 1", "Skill 2", "Skill 3", "Skill 4")))
                .andExpect(jsonPath("$.recentQuizzes", hasSize(10)))
                .andExpect(jsonPath("$.recentQuizzes[0].completedAt").value(NOW + ":00"));
        progress(staff, student("New")).andExpect(jsonPath("$.goal").isEmpty())
                .andExpect(jsonPath("$.mastery", hasSize(0)));
        progress(newStaff(newTenant()), student).andExpect(status().isNotFound());
    }

    @Test
    void needsThePermission() throws Exception {
        read(staff, "/admin/student-follow-up", PermissionCodes.TENANT_STUDENT_READ).andExpect(status().isForbidden());
        read(staff, "/admin/students/" + student.getUuid() + "/progress", PermissionCodes.TENANT_STUDENT_READ)
                .andExpect(status().isForbidden());
    }

    private long queries() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        followUp("").andExpect(status().isOk());
        return statistics.getPrepareStatementCount();
    }

    private Student student(String username) {
        Student created = newStudent(tenant);
        created.setUsername(username);
        created = userRepository.save(created);
        registeredOn(created, MONDAY.minusDays(60));
        return created;
    }

    /** The date is set by the auditing, with the real clock. */
    private void registeredOn(Student owner, LocalDate date) {
        jdbc.update("UPDATE users SET created_date = ? WHERE id = ?", date.atTime(9, 0), owner.getId());
    }

    private QuizSession quiz(Student owner, LocalDateTime completedAt) {
        return sessionRepository.save(QuizSession.builder().tenant(tenant).user(owner).sessionType(SessionType.TRAINING)
                .status(completedAt == null ? SessionStatus.IN_PROGRESS : SessionStatus.GRADED)
                .startedAt(NOW.minusDays(20)).completedAt(completedAt).build());
    }

    private void completeOn(Lesson lesson, LocalDateTime at) {
        progressRepository.save(UserLessonProgress.builder().user(student).lesson(lesson).completedAt(at).build());
    }

    private void goal(Student owner, LocalDate examDate) {
        goalRepository.save(StudentGoal.builder().student(owner).examDate(examDate).targetScore(380)
                .dailyMinutes(30).build());
    }

    private void score(Student owner, LocalDate examDate, int score) {
        scoreRepository.save(OfficialScore.builder().student(owner).examDate(examDate).score(score)
                .savedAt(NOW).build());
    }

    private void programme(Student owner, LocalDate date, boolean done) {
        DailyProgramme programme = DailyProgramme.builder().student(owner).date(date).build();
        add(programme, DailyProgrammeItem.builder().type(ProgrammeItemType.REVIEW).reviewedElsewhere(done));
        programmeRepository.save(programme);
    }

    private static void add(DailyProgramme programme, DailyProgrammeItem.DailyProgrammeItemBuilder item) {
        programme.getItems().add(item.programme(programme).minutes(5)
                .displayOrder(programme.getItems().size() + 1).build());
    }

    private void done(int expected) throws Exception {
        followUp("").andExpect(jsonPath("$.students.content[0].programmeDaysDone").value(expected));
    }

    private ResultActions expect(String status) throws Exception {
        return followUp("").andExpect(jsonPath("$.students.content[0].status").value(status));
    }

    private Staff newStaff(Tenant owner) {
        return userRepository.save(Staff.builder().tenant(owner).firstname("A").lastname("B")
                .email(UUID.randomUUID() + "@test.local").password("x").roles(List.of()).build());
    }

    private ResultActions programmeOfToday() throws Exception {
        return read(student, "/student/programme/today", PermissionCodes.TENANT_SESSION_READ);
    }

    private ResultActions followUp(String query) throws Exception {
        return read(staff, "/admin/student-follow-up" + query, PermissionCodes.TENANT_STUDENT_PROGRESS_READ);
    }

    private ResultActions progress(Staff reader, Student of) throws Exception {
        return read(reader, "/admin/students/" + of.getUuid() + "/progress",
                PermissionCodes.TENANT_STUDENT_PROGRESS_READ);
    }

    private ResultActions read(User user, String path, String permission) throws Exception {
        return mockMvc.perform(get(ApiPaths.BASE + path).with(authentication(new UsernamePasswordAuthenticationToken(
                user, null, AuthorityUtils.createAuthorityList(permission)))));
    }
}
