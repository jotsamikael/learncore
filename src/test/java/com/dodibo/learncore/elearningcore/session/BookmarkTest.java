package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.user.User;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BookmarkTest extends QuizTestSupport {

    @Test
    void listsTheSavedQuestionsWithTheirSubject() throws Exception {
        Category logic = newCategory(tenant, null);
        logic.setName(" Logique ");
        categoryRepository.save(logic);
        Question question = newMcq(logic, 1);
        Question written = newWritten(category);
        String uuid = uuidOf(save(student, question).andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryName").value("Logique")));
        save(student, written);
        save(newStudent(tenant), newMcq(category, 1));

        list(student).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].questionUuid")
                        .value(containsInAnyOrder(question.getUuid(), written.getUuid())))
                .andExpect(jsonPath("$.content[?(@.uuid == '" + uuid + "')].categoryUuid")
                        .value(contains(logic.getUuid())))
                .andExpect(jsonPath("$.content[?(@.uuid == '" + uuid + "')].categoryName").value(contains("Logique")))
                .andExpect(jsonPath("$.content[?(@.uuid == '" + uuid + "')].questionText").value(contains("Question")));
    }

    @Test
    void savingTwiceKeepsOneBookmark() throws Exception {
        Question question = newMcq(category, 1);
        String uuid = uuidOf(save(student, question));
        save(student, question).andExpect(status().isCreated()).andExpect(jsonPath("$.uuid").value(uuid));
        list(student).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void removedAndDeletedQuestionsLeaveTheList() throws Exception {
        Question removed = newMcq(category, 1);
        Question deleted = newMcq(category, 1);
        String uuid = uuidOf(save(student, removed));
        save(student, deleted);
        deleted.setDeleted(true);
        questionRepository.save(deleted);

        list(student).andExpect(jsonPath("$.content[*].uuid").value(contains(uuid)));
        remove(newStudent(tenant), uuid).andExpect(status().isNotFound()); // someone else's
        remove(student, uuid).andExpect(status().isNoContent());
        remove(student, uuid).andExpect(status().isNotFound());
        list(student).andExpect(jsonPath("$.totalElements").value(0));
        save(student, removed).andExpect(status().isCreated()); // can be saved again
        list(student).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void refusesUnknownAndForeignQuestions() throws Exception {
        save(student, newMcq(newCategory(newTenant(), null), 1)).andExpect(status().isNotFound());
        save(student, "").andExpect(status().isBadRequest());
    }

    @Test
    void longListsDoNotCostMoreQueries() throws Exception {
        save(student, newWritten(newCategory(tenant, null)));
        long shortList = queriesToList();
        for (int i = 0; i < 8; i++) {
            save(student, newWritten(newCategory(tenant, null)));
        }
        assertThat(queriesToList()).isEqualTo(shortList);
    }

    private long queriesToList() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        list(student).andExpect(status().isOk());
        return statistics.getPrepareStatementCount();
    }

    private ResultActions save(User user, Question question) throws Exception {
        return save(user, question.getUuid());
    }

    private ResultActions save(User user, String questionUuid) throws Exception {
        return send(user, PermissionCodes.TENANT_BOOKMARK_CREATE, post(ApiPaths.BASE + "/bookmarks")
                .contentType(MediaType.APPLICATION_JSON).content("{\"questionUuid\":\"" + questionUuid + "\"}"));
    }

    private ResultActions list(User user) throws Exception {
        return send(user, PermissionCodes.TENANT_BOOKMARK_READ, get(ApiPaths.BASE + "/bookmarks"));
    }

    private ResultActions remove(User user, String uuid) throws Exception {
        return send(user, PermissionCodes.TENANT_BOOKMARK_DELETE, delete(ApiPaths.BASE + "/bookmarks/" + uuid));
    }

    private ResultActions send(User user, String permission, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(authentication(new UsernamePasswordAuthenticationToken(
                user, null, AuthorityUtils.createAuthorityList(permission)))));
    }
}
