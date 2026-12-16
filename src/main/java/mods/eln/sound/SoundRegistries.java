package mods.eln.sound;

import mods.eln.ElnMod;
import mods.eln.core.ModRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Isolated Forge {@link DeferredRegister} declarations for ElectricalAge sound events.
 *
 * <p>{@code fuel_generator} remains registered in {@link ModRegistries#FUEL_GENERATOR_SOUND}
 * to preserve compatibility without creating duplicate {@code eln:fuel_generator} entries.
 */
public final class SoundRegistries {

    /**
     * Sound key already registered in {@link ModRegistries#FUEL_GENERATOR_SOUND}.
     */
    public static final String FUEL_GENERATOR_KEY = ElnSoundKey.FUEL_GENERATOR.getKey();

    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ElnMod.MOD_ID);

    private static final Map<String, RegistryObject<SoundEvent>> BY_KEY = new LinkedHashMap<>();

    public static final RegistryObject<SoundEvent> ALARMA = registerSound(ElnSoundKey.ALARMA);
    public static final RegistryObject<SoundEvent> ARC = registerSound(ElnSoundKey.ARC);
    public static final RegistryObject<SoundEvent> ARC_FURNACE = registerSound(ElnSoundKey.ARC_FURNACE);
    public static final RegistryObject<SoundEvent> ARC_OLD = registerSound(ElnSoundKey.ARC_OLD);
    public static final RegistryObject<SoundEvent> ARCFURNACE_END = registerSound(ElnSoundKey.ARCFURNACE_END);
    public static final RegistryObject<SoundEvent> ARCFURNACE_LOOP = registerSound(ElnSoundKey.ARCFURNACE_LOOP);
    public static final RegistryObject<SoundEvent> ARCFURNACE_START = registerSound(ElnSoundKey.ARCFURNACE_START);
    public static final RegistryObject<SoundEvent> AUTOMINER = registerSound(ElnSoundKey.AUTOMINER);
    public static final RegistryObject<SoundEvent> BEEP_ACCEPT = registerSound(ElnSoundKey.BEEP_ACCEPT);
    public static final RegistryObject<SoundEvent> BEEP_ACCEPT_2 = registerSound(ElnSoundKey.BEEP_ACCEPT_2);
    public static final RegistryObject<SoundEvent> BEEP_ERROR = registerSound(ElnSoundKey.BEEP_ERROR);
    public static final RegistryObject<SoundEvent> CLICK = registerSound(ElnSoundKey.CLICK);
    public static final RegistryObject<SoundEvent> CLUTCH = registerSound(ElnSoundKey.CLUTCH);
    public static final RegistryObject<SoundEvent> COMPRESSOR_END = registerSound(ElnSoundKey.COMPRESSOR_END);
    public static final RegistryObject<SoundEvent> COMPRESSOR_RUN = registerSound(ElnSoundKey.COMPRESSOR_RUN);
    public static final RegistryObject<SoundEvent> FIRE_ALARM = registerSound(ElnSoundKey.FIRE_ALARM);
    public static final RegistryObject<SoundEvent> FUELHEATFURNACE = registerSound(ElnSoundKey.FUELHEATFURNACE);
    public static final RegistryObject<SoundEvent> GAS_TURBINE = registerSound(ElnSoundKey.GAS_TURBINE);
    public static final RegistryObject<SoundEvent> GENERATOR = registerSound(ElnSoundKey.GENERATOR);
    public static final RegistryObject<SoundEvent> HEAT_TURBINE_200V = registerSound(ElnSoundKey.HEAT_TURBINE_200V);
    public static final RegistryObject<SoundEvent> HEAT_TURBINE_50V = registerSound(ElnSoundKey.HEAT_TURBINE_50V);
    public static final RegistryObject<SoundEvent> LASER_GUN = registerSound(ElnSoundKey.LASER_GUN);
    public static final RegistryObject<SoundEvent> MACERATOR = registerSound(ElnSoundKey.MACERATOR);
    public static final RegistryObject<SoundEvent> MOTOR = registerSound(ElnSoundKey.MOTOR);
    public static final RegistryObject<SoundEvent> NEON_LAMP = registerSound(ElnSoundKey.NEON_LAMP);
    public static final RegistryObject<SoundEvent> NEON_LFNOISE = registerSound(ElnSoundKey.NEON_LFNOISE);
    public static final RegistryObject<SoundEvent> PLATE_MACHINE = registerSound(ElnSoundKey.PLATE_MACHINE);
    public static final RegistryObject<SoundEvent> RADIAL_ENGINE = registerSound(ElnSoundKey.RADIAL_ENGINE);
    public static final RegistryObject<SoundEvent> SHAFT_MOTOR = registerSound(ElnSoundKey.SHAFT_MOTOR);
    public static final RegistryObject<SoundEvent> SMALLALARM_CRITICAL = registerSound(ElnSoundKey.SMALLALARM_CRITICAL);
    public static final RegistryObject<SoundEvent> STEAM_TURBINE = registerSound(ElnSoundKey.STEAM_TURBINE);
    public static final RegistryObject<SoundEvent> TIMER = registerSound(ElnSoundKey.TIMER);
    public static final RegistryObject<SoundEvent> TRANSFORMER = registerSound(ElnSoundKey.TRANSFORMER);
    public static final RegistryObject<SoundEvent> TRANSPORTER = registerSound(ElnSoundKey.TRANSPORTER);
    public static final RegistryObject<SoundEvent> TURRET_ACTIVATED = registerSound(ElnSoundKey.TURRET_ACTIVATED);
    public static final RegistryObject<SoundEvent> TURRET_DEACTIVATED = registerSound(ElnSoundKey.TURRET_DEACTIVATED);
    public static final RegistryObject<SoundEvent> TURRET_FIRE = registerSound(ElnSoundKey.TURRET_FIRE);
    public static final RegistryObject<SoundEvent> TURRET_KILL = registerSound(ElnSoundKey.TURRET_KILL);
    public static final RegistryObject<SoundEvent> WATER_TURBINE = registerSound(ElnSoundKey.WATER_TURBINE);
    public static final RegistryObject<SoundEvent> WIND_TURBINE = registerSound(ElnSoundKey.WIND_TURBINE);
    public static final RegistryObject<SoundEvent> WINDTURBINE_BIG_FF = registerSound(ElnSoundKey.WINDTURBINE_BIG_FF);
    public static final RegistryObject<SoundEvent> WINDTURBINE_BIG_SF = registerSound(ElnSoundKey.WINDTURBINE_BIG_SF);

    private SoundRegistries() {
    }

    private static RegistryObject<SoundEvent> registerSound(ElnSoundKey soundKey) {
        if (soundKey.isRegisteredInModRegistries()) {
            throw new IllegalArgumentException(
                    "Sound key already registered in ModRegistries: " + soundKey.getKey());
        }
        String key = soundKey.getKey();
        RegistryObject<SoundEvent> ro = SOUND_EVENTS.register(
                key,
                () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ElnMod.MOD_ID, key))
        );
        BY_KEY.put(key, ro);
        return ro;
    }

    /**
     * Registers all sound events in this class onto the mod event bus.
     */
    public static void register(IEventBus modEventBus) {
        SOUND_EVENTS.register(modEventBus);
    }

    /**
     * Returns the {@code eln:fuel_generator} sound event registered in {@link ModRegistries}.
     */
    public static RegistryObject<SoundEvent> getFuelGeneratorSound() {
        return ModRegistries.FUEL_GENERATOR_SOUND;
    }

    /**
     * Returns an unmodifiable view of all sound keys registered directly by {@link SoundRegistries}.
     */
    public static Set<String> getRegisteredKeys() {
        return Collections.unmodifiableSet(BY_KEY.keySet());
    }

    /**
     * Looks up a sound event by its {@code sounds.json} key, including {@code fuel_generator}.
     */
    public static Optional<RegistryObject<SoundEvent>> findByKey(String key) {
        if (FUEL_GENERATOR_KEY.equals(key)) {
            return Optional.of(ModRegistries.FUEL_GENERATOR_SOUND);
        }
        return Optional.ofNullable(BY_KEY.get(key));
    }
}
