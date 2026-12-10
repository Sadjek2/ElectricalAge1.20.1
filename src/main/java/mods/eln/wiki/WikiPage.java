package mods.eln.wiki;

import java.util.List;
import java.util.Objects;

/**
 * Immutable data model for a single ElectricalAge Wiki article.
 * Pure Java (no client-only Minecraft classes) so content integrity can be unit-tested.
 */
public record WikiPage(
        String id,
        WikiCategory category,
        String iconItemId,
        String fallbackItemId,
        String titleKey,
        String summaryKey,
        String specsKey,
        String portsKey,
        String guideKey,
        String warningKey,
        List<String> relatedPageIds
) {
    public WikiPage {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(category, "category must not be null");
        Objects.requireNonNull(iconItemId, "iconItemId must not be null");
        Objects.requireNonNull(fallbackItemId, "fallbackItemId must not be null");
        Objects.requireNonNull(titleKey, "titleKey must not be null");
        Objects.requireNonNull(summaryKey, "summaryKey must not be null");
        Objects.requireNonNull(specsKey, "specsKey must not be null");
        Objects.requireNonNull(portsKey, "portsKey must not be null");
        Objects.requireNonNull(guideKey, "guideKey must not be null");
        relatedPageIds = relatedPageIds == null ? List.of() : List.copyOf(relatedPageIds);
    }

    public static WikiPage create(
            String id,
            WikiCategory category,
            String iconItemId,
            String fallbackItemId,
            boolean hasWarning,
            String... relatedIds
    ) {
        String prefix = "wiki.eln.page." + id;
        return new WikiPage(
                id,
                category,
                iconItemId,
                fallbackItemId,
                prefix + ".title",
                prefix + ".summary",
                prefix + ".specs",
                prefix + ".ports",
                prefix + ".guide",
                hasWarning ? prefix + ".warning" : "",
                List.of(relatedIds)
        );
    }

    public boolean hasWarning() {
        return warningKey != null && !warningKey.isEmpty();
    }
}
