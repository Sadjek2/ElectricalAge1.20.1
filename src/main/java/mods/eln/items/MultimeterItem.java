package mods.eln.items;

import mods.eln.node.ElnNodeBlockEntity;
import mods.eln.node.ElnNodeKind;
import mods.eln.node.FuelGeneratorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Locale;

/**
 * ElectricalAge Multimeter (Allmeter) tool for inspecting live node voltage, current, power, and temperature.
 */
public class MultimeterItem extends Item {
    public MultimeterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }

        BlockPos pos = context.getClickedPos();
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof FuelGeneratorBlockEntity gen) {
            String voltage = String.format(Locale.ROOT, "%.1f", gen.getVoltage());
            String current = String.format(Locale.ROOT, "%.2f", gen.getCurrent());
            String power = String.format(Locale.ROOT, "%.1f", gen.getPower());
            String fuel = String.format(Locale.ROOT, "%.0f", gen.getTankLevel() * 100.0);
            player.displayClientMessage(
                    Component.translatable("message.eln.multimeter.fuel_generator",
                            voltage, current, power, fuel),
                    true
            );
            return InteractionResult.CONSUME;
        }
        if (blockEntity instanceof ElnNodeBlockEntity node) {
            String voltage = String.format(Locale.ROOT, "%.1f", node.getVoltage());
            String current = String.format(Locale.ROOT, "%.2f", node.getCurrent());
            String power = String.format(Locale.ROOT, "%.1f", node.getPower());
            String temp = String.format(Locale.ROOT, "%.1f", node.getTemperature());
            if (node.getNodeKind() == ElnNodeKind.TEST_TRANSFORMER) {
                String primaryV = String.format(Locale.ROOT, "%.1f", node.getVoltage());
                String secondaryV = String.format(Locale.ROOT, "%.1f", node.getSecondaryVoltage());
                String ratio = String.format(Locale.ROOT, "%.2fx", node.getTransformerRatio());
                player.displayClientMessage(
                        Component.translatable("message.eln.multimeter.test_transformer",
                                primaryV, secondaryV, ratio),
                        true
                );
                return InteractionResult.CONSUME;
            }
            if (node.getNodeKind() == ElnNodeKind.TEST_CAPACITOR) {
                double energyJ = 0.5 * 0.1 * node.getVoltage() * node.getVoltage();
                String energy = String.format(Locale.ROOT, "%.1f", energyJ);
                player.displayClientMessage(
                        Component.translatable("message.eln.multimeter.test_capacitor",
                                voltage, energy),
                        true
                );
                return InteractionResult.CONSUME;
            }
            if (node.getNodeKind() == ElnNodeKind.LAMP) {
                if (node.isLampBurnedOut()) {
                    player.displayClientMessage(
                            Component.translatable("message.eln.multimeter.lamp_burned_out", voltage, temp),
                            true
                    );
                } else {
                    String life = String.format(Locale.ROOT, "%.0f", node.getLampLife() * 100.0);
                    player.displayClientMessage(
                            Component.translatable("message.eln.multimeter.lamp",
                                    voltage, current, power, temp, life),
                            true
                    );
                }
                return InteractionResult.CONSUME;
            }
            player.displayClientMessage(
                    Component.translatable("message.eln.multimeter.reading",
                            voltage, current, power, temp),
                    true
            );
            return InteractionResult.CONSUME;
        }

        player.displayClientMessage(
                Component.translatable("message.eln.multimeter.no_node"),
                true
        );
        return InteractionResult.CONSUME;
    }
}
