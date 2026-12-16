package mods.eln.sound;

import mods.eln.ElnMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.sounds.SoundManager;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Manages active {@link ElnLoopedSound} instances on the client, periodically
 * starting sounds within {@code maxSoundDistance} and stopping sounds when out
 * of range or muted (Minecraft 1.20.1 port of 1.7.10 {@code LoopedSoundManager}).
 */
public final class LoopedSoundManager {

    /**
     * Default interval between distance/playback checks in seconds (10 client ticks).
     */
    public static final float DEFAULT_UPDATE_INTERVAL_SECONDS = 0.5f;

    /**
     * Default maximum playback radius in blocks, matching {@code Eln.maxSoundDistance} in 1.7.10.
     */
    public static final double DEFAULT_MAX_SOUND_DISTANCE = 16.0;

    private static final LoopedSoundManager INSTANCE = new LoopedSoundManager();

    private final float updateIntervalSeconds;
    private double maxSoundDistance;
    private float remaining = 0.0f;
    private final Set<ElnLoopedSound> loops = new LinkedHashSet<>();

    /**
     * Creates a manager with default update interval ({@code 0.5 s}) and distance ({@code 16.0} blocks).
     */
    public LoopedSoundManager() {
        this(DEFAULT_UPDATE_INTERVAL_SECONDS, DEFAULT_MAX_SOUND_DISTANCE);
    }

    /**
     * Creates a manager with explicit update interval and maximum sound distance.
     */
    public LoopedSoundManager(float updateIntervalSeconds, double maxSoundDistance) {
        if (!Float.isFinite(updateIntervalSeconds) || updateIntervalSeconds <= 0.0f) {
            throw new IllegalArgumentException("updateIntervalSeconds must be positive");
        }
        if (!Double.isFinite(maxSoundDistance) || maxSoundDistance < 0.0) {
            throw new IllegalArgumentException("maxSoundDistance must be non-negative");
        }
        this.updateIntervalSeconds = updateIntervalSeconds;
        this.maxSoundDistance = maxSoundDistance;
    }

    /**
     * Returns the shared client-side {@link LoopedSoundManager} singleton.
     */
    public static LoopedSoundManager getInstance() {
        return INSTANCE;
    }

    public double getMaxSoundDistance() {
        return maxSoundDistance;
    }

    public void setMaxSoundDistance(double maxSoundDistance) {
        if (!Double.isFinite(maxSoundDistance) || maxSoundDistance < 0.0) {
            throw new IllegalArgumentException("maxSoundDistance must be non-negative");
        }
        this.maxSoundDistance = maxSoundDistance;
    }

    public float getUpdateIntervalSeconds() {
        return updateIntervalSeconds;
    }

    /**
     * Registers a looped sound for periodic distance and lifecycle management.
     */
    public void add(ElnLoopedSound loop) {
        if (loop != null && loop.isActive()) {
            loops.add(loop);
        }
    }

    /**
     * Deactivates and removes a single looped sound from management.
     */
    public void remove(ElnLoopedSound loop) {
        if (loop == null) {
            return;
        }
        loops.remove(loop);
        loop.deactivate();
        stopOnSoundManager(loop);
    }

    /**
     * Permanently deactivates and clears all tracked looped sounds (e.g. on world unload).
     */
    public void disposeAll() {
        if (loops.isEmpty()) {
            remaining = 0.0f;
            return;
        }
        for (ElnLoopedSound loop : loops) {
            loop.deactivate();
            stopOnSoundManager(loop);
        }
        loops.clear();
        remaining = 0.0f;
    }

    /**
     * Alias for {@link #disposeAll()} matching 1.7.10 {@code LoopedSoundManager.dispose()}.
     */
    public void dispose() {
        disposeAll();
    }

    /**
     * Returns the number of currently tracked looped sounds.
     */
    public int getTrackedCount() {
        return loops.size();
    }

    /**
     * Computes squared Euclidean distance between a sound source and listener.
     */
    public static double sqDistDelta(
            double cx, double cy, double cz,
            double px, double py, double pz) {
        return SoundAttenuation.computeSquaredDistance(cx, cy, cz, px, py, pz);
    }

    private boolean isPlayableState(
            double distDeltaSquared,
            float volume,
            float pitch,
            boolean active) {
        if (!active
                || !Double.isFinite(distDeltaSquared)
                || distDeltaSquared < 0.0
                || !Float.isFinite(volume)
                || !Float.isFinite(pitch)) {
            return false;
        }
        double maxDistSq = maxSoundDistance * maxSoundDistance;
        return volume > 0.0f
                && pitch > 0.0f
                && distDeltaSquared < maxDistSq;
    }

    /**
     * Returns {@code true} if an inactive sound instance should start playing.
     */
    public boolean shouldPlay(
            double distDeltaSquared,
            float volume,
            float pitch,
            boolean currentlyPlaying,
            boolean active) {
        return !currentlyPlaying && isPlayableState(distDeltaSquared, volume, pitch, active);
    }

    /**
     * Returns {@code true} if a looped sound should be stopped (out of range, muted, deactivated, or non-finite/invalid).
     */
    public boolean shouldStop(
            double distDeltaSquared,
            float volume,
            float pitch,
            boolean active) {
        return !isPlayableState(distDeltaSquared, volume, pitch, active);
    }

    /**
     * Advances the manager timer and synchronizes tracked loops with Minecraft's {@link SoundManager}.
     */
    public void process(float deltaSeconds) {
        if (!Float.isFinite(deltaSeconds) || deltaSeconds < 0.0f) {
            return;
        }
        remaining -= deltaSeconds;
        if (remaining > 0.0f) {
            return;
        }
        remaining = updateIntervalSeconds;

        if (loops.isEmpty()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.level == null || player == null) {
            disposeAll();
            return;
        }

        SoundManager soundManager = mc.getSoundManager();
        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();

        Iterator<ElnLoopedSound> iterator = loops.iterator();
        while (iterator.hasNext()) {
            ElnLoopedSound loop = iterator.next();
            boolean active = loop.isActive();
            if (!active) {
                safeStop(soundManager, loop);
                iterator.remove();
                continue;
            }

            double distSq = sqDistDelta(loop.getX(), loop.getY(), loop.getZ(), px, py, pz);
            float volume = loop.getVolume();
            float pitch = loop.getPitch();
            boolean playing = soundManager.isActive(loop);

            if (shouldStop(distSq, volume, pitch, true)) {
                if (playing) {
                    safeStop(soundManager, loop);
                }
            } else if (shouldPlay(distSq, volume, pitch, playing, true)) {
                safePlay(soundManager, loop);
            }
        }
    }

    private static void stopOnSoundManager(ElnLoopedSound loop) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.getSoundManager() != null) {
                safeStop(mc.getSoundManager(), loop);
            }
        } catch (RuntimeException ignored) {
            // Client SoundManager may not be initialized in headless unit tests.
        }
    }

    private static void safePlay(SoundManager soundManager, ElnLoopedSound loop) {
        try {
            soundManager.play(loop);
        } catch (RuntimeException e) {
            ElnMod.LOGGER.debug("Failed to start looped sound {}: {}", loop.getLocation(), e.getMessage());
        }
    }

    private static void safeStop(SoundManager soundManager, ElnLoopedSound loop) {
        try {
            if (soundManager.isActive(loop)) {
                soundManager.stop(loop);
            }
        } catch (RuntimeException e) {
            ElnMod.LOGGER.debug("Failed to stop looped sound {}: {}", loop.getLocation(), e.getMessage());
        }
    }
}
