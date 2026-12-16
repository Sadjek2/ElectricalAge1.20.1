package mods.eln.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReplicatorCoreTest {

    @Test
    void hungerStarvationCannibalismAndDuplicationThresholds() {
        ReplicatorCore rep = new ReplicatorCore(0.0);
        assertTrue(rep.canHeal());
        assertFalse(rep.isStarving());
        assertFalse(rep.shouldDuplicate());

        rep.tickHunger(ReplicatorCore.HUNGER_TIME_S * 1.1);
        assertTrue(rep.isStarving());
        assertTrue(rep.canCannibalize());

        ReplicatorCore victim = new ReplicatorCore(0.1);
        rep.onCannibalAttack(victim);
        assertEquals(0.5, victim.getHunger(), 1e-9);

        rep.setHunger(0.0);
        rep.consumeEnergy(ReplicatorCore.ENERGY_TO_DUPLICATE + 1000.0);
        assertTrue(rep.shouldDuplicate());
        rep.onDuplicateReset();
        assertFalse(rep.shouldDuplicate());
    }
}
