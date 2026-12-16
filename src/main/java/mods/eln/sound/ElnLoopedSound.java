package mods.eln.sound;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.Objects;

/**
 * Looping, tickable client-side sound instance for ElectricalAge machines and blocks
 * (Minecraft 1.20.1 port of 1.7.10 {@code LoopedSound}).
 */
public class ElnLoopedSound extends AbstractTickableSoundInstance {

    private volatile boolean active = true;

    /**
     * Creates a looped sound centered at the given block position with linear attenuation.
     */
    public ElnLoopedSound(SoundEvent soundEvent, SoundSource source, BlockPos pos) {
        this(soundEvent, source, pos, Attenuation.LINEAR);
    }

    /**
     * Creates a looped sound centered at the given block position with the specified attenuation mode.
     */
    public ElnLoopedSound(SoundEvent soundEvent, SoundSource source, BlockPos pos, Attenuation attenuation) {
        this(
                soundEvent,
                source,
                Objects.requireNonNull(pos, "pos").getX() + 0.5,
                pos.getY() + 0.5,
                pos.getZ() + 0.5,
                attenuation
        );
    }

    /**
     * Creates a looped sound at explicit world coordinates.
     */
    public ElnLoopedSound(
            SoundEvent soundEvent,
            SoundSource source,
            double x,
            double y,
            double z,
            Attenuation attenuation) {
        super(
                Objects.requireNonNull(soundEvent, "soundEvent"),
                Objects.requireNonNull(source, "source"),
                SoundInstance.createUnseededRandom()
        );
        this.x = x;
        this.y = y;
        this.z = z;
        this.looping = true;
        this.delay = 0;
        this.attenuation = Objects.requireNonNull(attenuation, "attenuation");
        this.volume = 1.0f;
        this.pitch = 1.0f;
    }

    /**
     * Returns {@code true} while this looped sound has not been permanently deactivated.
     */
    public boolean isActive() {
        return active && !isStopped();
    }

    /**
     * Permanently deactivates this looped sound and stops playback on the next tick.
     */
    public void deactivate() {
        this.active = false;
        stop();
    }

    /**
     * Updates playback volume (clamped to non-negative finite values).
     */
    public void setVolume(float volume) {
        this.volume = Float.isFinite(volume) && volume > 0.0f ? volume : 0.0f;
    }

    /**
     * Updates playback pitch (clamped to non-negative finite values).
     */
    public void setPitch(float pitch) {
        this.pitch = Float.isFinite(pitch) && pitch > 0.0f ? pitch : 0.0f;
    }

    @Override
    public float getVolume() {
        if (this.sound == null || this.volume <= 0.0f) {
            return this.volume;
        }
        return super.getVolume();
    }

    @Override
    public float getPitch() {
        if (this.sound == null || this.pitch <= 0.0f) {
            return this.pitch;
        }
        return super.getPitch();
    }

    /**
     * Updates world coordinates of the sound emitter.
     */
    public void setPosition(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public boolean canStartSilent() {
        return false;
    }

    @Override
    public void tick() {
        if (!active) {
            stop();
            return;
        }
        onTick();
    }

    /**
     * Subclass hook invoked each client tick while the sound is active.
     */
    protected void onTick() {
    }
}
