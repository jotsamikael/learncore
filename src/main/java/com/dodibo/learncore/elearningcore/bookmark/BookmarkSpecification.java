package com.dodibo.learncore.elearningcore.bookmark;

import com.dodibo.learncore.elearningcore.bookmark.dto.FindBookmarkQuery;
import org.springframework.data.jpa.domain.Specification;

public final class BookmarkSpecification {

    private BookmarkSpecification() {
    }

    public static Specification<Bookmark> fromQuery(FindBookmarkQuery query, Long tenantId, Long userId) {
        return Specification.where(belongsToTenant(tenantId))
                .and(belongsToUser(userId))
                .and(questionStillExists())
                .and(hasQuestionUuid(query.getQuestionUuid()));
    }

    private static Specification<Bookmark> belongsToTenant(Long tenantId) {
        return (root, cq, cb) -> cb.equal(root.get("tenant").get("id"), tenantId);
    }

    private static Specification<Bookmark> belongsToUser(Long userId) {
        return (root, cq, cb) -> cb.equal(root.get("user").get("id"), userId);
    }

    /** The bookmark itself stays, so it comes back if staff restore the question. */
    private static Specification<Bookmark> questionStillExists() {
        return (root, cq, cb) -> cb.isFalse(root.get("question").get("isDeleted"));
    }

    private static Specification<Bookmark> hasQuestionUuid(String questionUuid) {
        return (root, cq, cb) -> questionUuid == null || questionUuid.isBlank()
                ? cb.conjunction()
                : cb.equal(root.get("question").get("uuid"), questionUuid);
    }
}
