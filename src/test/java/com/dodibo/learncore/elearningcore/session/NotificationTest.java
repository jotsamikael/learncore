package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import com.dodibo.learncore.notification.NotificationService;
import com.dodibo.learncore.notification.NotificationType;
import com.dodibo.learncore.notification.StudentDeviceRepository;
import com.dodibo.learncore.notification.push.PushMessage;
import com.dodibo.learncore.notification.push.PushOutcome;
import com.dodibo.learncore.notification.push.PushSender;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Who receives a notification, and when. Firebase is replaced by a list of the messages sent. */
class NotificationTest extends QuizTestSupport {

    @Autowired NotificationService notificationService;
    @Autowired StudentDeviceRepository deviceRepository;
    @MockitoBean PushSender pushSender;

    private final List<PushMessage> sent = new ArrayList<>();
    private final Map<String, PushOutcome> outcomes = new HashMap<>();
    private String phone;

    @BeforeEach
    void registerPhone() throws Exception {
        deviceRepository.deleteAll(); // the other tests leave students of their own
        when(pushSender.send(anyList())).thenAnswer(call -> {
            List<PushMessage> messages = call.getArgument(0);
            sent.addAll(messages);
            return messages.stream().map(m -> outcomes.getOrDefault(m.token(), PushOutcome.SENT)).toList();
        });
        phone = newPhone(student);
    }

    @Test
    void remindsOnceOfTheDailyQuiz() throws Exception {
        String secondPhone = newPhone(student);
        newDailyQuiz(MONDAY, newMcq(category, 1));
        newPhone(newStudent(newTenant())); // another academy, without a quiz

        notificationService.remindOfDailyQuiz();
        assertThat(sent).extracting(PushMessage::token).containsExactlyInAnyOrder(phone, secondPhone);
        assertThat(sent.getFirst().type()).isEqualTo(NotificationType.DAILY_QUIZ_REMINDER);
        assertThat(sent.getFirst().targetUuid()).startsWith("dq_");

        notificationService.remindOfDailyQuiz();
        assertThat(sent).hasSize(2);
    }

    @Test
    void remindsOnlyStudentsWhoStillHaveToDoTheQuiz() throws Exception {
        Question question = newMcq(category, 1);
        newDailyQuiz(MONDAY, question);
        submit(uuidOf(start("\"sessionType\":\"DAILY\"")), choice(question, 0)).andExpect(status().isOk());
        Student started = newStudent(tenant);
        String startedPhone = newPhone(started);
        start(started, "\"sessionType\":\"DAILY\"").andExpect(status().isCreated());
        newPhone(changed(s -> s.setDailyQuizReminder(false)));
        newPhone(changed(s -> s.setAccountLocked(true)));

        notificationService.remindOfDailyQuiz();
        assertThat(sent).extracting(PushMessage::token).containsExactly(startedPhone);
    }

    @Test
    void saysNothingAboutAQuizThatCannotBeTaken() {
        newDailyQuiz(MONDAY, newMcq(category, 0)); // no right option
        newDailyQuiz(MONDAY.plusDays(1), newMcq(category, 1));
        newWeeklyQuiz(MONDAY);
        notificationService.remindOfDailyQuiz();
        notificationService.announceExam();

        // Nor for an academy that is switched off
        newWeeklyQuiz(MONDAY.plusDays(7), newMcq(category, 1));
        tenant.setActive(false);
        tenant = tenantRepository.save(tenant);
        todayIs(MONDAY.plusDays(1));
        notificationService.remindOfDailyQuiz();
        todayIs(MONDAY.plusDays(7));
        notificationService.announceExam();
        assertThat(sent).isEmpty();
    }

    @Test
    void announcesTheExamOnItsFirstDay() throws Exception {
        newWeeklyQuiz(MONDAY, newMcq(category, 1));
        start("\"sessionType\":\"WEEKLY\"").andExpect(status().isCreated()); // knows already
        String other = newPhone(newStudent(tenant));
        newPhone(changed(s -> s.setWeeklyQuizOpening(false)));

        todayIs(MONDAY.plusDays(1));
        notificationService.announceExam();
        assertThat(sent).isEmpty();

        todayIs(MONDAY);
        notificationService.announceExam();
        assertThat(sent).extracting(PushMessage::token).containsExactly(other);
        assertThat(sent.getFirst().type()).isEqualTo(NotificationType.WEEKLY_QUIZ_OPENING);
    }

