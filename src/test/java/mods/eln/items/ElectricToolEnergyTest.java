package mods.eln.items;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElectricToolEnergyTest {
    @Test
    void clampEnforcesBounds() {
        assertEquals(0, ElectricToolEnergy.clamp(-50, 1000));
        assertEquals(500, ElectricToolEnergy.clamp(500, 1000));
        assertEquals(1000, ElectricToolEnergy.clamp(2500, 1000));
        assertEquals(0, ElectricToolEnergy.clamp(100, 0));
    }

    @Test
    void consumeAndChargePreserveInvariants() {
        assertTrue(ElectricToolEnergy.canConsume(500, 50));
        assertFalse(ElectricToolEnergy.canConsume(49, 50));
        assertEquals(450, ElectricToolEnergy.consume(500, 1000, 50));
        assertEquals(40, ElectricToolEnergy.consume(40, 1000, 50));
        assertEquals(1000, ElectricToolEnergy.charge(950, 1000, 200));
        assertEquals(1000, ElectricToolEnergy.charge(1000, 1000, Integer.MAX_VALUE));
    }

    @Test
    void barWidthAndColorScaleWithCharge() {
        assertEquals(13, ElectricToolEnergy.getBarWidth(1000, 1000));
        assertEquals(0, ElectricToolEnergy.getBarWidth(0, 1000));
        assertEquals(7, ElectricToolEnergy.getBarWidth(500, 1000));
        assertEquals(0x33DD66, ElectricToolEnergy.getBarColor(800, 1000));
        assertEquals(0xFFAA22, ElectricToolEnergy.getBarColor(300, 1000));
        assertEquals(0xFF3333, ElectricToolEnergy.getBarColor(100, 1000));
        assertEquals(50, ElectricToolEnergy.getPercent(500, 1000));
    }
}
