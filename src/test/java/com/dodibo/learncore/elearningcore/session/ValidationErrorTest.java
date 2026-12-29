package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Validation errors name the field they are about. */
class ValidationErrorTest extends QuizTestSupport {

    @Test
    void namesTheMissingField() throws Exception {
        create("MCQ", null, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors",
                        contains("categoryUuid: must not be blank", "categoryUuid: must not be null")));
    }

    @Test
    void namesTheMissingFieldOfTheWrittenAnswer() throws Exception {
        create("ESSAY", category.getUuid(), "{\"maxScore\":1,\"gradingStrategy\":\"EXACT_MATCH\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("referenceAnswer: ")));
    }

    private ResultActions create(String type, String categoryUuid, String writtenAnswerConfig) throws Exception {
        Staff staff = userRepository.save(Staff.builder().tenant(tenant).email(UUID.randomUUID() + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
        var request = multipart(ApiPaths.BASE + "/questions");
        request.param("difficultyLevel", "MEDIUM").param("questionType", type).param("questionText", "2 + 2 ?")
                .header("Accept-Language", "en")
                .with(authentication(new UsernamePasswordAuthenticationToken(staff, null,
                        AuthorityUtils.createAuthorityList(PermissionCodes.TENANT_QUESTION_CREATE))));
        if (categoryUuid != null) {
            request.param("categoryUuid", categoryUuid);
        }
        if (writtenAnswerConfig != null) {
            request.param("writtenAnswerConfig", writtenAnswerConfig);
        }
        return mockMvc.perform(request);
    }
}
