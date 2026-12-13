package mods.eln.sound;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link SoundAttenuation} and pure distance/gating helpers in {@link LoopedSoundManager}.
 */
class SoundAttenuationTest {

    private static final float EPS = 1e-6f;

    @Test
    void rangePresetsMatch1710SoundCommandValues() {
        assertEquals(2.0f, SoundAttenuation.RangePreset.VERY_SMALL.getRangeNominal(), EPS);
        assertEquals(4.0f, SoundAttenuation.RangePreset.VERY_SMALL.getRangeMax(), EPS);
        assertEquals(10.0f, SoundAttenuation.RangePreset.VERY_SMALL.getBlockFactor(), EPS);

        assertEquals(2.0f, SoundAttenuation.RangePreset.SMALL.getRangeNominal(), EPS);
        assertEquals(8.0f, SoundAttenuation.RangePreset.SMALL.getRangeMax(), EPS);
        assertEquals(3.0f, SoundAttenuation.RangePreset.SMALL.getBlockFactor(), EPS);

        assertEquals(4.0f, SoundAttenuation.RangePreset.MID.getRangeNominal(), EPS);
        assertEquals(16.0f, SoundAttenuation.RangePreset.MID.getRangeMax(), EPS);
        assertEquals(1.0f, SoundAttenuation.RangePreset.MID.getBlockFactor(), EPS);

        assertEquals(8.0f, SoundAttenuation.RangePreset.FAR.getRangeNominal(), EPS);
        assertEquals(48.0f, SoundAttenuation.RangePreset.FAR.getRangeMax(), EPS);
        assertEquals(0.3f, SoundAttenuation.RangePreset.FAR.getBlockFactor(), EPS);
    }

    @Test
    void distanceFactorIsFlatWithinNominalAndLinearlyDecaysToMax() {
        // MID preset: nominal = 4, max = 16
        assertEquals(1.0f, SoundAttenuation.computeDistanceFactor(0.0, 4.0f, 16.0f), EPS);
        assertEquals(1.0f, SoundAttenuation.computeDistanceFactor(2.5, 4.0f, 16.0f), EPS);
        assertEquals(1.0f, SoundAttenuation.computeDistanceFactor(4.0, 4.0f, 16.0f), EPS);

        // Linear decay from 4..16
        assertEquals(0.75f, SoundAttenuation.computeDistanceFactor(7.0, 4.0f, 16.0f), EPS);
        assertEquals(0.50f, SoundAttenuation.computeDistanceFactor(10.0, 4.0f, 16.0f), EPS);
        assertEquals(0.25f, SoundAttenuation.computeDistanceFactor(13.0, 4.0f, 16.0f), EPS);

        // At and beyond rangeMax -> 0
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(16.0, 4.0f, 16.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(25.0, 4.0f, 16.0f), EPS);
    }

