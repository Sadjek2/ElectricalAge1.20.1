package mods.eln.datagen;

import mods.eln.ElnMod;
import mods.eln.ore.OreRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraftforge.common.data.BlockTagsProvider;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Generates ElectricalAge block tags under {@code data/eln/tags/blocks/}
 * (avoiding collision with hand-maintained {@code minecraft:mineable/pickaxe} ore tags).
 */
public class ElnBlockTagsProvider extends BlockTagsProvider {
    public static final TagKey<Block> ELN_ORES = BlockTags.create(new ResourceLocation(ElnMod.MOD_ID, "ores"));
    public static final TagKey<Block> ELN_MACHINES = BlockTags.create(new ResourceLocation(ElnMod.MOD_ID, "machines"));

    private static final Set<String> EXCLUDED_FROM_MACHINES = Set.of(
            "lead_ore", "deepslate_lead_ore",
            "tungsten_ore", "deepslate_tungsten_ore",
            "cinnabar_ore", "deepslate_cinnabar_ore",
            "ghost_block", "solar_panel_ghost",
            "test_capacitor", "test_transformer"
    );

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

        var machinesTag = tag(ELN_MACHINES);
        ForgeRegistries.BLOCKS.getEntries().stream()
                .filter(e -> ElnMod.MOD_ID.equals(e.getKey().location().getNamespace()))
                .filter(e -> !EXCLUDED_FROM_MACHINES.contains(e.getKey().location().getPath()))
                .filter(e -> !(e.getValue() instanceof LiquidBlock))
                .sorted(Comparator.comparing(e -> e.getKey().location().getPath()))
                .forEach(e -> machinesTag.add(e.getValue()));
    }
}
