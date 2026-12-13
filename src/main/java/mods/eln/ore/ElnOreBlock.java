package mods.eln.ore;

import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Ore block for ElectricalAge minerals (Lead, Tungsten, Cinnabar),
 * supporting both stone and deepslate variants.
 */
public class ElnOreBlock extends DropExperienceBlock {
    private final ElnOreType oreType;
    private final boolean deepslate;

    /**
     * Creates an ore block with properties derived from {@link ElnOreType}.
     *
     * @param oreType   mineral type specification
     * @param deepslate whether this is the deepslate variant
     */
    public ElnOreBlock(ElnOreType oreType, boolean deepslate) {
        super(createProperties(oreType, deepslate), createXpRange(oreType));
        this.oreType = oreType;
        this.deepslate = deepslate;
    }

    private static BlockBehaviour.Properties createProperties(ElnOreType oreType, boolean deepslate) {
        float hardness = deepslate ? oreType.getDeepslateHardness() : oreType.getHardness();
        return BlockBehaviour.Properties.of()
                .mapColor(deepslate ? MapColor.DEEPSLATE : MapColor.STONE)
                .requiresCorrectToolForDrops()
                .strength(hardness, oreType.getResistance())
                .sound(deepslate ? SoundType.DEEPSLATE : SoundType.STONE);
    }

    private static IntProvider createXpRange(ElnOreType oreType) {
        return oreType == ElnOreType.CINNABAR ? UniformInt.of(0, 2) : ConstantInt.of(0);
    }

    /** Returns the {@link ElnOreType} represented by this block. */
    public ElnOreType getOreType() {
        return oreType;
    }

    /** Returns {@code true} if this is a deepslate ore variant. */
    public boolean isDeepslate() {
        return deepslate;
    }
}
