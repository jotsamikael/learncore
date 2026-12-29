package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.lesson.Lesson;
import com.dodibo.learncore.elearningcore.lesson.UserLessonProgress;
import com.dodibo.learncore.elearningcore.lesson.UserLessonProgressRepository;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.student.StudentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LessonXpTest extends QuizTestSupport {

    @Autowired StudentRepository studentRepository;
    @Autowired UserLessonProgressRepository progressRepository;

    @Test
    void eachLessonEarnsXpOnce() throws Exception {
        Question question = newMcq(category, 1);
        Lesson first = newLesson(1, question);
        Lesson second = newLesson(2, question);

        read(first).andExpect(jsonPath("$.xpEarned").value(0)).andExpect(jsonPath("$.status").value("AVAILABLE"));
        for (int i = 0; i < 2; i++) { // the second time is a retry: same answer, no more XP
            complete(first).andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("COMPLETED"))
                    .andExpect(jsonPath("$.xpEarned").value(10));
            assertThat(savedStudent().getXp()).isEqualTo(10);
        }
        read(first).andExpect(jsonPath("$.xpEarned").value(10));
        complete(second).andExpect(jsonPath("$.xpEarned").value(10));
        assertThat(savedStudent().getXp()).isEqualTo(20);
    }

    @Test
    void lockedLessonEarnsNothing() throws Exception {
        Question question = newMcq(category, 1);
        newLesson(1, question);
        complete(newLesson(2, question)).andExpect(status().isBadRequest());
        assertThat(savedStudent().getXp()).isZero();
    }

    @Test
    void lessonCompletedBeforeXpExistedEarnsNothing() throws Exception {
        Lesson lesson = newLesson(1, newMcq(category, 1));
        progressRepository.save(UserLessonProgress.builder().user(student).lesson(lesson)
                .completedAt(MONDAY.atStartOfDay()).build());
        complete(lesson).andExpect(status().isOk()).andExpect(jsonPath("$.xpEarned").value(0));
        assertThat(savedStudent().getXp()).isZero();
    }

    @Test
    void lessonXpCanRaiseTheLevel() throws Exception {
        student.addXp(995);
        userRepository.save(student);
        complete(newLesson(1, newMcq(category, 1)));
        assertThat(savedStudent().getXp()).isEqualTo(1005);
        assertThat(savedStudent().getLevel()).isEqualTo(2);
    }

    private Student savedStudent() {
        return studentRepository.findById(student.getId()).orElseThrow();
    }

    private ResultActions read(Lesson lesson) throws Exception {
        return call(HttpMethod.GET, lesson, "");
    }

    private ResultActions complete(Lesson lesson) throws Exception {
        return call(HttpMethod.POST, lesson, "/complete");
    }

    private ResultActions call(HttpMethod method, Lesson lesson, String action) throws Exception {
        return mockMvc.perform(request(method, ApiPaths.BASE + "/lesson-path/lessons/" + lesson.getUuid() + action)
                .with(authentication(new UsernamePasswordAuthenticationToken(student, null,
                        AuthorityUtils.createAuthorityList(PermissionCodes.TENANT_LESSON_PATH_READ,
                                PermissionCodes.TENANT_LESSON_PROGRESS_UPDATE)))));
    }
}
