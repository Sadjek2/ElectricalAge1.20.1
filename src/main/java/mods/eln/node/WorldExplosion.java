package mods.eln.node;

import mods.eln.sim.destruct.IDestructible;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Port of {@code mods.eln.sim.process.destruct.WorldExplosion} from ElectricalAge 1.7.10.
 * <p>
 * Triggered by {@link mods.eln.sim.destruct.ThermalWatchdog} or {@link mods.eln.sim.destruct.VoltageWatchdog}
 * when an electrical component exceeds its thermal or dielectric voltage limits.
 */
public final class WorldExplosion implements IDestructible {
    public static final float CABLE_EXPLOSION_STRENGTH = 1.5f;
    public static final float MACHINE_EXPLOSION_STRENGTH = 3.0f;

    /** Global toggle mirroring 1.7.10 {@code Eln.explosionEnable}. */
    private static volatile boolean explosionsEnabled = true;

    private final Level level;
    private final BlockPos pos;
    private final String description;
    private float strength = CABLE_EXPLOSION_STRENGTH;
    private boolean triggered = false;

    public WorldExplosion(Level level, BlockPos pos, String description) {
        this.level = level;
        this.pos = pos.immutable();
        this.description = description;
    }

    public static boolean isExplosionsEnabled() {
        return explosionsEnabled;
    }

    public static void setExplosionsEnabled(boolean enabled) {
        explosionsEnabled = enabled;
    }

    public WorldExplosion cableExplosion() {
        this.strength = CABLE_EXPLOSION_STRENGTH;
        return this;
    }

    public WorldExplosion machineExplosion() {
        this.strength = MACHINE_EXPLOSION_STRENGTH;
        return this;
    }

    @Override
    public void destruct() {
        if (triggered || level == null || level.isClientSide()) {
            return;
        }
        triggered = true;
        if (explosionsEnabled) {
            level.explode(
                    null,
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5,
                    strength,
                    Level.ExplosionInteraction.BLOCK
            );
        } else {
            level.removeBlock(pos, false);
        }
    }

    @Override
    public String describe() {
        return description + " (" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")";
    }
}
