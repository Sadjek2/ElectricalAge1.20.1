package mods.eln.ore;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Independent unit tests verifying {@link ElnOreType} against 1.7.10 {@code ItemRegistration.kt}
 * (lines 1703-1726) and {@code OreBlock.kt}, adapted for 1.20.1 Y-levels and deepslate variants.
 */
class OreSpecTest {

    @Test
    void expectedOreTypesExistWithDistinctIds() {
        ElnOreType[] values = ElnOreType.values();
        assertEquals(3, values.length, "Expected exactly LEAD, TUNGSTEN, and CINNABAR");

        assertNotNull(ElnOreType.valueOf("LEAD"));
        assertNotNull(ElnOreType.valueOf("TUNGSTEN"));
        assertNotNull(ElnOreType.valueOf("CINNABAR"));

        assertEquals("lead_ore", ElnOreType.LEAD.getId());
        assertEquals("deepslate_lead_ore", ElnOreType.LEAD.getDeepslateId());
        assertEquals("tungsten_ore", ElnOreType.TUNGSTEN.getId());
        assertEquals("deepslate_tungsten_ore", ElnOreType.TUNGSTEN.getDeepslateId());
        assertEquals("cinnabar_ore", ElnOreType.CINNABAR.getId());
        assertEquals("deepslate_cinnabar_ore", ElnOreType.CINNABAR.getDeepslateId());

        Set<String> allIds = new HashSet<>();
        for (ElnOreType ore : values) {
            assertNotNull(ore.getId());
            assertFalse(ore.getId().isBlank());
            assertNotNull(ore.getDeepslateId());
            assertFalse(ore.getDeepslateId().isBlank());
            assertTrue(allIds.add(ore.getId()), "Duplicate id: " + ore.getId());
            assertTrue(allIds.add(ore.getDeepslateId()), "Duplicate deepslateId: " + ore.getDeepslateId());
        }
    }

    @Test
    void blockPropertiesMatch1710OreBlockAndDeepslateSpec() {
        for (ElnOreType ore : ElnOreType.values()) {
            assertEquals(3.0f, ore.getHardness(), 1e-6f, ore + " stone hardness");
            assertEquals(4.5f, ore.getDeepslateHardness(), 1e-6f, ore + " deepslate hardness");
            assertEquals(5.0f, ore.getResistance(), 1e-6f, ore + " resistance");
        }
    }

    @Test
    void leadWorldGenMatchesReference() {
        ElnOreType lead = ElnOreType.LEAD;
        assertEquals(8, lead.getVeinsPerChunk());
        assertEquals(3, lead.getMinVeinSize());
        assertEquals(9, lead.getMaxVeinSize());
        assertEquals(-64, lead.getMinY());
        assertEquals(24, lead.getMaxY());
    }

    @Test
    void tungstenWorldGenMatchesReference() {
        ElnOreType tungsten = ElnOreType.TUNGSTEN;
        assertEquals(6, tungsten.getVeinsPerChunk());
        assertEquals(3, tungsten.getMinVeinSize());
        assertEquals(9, tungsten.getMaxVeinSize());
        assertEquals(-64, tungsten.getMinY());
        assertEquals(32, tungsten.getMaxY());
    }

    @Test
    void cinnabarWorldGenMatchesReference() {
        ElnOreType cinnabar = ElnOreType.CINNABAR;
        assertEquals(3, cinnabar.getVeinsPerChunk());
        assertEquals(3, cinnabar.getMinVeinSize());
        assertEquals(9, cinnabar.getMaxVeinSize());
        assertEquals(-64, cinnabar.getMinY());
        assertEquals(32, cinnabar.getMaxY());
    }

    @Test
    void worldGenRangesAreValid() {
        for (ElnOreType ore : ElnOreType.values()) {
            assertTrue(ore.getVeinsPerChunk() > 0, ore + " veinsPerChunk");
            assertTrue(ore.getMinVeinSize() > 0, ore + " minVeinSize");
            assertTrue(ore.getMinVeinSize() <= ore.getMaxVeinSize(), ore + " vein size bounds");
            assertTrue(ore.getMinY() < ore.getMaxY(), ore + " Y range bounds");
        }
    }
}