    @Test
    void distanceFactorHandlesInvalidInputsGracefully() {
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(Double.NaN, 4.0f, 16.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(Double.POSITIVE_INFINITY, 4.0f, 16.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(Double.NEGATIVE_INFINITY, 4.0f, 16.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(-1.0, 4.0f, 16.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(2.0, -1.0f, 16.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(2.0, Float.NaN, 16.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(2.0, 4.0f, Float.NaN), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(5.0, 4.0f, 0.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(2.0, 4.0f, -5.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(5.0, 10.0f, 5.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(2.0, 10.0f, 5.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(2.0, 5.0f, 5.0f), EPS);
        assertEquals(1.0f, SoundAttenuation.computeDistanceFactor(0.0, 0.0f, 16.0f), EPS);
        assertEquals(0.5f, SoundAttenuation.computeDistanceFactor(8.0, 0.0f, 16.0f), EPS);

        assertFalse(SoundAttenuation.isWithinRange(-1.0, 16.0f));
        assertFalse(SoundAttenuation.isWithinRange(-0.0001, 16.0f));
        assertTrue(SoundAttenuation.isWithinRange(0.0, 16.0f));
        assertTrue(SoundAttenuation.isWithinRange(15.99, 16.0f));
        assertFalse(SoundAttenuation.isWithinRange(16.0, 16.0f));
        assertFalse(SoundAttenuation.isWithinRange(Double.NaN, 16.0f));
        assertFalse(SoundAttenuation.isWithinRange(Double.NEGATIVE_INFINITY, 16.0f));
        assertFalse(SoundAttenuation.isWithinRange(1.0, Float.NaN));
        assertFalse(SoundAttenuation.isWithinRange(0.0, 0.0f));
    }

    @Test
    void obstacleFactorFollowsInverseSquareLawFromSoundClient() {
        // Formula: (1 / (1 + obstacleWeight * blockFactor))^2
        assertEquals(1.0f, SoundAttenuation.computeObstacleFactor(0.0f, 1.0f), EPS);
        assertEquals(0.25f, SoundAttenuation.computeObstacleFactor(1.0f, 1.0f), EPS);
        assertEquals(1.0f / 9.0f, SoundAttenuation.computeObstacleFactor(2.0f, 1.0f), EPS);
        assertEquals(0.0625f, SoundAttenuation.computeObstacleFactor(1.0f, 3.0f), EPS);
        assertEquals(1.0f / (1.3f * 1.3f), SoundAttenuation.computeObstacleFactor(1.0f, 0.3f), EPS);
        assertEquals(1.0f, SoundAttenuation.computeObstacleFactor(-2.0f, 3.0f), EPS);
    }

    @Test
    void combinedAttenuatedVolumeIntegratesBaseDistanceAndObstacles() {
        // MID: nominal=4, max=16, blockFactor=1
        // At distance=10 -> distFactor=0.5; obstacleWeight=1 -> obsFactor=0.25; base=0.8 => 0.1
        float volume = SoundAttenuation.computeAttenuatedVolume(
                0.8f,
                10.0,
                1.0f,
                SoundAttenuation.RangePreset.MID
        );
        assertEquals(0.1f, volume, EPS);

        // 3D coordinates version (dx=6, dy=8, dz=0 => distance=10)
        float coordVolume = SoundAttenuation.computeAttenuatedVolume(
                0.8f,
                6.0, 8.0, 0.0,
                0.0, 0.0, 0.0,
                1.0f,
                SoundAttenuation.RangePreset.MID
        );
        assertEquals(0.1f, coordVolume, EPS);

        // Out of range or zero/negative base volume -> 0
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(0.0f, 2.0, 0.0f, SoundAttenuation.RangePreset.MID), EPS);
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(-1.0f, 2.0, 0.0f, SoundAttenuation.RangePreset.MID), EPS);
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(1.0f, 16.0, 0.0f, SoundAttenuation.RangePreset.MID), EPS);
    }

    @Test
    void loopedSoundManagerDistanceAndPlayStopPredicatesWork() {
        LoopedSoundManager manager = new LoopedSoundManager(0.5f, 16.0);
        double insideSq = LoopedSoundManager.sqDistDelta(10.0, 0.0, 0.0, 0.0, 0.0, 0.0);
        double boundarySq = LoopedSoundManager.sqDistDelta(16.0, 0.0, 0.0, 0.0, 0.0, 0.0);

        assertEquals(100.0, insideSq, 1e-9);
        assertEquals(256.0, boundarySq, 1e-9);

        assertTrue(manager.shouldPlay(insideSq, 1.0f, 1.0f, false, true));
        assertFalse(manager.shouldPlay(insideSq, 1.0f, 1.0f, true, true));
        assertFalse(manager.shouldPlay(insideSq, 0.0f, 1.0f, false, true));
        assertFalse(manager.shouldPlay(insideSq, 1.0f, 0.0f, false, true));
        assertFalse(manager.shouldPlay(boundarySq, 1.0f, 1.0f, false, true));

        assertFalse(manager.shouldStop(insideSq, 1.0f, 1.0f, true));
        assertTrue(manager.shouldStop(boundarySq, 1.0f, 1.0f, true));
        assertTrue(manager.shouldStop(insideSq, 0.0f, 1.0f, true));
        assertTrue(manager.shouldStop(insideSq, 1.0f, 0.0f, true));
        assertTrue(manager.shouldStop(insideSq, 1.0f, 1.0f, false));
    }

    @Test
    void loopedSoundManagerRejectsAndStopsOnNonFiniteOrNegativeInputs() {
        LoopedSoundManager manager = new LoopedSoundManager(0.5f, 16.0);
        double validDistSq = 100.0;

        // Non-finite or negative distance squared
        assertFalse(manager.shouldPlay(Double.NaN, 1.0f, 1.0f, false, true));
        assertTrue(manager.shouldStop(Double.NaN, 1.0f, 1.0f, true));
        assertFalse(manager.shouldPlay(Double.POSITIVE_INFINITY, 1.0f, 1.0f, false, true));
        assertTrue(manager.shouldStop(Double.POSITIVE_INFINITY, 1.0f, 1.0f, true));
        assertFalse(manager.shouldPlay(Double.NEGATIVE_INFINITY, 1.0f, 1.0f, false, true));
        assertTrue(manager.shouldStop(Double.NEGATIVE_INFINITY, 1.0f, 1.0f, true));
        assertFalse(manager.shouldPlay(-1.0, 1.0f, 1.0f, false, true));
        assertTrue(manager.shouldStop(-1.0, 1.0f, 1.0f, true));

        // Non-finite or negative volume
        assertFalse(manager.shouldPlay(validDistSq, Float.NaN, 1.0f, false, true));
        assertTrue(manager.shouldStop(validDistSq, Float.NaN, 1.0f, true));
        assertFalse(manager.shouldPlay(validDistSq, Float.POSITIVE_INFINITY, 1.0f, false, true));
        assertTrue(manager.shouldStop(validDistSq, Float.POSITIVE_INFINITY, 1.0f, true));
        assertFalse(manager.shouldPlay(validDistSq, Float.NEGATIVE_INFINITY, 1.0f, false, true));
        assertTrue(manager.shouldStop(validDistSq, Float.NEGATIVE_INFINITY, 1.0f, true));
        assertFalse(manager.shouldPlay(validDistSq, -0.5f, 1.0f, false, true));
        assertTrue(manager.shouldStop(validDistSq, -0.5f, 1.0f, true));

        // Non-finite or negative pitch
        assertFalse(manager.shouldPlay(validDistSq, 1.0f, Float.NaN, false, true));
        assertTrue(manager.shouldStop(validDistSq, 1.0f, Float.NaN, true));
        assertFalse(manager.shouldPlay(validDistSq, 1.0f, Float.POSITIVE_INFINITY, false, true));
        assertTrue(manager.shouldStop(validDistSq, 1.0f, Float.POSITIVE_INFINITY, true));
        assertFalse(manager.shouldPlay(validDistSq, 1.0f, Float.NEGATIVE_INFINITY, false, true));
        assertTrue(manager.shouldStop(validDistSq, 1.0f, Float.NEGATIVE_INFINITY, true));
        assertFalse(manager.shouldPlay(validDistSq, 1.0f, -0.5f, false, true));
        assertTrue(manager.shouldStop(validDistSq, 1.0f, -0.5f, true));
    }

    @Test
    void attenuatedVolumeRejectsNegativeAndNonFiniteDistances() {
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(1.0f, -5.0, 0.0f, SoundAttenuation.RangePreset.MID), EPS);
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(1.0f, Double.NEGATIVE_INFINITY, 0.0f, SoundAttenuation.RangePreset.MID), EPS);
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(1.0f, Double.POSITIVE_INFINITY, 0.0f, SoundAttenuation.RangePreset.MID), EPS);
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(1.0f, Double.NaN, 0.0f, SoundAttenuation.RangePreset.MID), EPS);
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(1.0f, -0.0001, 0.0f, 4.0f, 16.0f, 1.0f), EPS);
    }

    @Test
    void loopedSoundGetVolumeAndPitchDoNotThrowBeforeResolve() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ElnLoopedSound sound = new ElnLoopedSound(SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, BlockPos.ZERO);

        assertEquals(1.0f, assertDoesNotThrow(sound::getVolume), EPS);
        assertEquals(1.0f, assertDoesNotThrow(sound::getPitch), EPS);

        sound.setVolume(0.45f);
        sound.setPitch(1.25f);
        assertEquals(0.45f, sound.getVolume(), EPS);
        assertEquals(1.25f, sound.getPitch(), EPS);

        sound.setVolume(0.0f);
        sound.setPitch(0.0f);
        assertEquals(0.0f, sound.getVolume(), EPS);
        assertEquals(0.0f, sound.getPitch(), EPS);

        sound.setVolume(Float.NaN);
        sound.setPitch(-1.0f);
        assertEquals(0.0f, sound.getVolume(), EPS);
        assertEquals(0.0f, sound.getPitch(), EPS);
    }
}
