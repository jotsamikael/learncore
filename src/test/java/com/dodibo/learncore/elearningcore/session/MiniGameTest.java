package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.mini_game.MiniGame;
import com.dodibo.learncore.elearningcore.mini_game.MiniGameRepository;
import com.dodibo.learncore.elearningcore.mini_game.MiniGameResult;
import com.dodibo.learncore.elearningcore.mini_game.MiniGameResultRepository;
import com.dodibo.learncore.elearningcore.mini_game.enums.MiniGameType;
import com.dodibo.learncore.elearningcore.mini_game.enums.Operation;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MiniGameTest extends QuizTestSupport {

    @Autowired MiniGameRepository miniGameRepository;
    @Autowired MiniGameResultRepository miniGameResultRepository;

    private MiniGame sums;

    @BeforeEach
    void createGame() {
        sums = miniGameRepository.save(calculation(tenant, "Calcul mental", 1).build());
    }

    @Test
    void eachTenantHasItsOwnGames() throws Exception {
        newMcq(category, 1);
        newGame(speedQuiz(tenant, category).name("Logique éclair"));
        MiniGame withdrawn = newGame(calculation(tenant, "Withdrawn", 3));
        withdrawn.setDeleted(true);
        miniGameRepository.save(withdrawn);
        newGame(speedQuiz(tenant, newCategory(tenant, null)).name("No question yet"));

        games(student).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(contains("Logique éclair", "Calcul mental")))
                .andExpect(jsonPath("$[0].type").value("SPEED_QUIZ"))
                .andExpect(jsonPath("$[0].speedQuiz.categoryUuid").value(category.getUuid()))
                .andExpect(jsonPath("$[0].calculation").isEmpty())
                .andExpect(jsonPath("$[1].uuid").value(sums.getUuid()))
                .andExpect(jsonPath("$[1].type").value("CALCULATION"))
                .andExpect(jsonPath("$[1].durationSeconds").value(60))
                .andExpect(jsonPath("$[1].speedQuiz").isEmpty())
                .andExpect(jsonPath("$[1].calculation.operations").value(contains("ADDITION", "DIVISION")))
                .andExpect(jsonPath("$[1].calculation.maxNumber").value(20));

        // Another academy never sees these games, and cannot use them
        User other = newStudent(newTenant());
        games(other).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        stats(other).andExpect(jsonPath("$.games.length()").value(0));
        send(other, sums.getUuid(), body("g1", 1, 1, 1, 5)).andExpect(status().isNotFound());
        send(student, withdrawn.getUuid(), body("g1", 1, 1, 1, 5)).andExpect(status().isNotFound());
    }

    @Test
    void speedQuizDrawsQuestionsThePhoneCanCorrect() throws Exception {
        Question direct = newMcq(category, 1);
        Question nested = newMcq(newCategory(tenant, category), 2);
        newWritten(category);
        newMcq(category, 0);                    // no right option
        newMcq(newCategory(tenant, null), 1);   // other category
        Question secret = newMcq(category, 1);
        newWeeklyQuiz(MONDAY, secret);
        MiniGame game = newGame(speedQuiz(tenant, category));

        questions(student, game).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].uuid").value(containsInAnyOrder(direct.getUuid(), nested.getUuid())))
                .andExpect(jsonPath("$[*].position").value(contains(1, 2)))
                .andExpect(jsonPath("$[0].options.length()").value(3))
                .andExpect(jsonPath("$[0].correction.correctOptionUuids").isNotEmpty());
        questions(student, newGame(speedQuiz(tenant, null))) // every category
                .andExpect(jsonPath("$.length()").value(3));

        questions(student, sums).andExpect(status().isBadRequest()); // the phone invents these
        questions(newStudent(newTenant()), game).andExpect(status().isNotFound());
        questions(student, newGame(speedQuiz(tenant, newCategory(tenant, null)))).andExpect(status().isNotFound());
    }

    @Test
    void speedQuizDrawsFiftyQuestionsAtMost() throws Exception {
        for (int i = 0; i < 52; i++) {
            newMcq(category, 1);
        }
        questions(student, newGame(speedQuiz(tenant, category))).andExpect(jsonPath("$.length()").value(50));
    }

    @Test
    void tellsWhenAScoreIsARecord() throws Exception {
        play("g1", 12, 12, 15, 60).andExpect(status().isOk())
                .andExpect(jsonPath("$.gameUuid").value(sums.getUuid()))
                .andExpect(jsonPath("$.score").value(12))
                .andExpect(jsonPath("$.bestScore").value(12))
                .andExpect(jsonPath("$.newRecord").value(true));
        play("g2", 9, 9, 10, 60)
                .andExpect(jsonPath("$.bestScore").value(12))
                .andExpect(jsonPath("$.newRecord").value(false));
        play("g3", 12, 12, 12, 60).andExpect(jsonPath("$.newRecord").value(false)); // only equalled

        String other = newGame(calculation(tenant, "Divisions", 2)).getUuid(); // one record per game
        send(student, other, body("g4", 0, 0, 4, 60)).andExpect(jsonPath("$.newRecord").value(false));
        send(student, other, body("g5", 5, 5, 5, 60)).andExpect(jsonPath("$.newRecord").value(true));
    }

    @Test
    void aGameSentTwiceCountsOnce() throws Exception {
        play("same", 12, 12, 15, 60);
        play("same", 12, 12, 15, 60).andExpect(status().isOk())
                .andExpect(jsonPath("$.bestScore").value(12))
                .andExpect(jsonPath("$.newRecord").value(true));
        send(student, newGame(calculation(tenant, "Divisions", 2)).getUuid(), body("same", 1, 1, 1, 5))
                .andExpect(status().isBadRequest());
        stats(student).andExpect(jsonPath("$.gamesPlayed").value(1));

        // Two phones may choose the same id
        send(newStudent(tenant), sums.getUuid(), body("same", 3, 3, 3, 60)).andExpect(jsonPath("$.score").value(3));
    }

    @Test
    void statisticsCoverTheTenantsGamesForThisStudentOnly() throws Exception {
        String divisions = newGame(calculation(tenant, "Divisions", 2)).getUuid();
        newGame(calculation(tenant, "Never played", 3));
        newGame(speedQuiz(tenant, category)); // cannot be played: no question
        play("g1", 24, 20, 20, 60);
        play("g2", 10, 10, 25, 90);
        send(student, divisions, body("g3", 0, 0, 0, 5));
        send(newStudent(tenant), sums.getUuid(), body("g1", 99, 99, 99, 600));

        stats(student).andExpect(status().isOk())
                .andExpect(jsonPath("$.gamesPlayed").value(3))
                .andExpect(jsonPath("$.totalDurationSeconds").value(155))
                .andExpect(jsonPath("$.games[*].name").value(contains("Calcul mental", "Divisions", "Never played")))
                .andExpect(jsonPath("$.games[0].gameUuid").value(sums.getUuid()))
                .andExpect(jsonPath("$.games[0].type").value("CALCULATION"))
                .andExpect(jsonPath("$.games[0].gamesPlayed").value(2))
                .andExpect(jsonPath("$.games[0].bestScore").value(24))
                .andExpect(jsonPath("$.games[0].accuracyPercentage").value(66.67)) // 30 out of 45
                .andExpect(jsonPath("$.games[1].bestScore").value(0))
                .andExpect(jsonPath("$.games[1].accuracyPercentage").isEmpty()) // stopped before any answer
                .andExpect(jsonPath("$.games[2].gamesPlayed").value(0))
                .andExpect(jsonPath("$.games[2].bestScore").isEmpty());
    }

    @Test
    void earnsNoXp() throws Exception {
        play("g1", 24, 20, 20, 60);
        assertThat(userRepository.findById(student.getId()).orElseThrow())
                .hasFieldOrPropertyWithValue("xp", student.getXp());
    }

    @Test
    void keepsThePhoneTimeUnlessItIsInTheFuture() throws Exception {
        LocalDateTime now = MONDAY.atTime(12, 0);
        LocalDateTime yesterday = now.minusDays(1);
        assertThat(playedAt("offline", yesterday)).isEqualTo(yesterday);
        assertThat(playedAt("wrong-clock", now.plusHours(5))).isEqualTo(now);
        play("no-time", 1, 1, 1, 5);
        assertThat(saved("no-time").getPlayedAt()).isEqualTo(now);
    }

    @ParameterizedTest
    @CsvSource({
            "5, 6, 5, 60",      // more right answers than answers
            "5, 0, 5, 60",      // points without a right answer
            "-1, 0, 5, 60",
            "100001, 5, 5, 60",
            "5, 5, 1001, 60",
            "5, 5, 5, 3601"
    })
    void refusesImpossibleResults(int score, int correct, int total, int seconds) throws Exception {
        play("bad", score, correct, total, seconds).andExpect(status().isBadRequest());
        stats(student).andExpect(jsonPath("$.gamesPlayed").value(0));
    }

    @Test
    void refusesMissingFieldsUnknownGamesAndStaff() throws Exception {
        send(student, sums.getUuid(), "{}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.length()").value(5));
        send(student, "mg_unknown", body("g1", 1, 1, 1, 5)).andExpect(status().isNotFound());

        User staff = userRepository.save(Staff.builder().tenant(tenant)
                .email(UUID.randomUUID() + "@test.local").password("x").roles(List.of()).activated(true).build());
        send(staff, sums.getUuid(), body("g1", 1, 1, 1, 5)).andExpect(status().isBadRequest());
        stats(staff).andExpect(status().isBadRequest());
        games(staff).andExpect(status().isBadRequest());
    }

    private LocalDateTime playedAt(String id, LocalDateTime phoneTime) throws Exception {
        String playedAt = phoneTime.atZone(ZoneId.systemDefault()).toInstant().toString();
        send(student, sums.getUuid(), body(id, 1, 1, 1, 5).replace("}", ",\"playedAt\":\"" + playedAt + "\"}"))
                .andExpect(status().isOk());
        return saved(id).getPlayedAt();
    }

    private MiniGameResult saved(String id) {
        return miniGameResultRepository.findByStudent_IdAndClientResultId(student.getId(), id).orElseThrow();
    }

    private ResultActions play(String id, int score, int correct, int total, int seconds) throws Exception {
        return send(student, sums.getUuid(), body(id, score, correct, total, seconds));
    }

    private static String body(String id, int score, int correct, int total, int seconds) {
        return """
                {"clientResultId":"%s","score":%d,"correct":%d,"total":%d,"durationSeconds":%d}"""
                .formatted(id, score, correct, total, seconds);
    }

    private ResultActions send(User user, String game, String body) throws Exception {
        return mockMvc.perform(post(ApiPaths.BASE + "/mini-games/" + game + "/results")
                .with(authentication(as(user, PermissionCodes.TENANT_SESSION_CREATE)))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private MiniGame newGame(MiniGame.MiniGameBuilder game) {
        return miniGameRepository.save(game.build());
    }

    private static MiniGame.MiniGameBuilder calculation(Tenant owner, String name, int order) {
        return MiniGame.builder().tenant(owner).name(name).type(MiniGameType.CALCULATION).durationSeconds(60)
                .displayOrder(order).operations(List.of(Operation.ADDITION, Operation.DIVISION)).maxNumber(20);
    }

    /** @param source null for every category */
    private static MiniGame.MiniGameBuilder speedQuiz(Tenant owner, Category source) {
        return MiniGame.builder().tenant(owner).name("Speed").type(MiniGameType.SPEED_QUIZ).durationSeconds(120)
                .category(source);
    }

    private ResultActions games(User user) throws Exception {
        return read(user, "/mini-games");
    }

    private ResultActions questions(User user, MiniGame game) throws Exception {
        return read(user, "/mini-games/" + game.getUuid() + "/questions");
    }

    private ResultActions stats(User user) throws Exception {
        return read(user, "/stats/mini-games");
    }

    private ResultActions read(User user, String path) throws Exception {
        return mockMvc.perform(get(ApiPaths.BASE + path)
                .with(authentication(as(user, PermissionCodes.TENANT_SESSION_READ))));
    }

    private static UsernamePasswordAuthenticationToken as(User user, String permission) {
        return new UsernamePasswordAuthenticationToken(user, null, AuthorityUtils.createAuthorityList(permission));
    }
}
