package mods.eln.machines;

import mods.eln.sound.ElnSoundKey;
import org.jetbrains.annotations.Nullable;

/**
 * All 8 standard processing machine block variants (4 machine types × 2 voltage tiers).
 */
public enum MachineVariant {
    MACERATOR_50V(ElectricalMachineType.MACERATOR, ElectricalMachineTier.LV_50V,
            ElnSoundKey.MACERATOR, null),
    MACERATOR_200V(ElectricalMachineType.MACERATOR, ElectricalMachineTier.MV_200V,
            ElnSoundKey.MACERATOR, null),
    COMPRESSOR_50V(ElectricalMachineType.COMPRESSOR, ElectricalMachineTier.LV_50V,
            ElnSoundKey.COMPRESSOR_RUN, ElnSoundKey.COMPRESSOR_END),
    COMPRESSOR_200V(ElectricalMachineType.COMPRESSOR, ElectricalMachineTier.MV_200V,
            ElnSoundKey.COMPRESSOR_RUN, ElnSoundKey.COMPRESSOR_END),
    PLATE_MACHINE_50V(ElectricalMachineType.PLATE_MACHINE, ElectricalMachineTier.LV_50V,
            ElnSoundKey.PLATE_MACHINE, null),
    PLATE_MACHINE_200V(ElectricalMachineType.PLATE_MACHINE, ElectricalMachineTier.MV_200V,
            ElnSoundKey.PLATE_MACHINE, null),
    MAGNETIZER_50V(ElectricalMachineType.MAGNETIZER, ElectricalMachineTier.LV_50V,
            ElnSoundKey.MOTOR, null),
    MAGNETIZER_200V(ElectricalMachineType.MAGNETIZER, ElectricalMachineTier.MV_200V,
            ElnSoundKey.MOTOR, null);

    private final ElectricalMachineType type;
    private final ElectricalMachineTier tier;
    private final String registryName;
    private final ElnSoundKey runningSound;
    @Nullable
    private final ElnSoundKey endSound;

    MachineVariant(
            ElectricalMachineType type,
            ElectricalMachineTier tier,
            ElnSoundKey runningSound,
            @Nullable ElnSoundKey endSound
    ) {
        this.type = type;
        this.tier = tier;
        this.registryName = type.id() + "_" + tier.suffix();
        this.runningSound = runningSound;
        this.endSound = endSound;
    }

    public ElectricalMachineType type() {
        return type;
    }

    public ElectricalMachineTier tier() {
        return tier;
    }

    public String registryName() {
        return registryName;
    }

    public ElnSoundKey runningSound() {
        return runningSound;
    }

    @Nullable
    public ElnSoundKey endSound() {
        return endSound;
    }
}
