package com.dodibo.learncore.elearningcore.question.importer;

import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.grading.AnswerNormalizer;

import java.util.List;
import java.util.function.Predicate;

/**
 * Finds a tenant's category from its slug, uuid or name, optionally narrowed by language code.
 */
final class CategoryLookup {

    private final List<Category> categories;

    CategoryLookup(List<Category> categories) {
        this.categories = categories;
    }

    /** @throws IllegalArgumentException with a user-facing message when there is no single match */
    Category find(String reference, String languageCode) {
        String name = AnswerNormalizer.normalizeText(reference);
        // Slugs and uuids are unique, so they win over names.
        List<Category> matches = matching(c -> reference.equalsIgnoreCase(c.getSlug().strip()) || reference.equals(c.getUuid()));
        if (matches.isEmpty()) {
            matches = matching(c -> name.equals(AnswerNormalizer.normalizeText(c.getName())));
        }
        if (matches.isEmpty()) {
            throw new IllegalArgumentException("Category \"" + reference + "\" does not exist");
        }
        if (languageCode != null) {
            matches = matches.stream()
                    .filter(c -> c.getLanguage() != null && languageCode.equalsIgnoreCase(c.getLanguage().getCode()))
                    .toList();
            if (matches.isEmpty()) {
                throw new IllegalArgumentException(
                        "Category \"" + reference + "\" is not in language \"" + languageCode + "\"");
            }
        }
        if (matches.size() > 1) {
            throw new IllegalArgumentException("Several categories are named \"" + reference
                    + "\". Use the slug instead: "
                    + String.join(", ", matches.stream().map(Category::getSlug).sorted().toList()));
        }
        return matches.getFirst();
    }

    private List<Category> matching(Predicate<Category> predicate) {
        return categories.stream().filter(predicate).toList();
    }
}
