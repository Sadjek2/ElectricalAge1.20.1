package mods.eln;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SmokeTest {
    @Test
    void modIdMatchesExpected() {
        assertEquals("eln", ElnMod.MOD_ID);
    }
}
