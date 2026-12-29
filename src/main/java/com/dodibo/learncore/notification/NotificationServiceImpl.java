package com.dodibo.learncore.notification;

import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuiz;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuizRepository;
import com.dodibo.learncore.elearningcore.session.QuizQuestionRepository;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuiz;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuizRepository;
import com.dodibo.learncore.notification.dto.Recipient;
import com.dodibo.learncore.notification.push.PushMessage;
import com.dodibo.learncore.notification.push.PushOutcome;
import com.dodibo.learncore.notification.push.PushSender;
import com.dodibo.learncore.student.StudentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Not transactional on purpose: no database connection is held while waiting for Firebase. */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private static final int STUDENTS_PER_BATCH = 200;

    private final DailyQuizRepository dailyQuizRepository;
    private final WeeklyQuizRepository weeklyQuizRepository;
    private final QuizQuestionRepository quizQuestionRepository;
    private final StudentDeviceRepository studentDeviceRepository;
    private final SentNotificationRepository sentNotificationRepository;
    private final StudentRepository studentRepository;
    private final PushSender pushSender;
    private final Clock clock;

    @Override
    public void remindOfDailyQuiz() {
        for (DailyQuiz quiz : dailyQuizRepository.findByQuizDateAndIsDeletedFalseAndTenant_ActiveTrue(today())) {
            if (quizQuestionRepository.countUsableDailyQuestions(quiz.getId()) > 0) {
                send(NotificationType.DAILY_QUIZ_REMINDER, studentDeviceRepository.findForDailyQuiz(quiz.getId()));
            }
        }
    }

    @Override
    public void announceExam() {
        for (WeeklyQuiz exam : findExams(today())) {
            if (quizQuestionRepository.countUsableWeeklyQuestions(exam.getId()) > 0) {
                send(NotificationType.WEEKLY_QUIZ_OPENING, studentDeviceRepository.findForExamOpening(exam.getId()));
            }
        }
    }

    @Override
    public void announceResults() {
        for (WeeklyQuiz exam : findExams(WeeklyQuiz.weekStartReviewableSince(today()))) {
            send(NotificationType.RESULTS_AVAILABLE, studentDeviceRepository.findForExamResults(exam.getId()));
        }
    }

    private List<WeeklyQuiz> findExams(LocalDate weekStart) {
        return weeklyQuizRepository.findByWeekStartAndIsDeletedFalseAndTenant_ActiveTrue(weekStart);
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private void send(NotificationType type, List<Recipient> recipients) {
        for (int i = 0; i < recipients.size(); i += STUDENTS_PER_BATCH) {
            sendBatch(type, recipients.subList(i, Math.min(i + STUDENTS_PER_BATCH, recipients.size())));
        }
    }

    private void sendBatch(NotificationType type, List<Recipient> recipients) {
        List<SentNotification> saved;
        try {
            // Before sending: if the server stops in between, a student misses one rather than gets it twice
            saved = sentNotificationRepository.saveAllAndFlush(
                    recipients.stream().map(recipient -> toSent(type, recipient)).toList());
        } catch (DataIntegrityViolationException exception) {
            log.info("{}: batch left for the next run, a student was just notified or deleted", type);
            return;
        }

        Map<Long, String> targets = recipients.stream()
                .collect(Collectors.toMap(Recipient::studentId, Recipient::targetUuid));
        List<StudentDevice> devices = studentDeviceRepository.findByStudent_IdIn(targets.keySet());
        List<PushOutcome> outcomes = pushSender.send(devices.stream()
                .map(device -> new PushMessage(device.getToken(), type, targets.get(device.getStudent().getId())))
                .toList());

        forgetGonePhones(devices, outcomes);
        allowRetry(saved, devices, outcomes);
        log.info("{}: {} students, {}", type, recipients.size(),
                outcomes.stream().collect(Collectors.groupingBy(Function.identity(), Collectors.counting())));
    }

    private void forgetGonePhones(List<StudentDevice> devices, List<PushOutcome> outcomes) {
        List<Long> gone = new ArrayList<>();
        for (int i = 0; i < devices.size(); i++) {
            if (outcomes.get(i) == PushOutcome.PHONE_GONE) {
                gone.add(devices.get(i).getId());
            }
        }
        if (!gone.isEmpty()) {
            studentDeviceRepository.deleteAllByIdInBatch(gone);
        }
    }

    /** The next run tries again for the students none of whose phones could be reached because of Firebase. */
    private void allowRetry(List<SentNotification> saved, List<StudentDevice> devices, List<PushOutcome> outcomes) {
        Set<Long> unavailable = new HashSet<>();
        Set<Long> reached = new HashSet<>();
        for (int i = 0; i < devices.size(); i++) {
            Long studentId = devices.get(i).getStudent().getId();
            if (outcomes.get(i) == PushOutcome.UNAVAILABLE) {
                unavailable.add(studentId);
            } else if (outcomes.get(i) == PushOutcome.SENT) {
                reached.add(studentId);
            }
        }
        unavailable.removeAll(reached);
        List<SentNotification> toRetry = saved.stream()
                .filter(notification -> unavailable.contains(notification.getStudent().getId()))
                .toList();
        if (!toRetry.isEmpty()) {
            sentNotificationRepository.deleteAllInBatch(toRetry);
        }
    }

    private SentNotification toSent(NotificationType type, Recipient recipient) {
        return SentNotification.builder()
                .student(studentRepository.getReferenceById(recipient.studentId()))
                .type(type)
                .targetUuid(recipient.targetUuid())
                .sentAt(LocalDateTime.now(clock))
                .build();
    }
}
