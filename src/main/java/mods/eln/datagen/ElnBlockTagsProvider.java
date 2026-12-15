package mods.eln.datagen;

import mods.eln.ElnMod;
import mods.eln.core.ModRegistries;
import mods.eln.fluid.FluidRegistries;
import mods.eln.integration.IntegrationRegistries;
import mods.eln.logic.LogicGateType;
import mods.eln.logic.LogicRegistries;
import mods.eln.mechanical.MechanicalRegistries;
import mods.eln.mqtt.MqttRegistries;
import mods.eln.ore.OreRegistries;
import mods.eln.railroad.RailroadRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.data.BlockTagsProvider;
import net.minecraftforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

/**
 * Generates ElectricalAge block tags under {@code data/eln/tags/blocks/}
 * (avoiding collision with hand-maintained {@code minecraft:mineable/pickaxe} ore tags).
 */
public class ElnBlockTagsProvider extends BlockTagsProvider {
    public static final TagKey<Block> ELN_ORES = BlockTags.create(new ResourceLocation(ElnMod.MOD_ID, "ores"));
    public static final TagKey<Block> ELN_MACHINES = BlockTags.create(new ResourceLocation(ElnMod.MOD_ID, "machines"));

    public ElnBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider,
                                @Nullable ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, ElnMod.MOD_ID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(ELN_ORES).add(
                OreRegistries.LEAD_ORE.get(),
                OreRegistries.DEEPSLATE_LEAD_ORE.get(),
                OreRegistries.TUNGSTEN_ORE.get(),
                OreRegistries.DEEPSLATE_TUNGSTEN_ORE.get(),
                OreRegistries.CINNABAR_ORE.get(),
                OreRegistries.DEEPSLATE_CINNABAR_ORE.get()
        );

        tag(ELN_MACHINES).add(
                ModRegistries.COPPER_CABLE_BLOCK.get(),
                ModRegistries.DC_GENERATOR_BLOCK.get(),
                ModRegistries.FUEL_GENERATOR_50V_BLOCK.get(),
                ModRegistries.FUEL_GENERATOR_200V_BLOCK.get(),
                ModRegistries.LAMP_BLOCK.get(),
                ModRegistries.SWITCH_BLOCK.get(),
                FluidRegistries.FLUID_TANK_BLOCK.get(),
                FluidRegistries.FLUID_PIPE_BLOCK.get(),
                MechanicalRegistries.SIMPLE_SHAFT_BLOCK.get(),
                MechanicalRegistries.MECHANICAL_GENERATOR_BLOCK.get(),
                MechanicalRegistries.CLUTCH_BLOCK.get(),
                MechanicalRegistries.FLYWHEEL_BLOCK.get(),
                MechanicalRegistries.ELECTRICAL_MOTOR_BLOCK.get(),
                MechanicalRegistries.JOINT_HUB_BLOCK.get(),
                MechanicalRegistries.VERTICAL_HUB_BLOCK.get(),
                MechanicalRegistries.TACHOMETER_BLOCK.get(),
                MechanicalRegistries.ROLLING_SHAFT_MACHINE_BLOCK.get(),
                RailroadRegistries.UNDER_TRACK_POWER_BLOCK.get(),
                RailroadRegistries.OVERHEAD_LINES_BLOCK.get(),
                IntegrationRegistries.FE_CONVERTER_BLOCK.get(),
                LogicRegistries.SIGNAL_TRIMMER_BLOCK.get(),
                MqttRegistries.MQTT_ENERGY_METER_BLOCK.get(),
                MqttRegistries.MQTT_SIGNAL_CONTROLLER_BLOCK.get()
        );
        for (LogicGateType gateType : LogicGateType.values()) {
            tag(ELN_MACHINES).add(LogicRegistries.GATE_BLOCKS.get(gateType).get());
        }
    }
}
