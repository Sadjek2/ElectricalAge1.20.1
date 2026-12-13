package mods.eln.sound;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Pure Java 17 catalog of all ElectricalAge sound event keys matching {@code assets/eln/sounds.json}.
 *
 * <p>Kept independent of Minecraft/Forge registry classes so unit tests can verify asset
 * and registration integrity without bootstrapping Minecraft registries.
 */
public enum ElnSoundKey {
    FUEL_GENERATOR("fuel_generator", true),
    ALARMA("alarma"),
    ARC("arc"),
    ARC_FURNACE("arc_furnace"),
    ARC_OLD("arc_old"),
    ARCFURNACE_END("arcfurnace_end"),
    ARCFURNACE_LOOP("arcfurnace_loop"),
    ARCFURNACE_START("arcfurnace_start"),
    AUTOMINER("autominer"),
    BEEP_ACCEPT("beep_accept"),
    BEEP_ACCEPT_2("beep_accept_2"),
    BEEP_ERROR("beep_error"),
    CLICK("click"),
    CLUTCH("clutch"),
    COMPRESSOR_END("compressor_end"),
    COMPRESSOR_RUN("compressor_run"),
    FIRE_ALARM("fire_alarm"),
    FUELHEATFURNACE("fuelheatfurnace"),
    GAS_TURBINE("gas_turbine"),
    GENERATOR("generator"),
    HEAT_TURBINE_200V("heat_turbine_200v"),
    HEAT_TURBINE_50V("heat_turbine_50v"),
    LASER_GUN("laser_gun"),
    MACERATOR("macerator"),
    MOTOR("motor"),
    NEON_LAMP("neon_lamp"),
    NEON_LFNOISE("neon_lfnoise"),
    PLATE_MACHINE("plate_machine"),
    RADIAL_ENGINE("radial_engine"),
    SHAFT_MOTOR("shaft_motor"),
    SMALLALARM_CRITICAL("smallalarm_critical"),
    STEAM_TURBINE("steam_turbine"),
    TIMER("timer"),
    TRANSFORMER("transformer"),
    TRANSPORTER("transporter"),
    TURRET_ACTIVATED("turret_activated"),
    TURRET_DEACTIVATED("turret_deactivated"),
    TURRET_FIRE("turret_fire"),
    TURRET_KILL("turret_kill"),
    WATER_TURBINE("water_turbine"),
    WIND_TURBINE("wind_turbine"),
    WINDTURBINE_BIG_FF("windturbine_big_ff"),
    WINDTURBINE_BIG_SF("windturbine_big_sf");

    private final String key;
    private final boolean registeredInModRegistries;

    ElnSoundKey(String key) {
        this(key, false);
    }

    ElnSoundKey(String key, boolean registeredInModRegistries) {
        this.key = key;
        this.registeredInModRegistries = registeredInModRegistries;
    }

    /**
     * Returns the {@code sounds.json} event key (and {@code eln:<key>} ResourceLocation path).
     */
    public String getKey() {
        return key;
    }

    /**
     * Returns {@code true} if this sound event is already registered in {@code ModRegistries}.
     */
    public boolean isRegisteredInModRegistries() {
        return registeredInModRegistries;
    }

    /**
     * Returns an unmodifiable set of all sound event keys defined by the mod.
     */
    public static Set<String> allKeys() {
        Set<String> keys = new LinkedHashSet<>();
        for (ElnSoundKey entry : values()) {
            keys.add(entry.key);
        }
        return Collections.unmodifiableSet(keys);
    }
}
