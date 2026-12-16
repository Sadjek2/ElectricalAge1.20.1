package mods.eln.datagen;

import mods.eln.core.ModRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

import java.util.List;
import java.util.Set;

/**
 * Generates self-drop loot tables for core blocks that did not have static JSON loot tables.
 */
public final class ElnLootTableProvider {
    private ElnLootTableProvider() {
    }

    public static LootTableProvider create(PackOutput output) {
        return new LootTableProvider(
                output,
                Set.of(),
                List.of(new LootTableProvider.SubProviderEntry(CoreBlockLoot::new, LootContextParamSets.BLOCK))
        );
    }

    private static final class CoreBlockLoot extends BlockLootSubProvider {
        private CoreBlockLoot() {
            super(Set.of(), FeatureFlags.REGISTRY.allFlags());
        }

        @Override
        protected void generate() {
            dropSelf(ModRegistries.COPPER_CABLE_BLOCK.get());
            dropSelf(ModRegistries.DC_GENERATOR_BLOCK.get());
            dropSelf(ModRegistries.FUEL_GENERATOR_50V_BLOCK.get());
            dropSelf(ModRegistries.FUEL_GENERATOR_200V_BLOCK.get());
            dropSelf(ModRegistries.LAMP_BLOCK.get());
            dropSelf(ModRegistries.SWITCH_BLOCK.get());
        }

        @Override
        protected Iterable<Block> getKnownBlocks() {
            return List.of(
                    ModRegistries.COPPER_CABLE_BLOCK.get(),
                    ModRegistries.DC_GENERATOR_BLOCK.get(),
                    ModRegistries.FUEL_GENERATOR_50V_BLOCK.get(),
                    ModRegistries.FUEL_GENERATOR_200V_BLOCK.get(),
                    ModRegistries.LAMP_BLOCK.get(),
                    ModRegistries.SWITCH_BLOCK.get()
            );
        }
    }
}
