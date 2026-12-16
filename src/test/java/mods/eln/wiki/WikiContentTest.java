package mods.eln.wiki;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-Java unit tests verifying structural integrity of the ElectricalAge Wiki catalog.
 */
class WikiContentTest {

    @Test
    void allCategoriesHavePagesAndValidKeys() {
        for (WikiCategory category : WikiCategory.values()) {
            assertNotNull(category.id);
            assertFalse(category.id.isBlank(), "Category id must not be blank");
            assertNotNull(category.translationKey);
            assertTrue(category.translationKey.startsWith("wiki.eln.category."),
                    "Unexpected category translation key: " + category.translationKey);
            List<WikiPage> pages = WikiRegistry.getPagesByCategory(category);
            assertFalse(pages.isEmpty(), "Category must contain at least one page: " + category);
        }
    }

    @Test
    void allPagesHaveUniqueIdsAndRequiredTranslationKeys() {
        List<WikiPage> pages = WikiRegistry.getAllPages();
        assertFalse(pages.isEmpty(), "WikiRegistry must not be empty");

        Set<String> seenIds = new HashSet<>();
        for (WikiPage page : pages) {
            assertFalse(page.id().isBlank(), "Page id must not be blank");
            assertTrue(seenIds.add(page.id()), "Duplicate page id: " + page.id());

            assertTrue(page.iconItemId().contains(":"), "iconItemId must be namespaced: " + page.id());
            assertTrue(page.fallbackItemId().contains(":"), "fallbackItemId must be namespaced: " + page.id());

            String prefix = "wiki.eln.page." + page.id() + ".";
            assertTrue(page.titleKey().equals(prefix + "title"));
            assertTrue(page.summaryKey().equals(prefix + "summary"));
            assertTrue(page.specsKey().equals(prefix + "specs"));
            assertTrue(page.portsKey().equals(prefix + "ports"));
            assertTrue(page.guideKey().equals(prefix + "guide"));

            if (page.hasWarning()) {
                assertTrue(page.warningKey().equals(prefix + "warning"));
            }
        }
    }

    @Test
    void allRelatedPageReferencesResolveAndDoNotSelfReference() {
        for (WikiPage page : WikiRegistry.getAllPages()) {
            for (String relatedId : page.relatedPageIds()) {
                assertFalse(page.id().equals(relatedId), "Page must not self-reference: " + page.id());
                assertTrue(WikiRegistry.getPage(relatedId).isPresent(),
                        "Broken relatedPageId '" + relatedId + "' in page '" + page.id() + "'");
            }
        }
    }
}