    @Test
    void announcesResultsTheDayTheReviewOpens() throws Exception {
        Question question = newMcq(category, 1);
        Question essay = written("x", 1, GradingStrategy.AI);
        newWeeklyQuiz(MONDAY, question, essay);
        String session = uuidOf(start("\"sessionType\":\"WEEKLY\""));
        submit(session, choice(question, 0)).andExpect(status().isOk());

        Student waiting = newStudent(tenant); // the essay is not graded yet
        newPhone(waiting);
        String waitingSession = uuidOf(start(waiting, "\"sessionType\":\"WEEKLY\""));
        submit(waiting, waitingSession, body(text(essay, "answer"))).andExpect(status().isAccepted());
        newPhone(newStudent(tenant)); // did not take the exam

        for (LocalDate tooEarly : List.of(MONDAY, MONDAY.plusDays(7))) {
            todayIs(tooEarly);
            notificationService.announceResults();
        }
        assertThat(sent).isEmpty();

        todayIs(MONDAY.plusDays(8));
        notificationService.announceResults();
        notificationService.announceResults();
        assertThat(sent).containsExactly(new PushMessage(phone, NotificationType.RESULTS_AVAILABLE, session));
    }

    @Test
    void retriesOnlyWhenFirebaseIsUnavailable() throws Exception {
        newDailyQuiz(MONDAY, newMcq(category, 1));
        String uninstalled = newPhone(newStudent(tenant));
        String refused = newPhone(newStudent(tenant));
        outcomes.putAll(Map.of(phone, PushOutcome.UNAVAILABLE,
                uninstalled, PushOutcome.PHONE_GONE, refused, PushOutcome.REFUSED));

        notificationService.remindOfDailyQuiz();
        assertThat(sent).hasSize(3);
        assertThat(deviceRepository.findByToken(uninstalled)).isEmpty();
        assertThat(deviceRepository.findByToken(refused)).isPresent();

        sent.clear();
        outcomes.clear();
        notificationService.remindOfDailyQuiz();
        notificationService.remindOfDailyQuiz();
        assertThat(sent).extracting(PushMessage::token).containsExactly(phone);
    }

    @Test
    void aStudentReachedOnOnePhoneIsNotNotifiedAgain() throws Exception {
        newDailyQuiz(MONDAY, newMcq(category, 1));
        outcomes.put(newPhone(student), PushOutcome.UNAVAILABLE);
        notificationService.remindOfDailyQuiz();
        notificationService.remindOfDailyQuiz();
        assertThat(sent).hasSize(2);
    }

    @Test
    void aPhoneBelongsToTheLastStudentWhoSignedIn() throws Exception {
        device(HttpMethod.PUT, student, phone).andExpect(status().isNoContent()); // sent again
        assertThat(ownersOf(phone)).containsExactly(student.getId());

        Student next = newStudent(tenant);
        device(HttpMethod.PUT, next, phone).andExpect(status().isNoContent());
        device(HttpMethod.DELETE, student, phone).andExpect(status().isNoContent()); // no longer theirs
        assertThat(ownersOf(phone)).containsExactly(next.getId());

        device(HttpMethod.DELETE, next, phone).andExpect(status().isNoContent());
        assertThat(ownersOf(phone)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{'token':'t'}", "{'token':'t','platform':'WINDOWS'}",
            "{'token':' ','platform':'IOS'}", "{'token':'é','platform':'IOS'}"})
    void refusesInvalidPhones(String body) throws Exception {
        device(HttpMethod.PUT, student, "/student/devices", body.replace('\'', '"'))
                .andExpect(status().isBadRequest());
    }

    @Test
    void staffCannotRegisterAPhone() throws Exception {
        User staff = userRepository.save(Staff.builder().tenant(tenant).email(UUID.randomUUID() + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
        device(HttpMethod.PUT, staff, UUID.randomUUID().toString()).andExpect(status().isBadRequest());
    }

    private Student changed(java.util.function.Consumer<Student> change) {
        Student other = newStudent(tenant);
        change.accept(other);
        return userRepository.save(other);
    }

    private List<Long> ownersOf(String token) {
        return deviceRepository.findByToken(token).stream().map(d -> d.getStudent().getId()).toList();
    }

    private String newPhone(User owner) throws Exception {
        String token = UUID.randomUUID().toString();
        device(HttpMethod.PUT, owner, token).andExpect(status().isNoContent());
        return token;
    }

    private ResultActions device(HttpMethod method, User user, String token) throws Exception {
        return device(method, user, "/student/devices",
                "{\"token\":\"%s\",\"platform\":\"ANDROID\"}".formatted(token));
    }

    private ResultActions device(HttpMethod method, User user, String path, String body) throws Exception {
        return mockMvc.perform(request(method, ApiPaths.BASE + path)
                .with(authentication(new UsernamePasswordAuthenticationToken(user, null, List.of())))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
