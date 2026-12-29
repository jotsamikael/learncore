package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.bookmark.Bookmark;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.exception.FileUploadFailedException;
import com.dodibo.learncore.fileUpload.FilePurpose;
import com.dodibo.learncore.fileUpload.FileUploadResult;
import com.dodibo.learncore.fileUpload.FileUploadService;
import com.dodibo.learncore.security.JwtService;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Requests carry a real token, because deleting an account must also end its sessions. */
class StudentSettingsTest extends QuizTestSupport {

    private static final String PASSWORD = "password1";
    private static final String AVATAR = "https://res.cloudinary.com/demo/image/upload/v1/app/me.png";
    private static final MockMultipartFile PICTURE =
            new MockMultipartFile("avatar", "new.png", "image/png", new byte[]{1});

    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtService jwtService;
    @MockitoBean FileUploadService fileUploadService;

    @BeforeEach
    void givePassword() {
        student.setPassword(passwordEncoder.encode(PASSWORD));
        student.setAvatarUrl(AVATAR);
        student = userRepository.save(student);
    }

    // ---- Notifications ----

    @Test
    void savesTheThreeChoices() throws Exception {
        choose(student, "{\"dailyQuizReminder\":false,\"weeklyQuizOpening\":true,\"resultsAvailable\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyQuizReminder").value(false))
                .andExpect(jsonPath("$.weeklyQuizOpening").value(true))
                .andExpect(jsonPath("$.resultsAvailable").value(false));

        Student saved = (Student) userRepository.findById(student.getId()).orElseThrow();
        assertThat(saved.isDailyQuizReminder()).isFalse();
        assertThat(saved.isWeeklyQuizOpening()).isTrue();
        assertThat(saved.isResultsAvailable()).isFalse();
    }

    @Test
    void refusesAMissingChoiceAndStaff() throws Exception {
        choose(student, "{\"dailyQuizReminder\":false}").andExpect(status().isBadRequest());
        choose(newStaff(), "{\"dailyQuizReminder\":true,\"weeklyQuizOpening\":true,\"resultsAvailable\":true}")
                .andExpect(status().isBadRequest());
        assertThat(((Student) userRepository.findById(student.getId()).orElseThrow()).isDailyQuizReminder()).isTrue();
    }

    // ---- Picture ----

    @Test
    void aNewPictureReplacesTheOldOneOnCloudinary() throws Exception {
        String newAvatar = AVATAR.replace("me", "new");
        when(fileUploadService.uploadImage(any(), eq(FilePurpose.PROFILE_PICTURE)))
                .thenReturn(new FileUploadResult(newAvatar, "app/new", "new.png", "image/png", 1));

        updateProfile(PICTURE, null).andExpect(status().isOk()).andExpect(jsonPath("$.avatarUrl").value(newAvatar));

        verify(fileUploadService, timeout(5000)).deleteImage(AVATAR);
        verify(fileUploadService, never()).deleteImage(newAvatar);
    }

    @Test
    void keepsThePictureWhenItIsNotReplaced() throws Exception {
        updateProfile(null, "Awa").andExpect(status().isOk());
        when(fileUploadService.uploadImage(any(), any())).thenThrow(new FileUploadFailedException("down", null));
        updateProfile(PICTURE, null).andExpect(status().is5xxServerError());

        assertThat(userRepository.findById(student.getId()).orElseThrow().getAvatarUrl()).isEqualTo(AVATAR);
        verify(fileUploadService, after(300).never()).deleteImage(any());
    }

    // ---- Account deletion ----

    @Test
    void deletesTheAccountAndItsData() throws Exception {
        Question question = newMcq(category, 1);
        newDailyQuiz(MONDAY, question);
        submit(uuidOf(start("\"sessionType\":\"DAILY\"")), choice(question, 0)).andExpect(status().isOk());
        bookmarkRepository.save(Bookmark.builder().tenant(tenant).user(student).question(question).build());
        String token = jwtService.generateAccessToken(student);

        deleteAccount(token, PASSWORD).andExpect(status().isNoContent());

        assertThat(userRepository.existsById(student.getId())).isFalse();
        assertThat(sessionRepository.findActiveDates(student.getId())).isEmpty();
        verify(fileUploadService, timeout(5000)).deleteImage(AVATAR);
        assertThat(questionRepository.existsById(question.getId())).isTrue();

        // The token had not expired, but its account is gone
        mockMvc.perform(authorized(get(ApiPaths.BASE + "/users/me"), token)).andExpect(status().isUnauthorized());
        deleteAccount(token, PASSWORD).andExpect(status().isUnauthorized());

        // The same email and username can register again
        userRepository.save(Student.builder().tenant(tenant).username(student.getUsername()).email(student.getEmail())
                .password("x").roles(List.of()).build());
    }

    @Test
    void aWrongPasswordDeletesNothing() throws Exception {
        String token = jwtService.generateAccessToken(student);
        deleteAccount(token, "wrong").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.businessErrorCode").value(304));
        deleteAccount(token, "").andExpect(status().isBadRequest());
        mockMvc.perform(authorized(delete(ApiPaths.BASE + "/users/me"), token)).andExpect(status().is4xxClientError());

        assertThat(userRepository.existsById(student.getId())).isTrue();
        verify(fileUploadService, never()).deleteImage(any());
    }

    @Test
    void staffCannotDeleteThemselves() throws Exception {
        User staff = newStaff();
        deleteAccount(jwtService.generateAccessToken(staff), PASSWORD).andExpect(status().isBadRequest());
        assertThat(userRepository.existsById(staff.getId())).isTrue();
    }

    private User newStaff() {
        return userRepository.save(Staff.builder().tenant(tenant).email(UUID.randomUUID() + "@test.local")
                .password(passwordEncoder.encode(PASSWORD)).roles(List.of()).activated(true).build());
    }

    private ResultActions choose(User user, String json) throws Exception {
        return mockMvc.perform(authorized(put(ApiPaths.BASE + "/student/notifications"),
                jwtService.generateAccessToken(user)).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions updateProfile(MockMultipartFile avatar, String firstname) throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart(HttpMethod.PATCH, ApiPaths.BASE + "/users/me");
        if (avatar != null) {
            request.file(avatar);
        }
        if (firstname != null) {
            request.param("firstname", firstname);
        }
        return mockMvc.perform(authorized(request, jwtService.generateAccessToken(student)));
    }

    private ResultActions deleteAccount(String token, String password) throws Exception {
        return mockMvc.perform(authorized(delete(ApiPaths.BASE + "/users/me"), token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"" + password + "\"}"));
    }

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B authorized(B request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }
}
