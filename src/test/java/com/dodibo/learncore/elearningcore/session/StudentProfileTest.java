package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.mini_game.MiniGame;
import com.dodibo.learncore.elearningcore.mini_game.MiniGameRepository;
import com.dodibo.learncore.elearningcore.mini_game.MiniGameResult;
import com.dodibo.learncore.elearningcore.mini_game.MiniGameResultRepository;
import com.dodibo.learncore.elearningcore.mini_game.enums.MiniGameType;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StudentProfileTest extends QuizTestSupport {

    private static final LocalDateTime NOW = MONDAY.atTime(12, 0);

    @Autowired MiniGameRepository miniGameRepository;
    @Autowired MiniGameResultRepository miniGameResultRepository;

    @Test
    void aNewStudentHasAnEmptyProfile() throws Exception {
        profile(student).andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(student.getUsername()))
                .andExpect(jsonPath("$.avatarUrl").isEmpty())
                .andExpect(jsonPath("$.xp").value(0))
                .andExpect(jsonPath("$.level").value(1))
                .andExpect(jsonPath("$.xpToNextLevel").value(1000))
                .andExpect(jsonPath("$.streakDays").value(0))
                .andExpect(jsonPath("$.sessionsToday").value(0))
                .andExpect(jsonPath("$.studySeconds").value(0))
                .andExpect(jsonPath("$.bestCategory").isEmpty())
                .andExpect(jsonPath("$.mastery.length()").value(0))
                .andExpect(jsonPath("$.subscriptionType").value("FREE"))
                .andExpect(jsonPath("$.notifications.dailyQuizReminder").value(true))
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void aSubmittedQuizChangesTheProfile() throws Exception {
        Question right = newMcq(category, 1);
        Question wrong = newMcq(category, 1);
        newDailyQuiz(MONDAY, right, wrong);
        submit(uuidOf(start("\"sessionType\":\"DAILY\"")), choice(right, 0), choice(wrong, 1));

        profile(student)
                .andExpect(jsonPath("$.xp").value(12))
                .andExpect(jsonPath("$.xpToNextLevel").value(988))
                .andExpect(jsonPath("$.streakDays").value(1))
                .andExpect(jsonPath("$.sessionsToday").value(1))
                .andExpect(jsonPath("$.mastery[0].categoryUuid").value(category.getUuid()))
                .andExpect(jsonPath("$.mastery[0].categoryName").value(category.getName()))
                .andExpect(jsonPath("$.mastery[0].percentage").value(50.0))
                .andExpect(jsonPath("$.mastery[0].answeredQuestions").value(2))
                .andExpect(jsonPath("$.bestCategory").isEmpty()); // two answers are not enough
    }

    @Test
    void levelsChangeEveryThousandXp() throws Exception {
        student.addXp(2340);
        userRepository.save(student);
        profile(student).andExpect(jsonPath("$.level").value(3)).andExpect(jsonPath("$.xpToNextLevel").value(660));

        Student exact = newStudent(tenant);
        exact.addXp(1000);
        userRepository.save(exact);
        profile(exact).andExpect(jsonPath("$.level").value(2)).andExpect(jsonPath("$.xpToNextLevel").value(1000));
    }

    @Test
    void masteryUsesTheLastAnswerToEachQuestion() throws Exception {
        Category lucky = newCategory(tenant, null);
        lucky.setName("  Lucky ");
        categoryRepository.save(lucky);
        Category weak = newCategory(tenant, null);
        answered(lucky, 1);                // 100 %, but a single question
        answered(category, 3, 1, 1, 1, 0); // 4 of 5, whatever the earlier attempts
        answered(weak, 0, 0, 1, 0, 0, 0);  // 1 of 6
        Question deleted = answered(weak, 1);
        deleted.setDeleted(true);
        questionRepository.save(deleted);

        profile(student)
                .andExpect(jsonPath("$.mastery[*].categoryName")
                        .value(contains("Lucky", category.getName(), weak.getName())))
                .andExpect(jsonPath("$.mastery[*].percentage").value(contains(100.0, 80.0, 16.67)))
                .andExpect(jsonPath("$.mastery[*].answeredQuestions").value(contains(1, 5, 6)))
                .andExpect(jsonPath("$.bestCategory.categoryUuid").value(category.getUuid()))
                .andExpect(jsonPath("$.bestCategory.percentage").value(80.0));
        profile(newStudent(tenant)).andExpect(jsonPath("$.mastery.length()").value(0));
    }

    @Test
    void countsTodaysQuizzesAndAllTheStudyTime() throws Exception {
        quiz(student, NOW, 120);
        quiz(student, MONDAY.atStartOfDay(), 60);
        quiz(student, MONDAY.atStartOfDay().minusSeconds(1), 600);
        quiz(student, null, null); // started, not finished
        quiz(newStudent(tenant), NOW, 9999);
        MiniGame game = miniGameRepository.save(MiniGame.builder().tenant(tenant).name("Speed")
                .type(MiniGameType.SPEED_QUIZ).durationSeconds(45).build());
        miniGameResultRepository.save(MiniGameResult.builder().student(student).miniGame(game).clientResultId("g1")
                .durationSeconds(45).playedAt(NOW).build());

        profile(student)
                .andExpect(jsonPath("$.sessionsToday").value(2))
                .andExpect(jsonPath("$.studySeconds").value(825));
    }

    @Test
    void refusesStaff() throws Exception {
        User staff = userRepository.save(Staff.builder().tenant(tenant).email(UUID.randomUUID() + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
        profile(staff).andExpect(status().isBadRequest());
    }

    /** One question per number: how many right answers in a row, 0 when the last one was wrong. Returns the last question. */
    private Question answered(Category owner, int... repetitions) {
        Question question = null;
        for (int rightInARow : repetitions) {
            question = newMcq(owner, 1);
            statisticsRepository.save(statistics(question, 4, rightInARow));
        }
        return question;
    }

    private void quiz(Student owner, LocalDateTime completedAt, Integer seconds) {
        sessionRepository.save(QuizSession.builder().tenant(tenant).user(owner).sessionType(SessionType.TRAINING)
                .status(completedAt == null ? SessionStatus.IN_PROGRESS : SessionStatus.GRADED)
                .startedAt(NOW.minusDays(2)).completedAt(completedAt).durationSeconds(seconds).build());
    }

    private ResultActions profile(User user) throws Exception {
        return mockMvc.perform(get(ApiPaths.BASE + "/student/profile")
                .with(authentication(new UsernamePasswordAuthenticationToken(user, null,
                        AuthorityUtils.createAuthorityList(PermissionCodes.TENANT_SESSION_READ)))));
    }
}
