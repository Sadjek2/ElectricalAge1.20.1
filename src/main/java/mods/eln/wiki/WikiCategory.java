package mods.eln.wiki;

/**
 * Categories for organizing pages in the ElectricalAge in-game Wiki book.
 */
public enum WikiCategory {
    BASICS("basics", "wiki.eln.category.basics", 0xFF2B6CB0),
    GENERATION("generation", "wiki.eln.category.generation", 0xFFD69E2E),
    STORAGE_AND_GRID("storage_grid", "wiki.eln.category.storage_grid", 0xFF3182CE),
    CONSUMERS("consumers", "wiki.eln.category.consumers", 0xFFDD6B20),
    LOGIC_AUTOMATION("logic", "wiki.eln.category.logic", 0xFF38A169),
    TOOLS("tools", "wiki.eln.category.tools", 0xFF805AD5);

    public final String id;
    public final String translationKey;
    public final int accentColor;

    WikiCategory(String id, String translationKey, int accentColor) {
        this.id = id;
        this.translationKey = translationKey;
        this.accentColor = accentColor;
    }
}
