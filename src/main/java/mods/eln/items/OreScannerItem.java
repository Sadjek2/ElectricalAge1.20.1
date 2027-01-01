package mods.eln.items;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Powered Ore Scanner: scans a {@code 6}-block radius for Forge-tagged ores and reports counts.
 */
public class OreScannerItem extends BaseElectricToolItem {
    public static final int MAX_ENERGY_FE = 10_000;
    public static final int SCAN_COST_FE = 250;
    public static final int SCAN_RADIUS = 6;

    public OreScannerItem(Properties properties) {
        super(MAX_ENERGY_FE, properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }
        if (!tryConsumeEnergy(stack, SCAN_COST_FE)) {
            player.displayClientMessage(Component.translatable("message.eln.tool.no_energy"), true);
            return InteractionResultHolder.fail(stack);
        }

        BlockPos center = player.blockPosition();
        Map<String, Integer> found = new LinkedHashMap<>();
        int total = 0;
        double nearestDistSq = Double.MAX_VALUE;

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -SCAN_RADIUS; dx <= SCAN_RADIUS; dx++) {
            for (int dy = -SCAN_RADIUS; dy <= SCAN_RADIUS; dy++) {
                for (int dz = -SCAN_RADIUS; dz <= SCAN_RADIUS; dz++) {
                    cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (!level.isLoaded(cursor)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(cursor);
                    if (state.is(Tags.Blocks.ORES)) {
                        total++;
                        double distSq = dx * dx + dy * dy + dz * dz;
                        if (distSq < nearestDistSq) {
                            nearestDistSq = distSq;
                        }
                        String name = state.getBlock().getName().getString();
                        found.merge(name, 1, Integer::sum);
                    }
                }
            }
        }

        level.playSound(null, center, SoundEvents.NOTE_BLOCK_CHIME.get(), SoundSource.PLAYERS, 0.7f, total > 0 ? 1.4f : 0.7f);

        if (total == 0) {
            player.displayClientMessage(Component.translatable("message.eln.ore_scanner.none", SCAN_RADIUS), true);
        } else {
            int nearest = (int) Math.round(Math.sqrt(nearestDistSq));
            StringBuilder summary = new StringBuilder();
            int shown = 0;
            for (Map.Entry<String, Integer> e : found.entrySet()) {
                if (shown >= 3) {
                    break;
                }
                if (shown > 0) {
                    summary.append(", ");
                }
                summary.append(e.getKey()).append(" x").append(e.getValue());
                shown++;
            }
            player.displayClientMessage(
                    Component.translatable("message.eln.ore_scanner.found", total, nearest, summary.toString()),
                    true
            );
        }
        player.getCooldowns().addCooldown(this, 10);
        return InteractionResultHolder.consume(stack);
    }
}
