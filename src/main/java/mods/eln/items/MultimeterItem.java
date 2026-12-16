package mods.eln.items;

import mods.eln.node.ElnNodeBlockEntity;
import mods.eln.node.ElnNodeKind;
import mods.eln.node.FuelGeneratorBlockEntity;
import mods.eln.node.IElnElectricalNode;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.ThermalLoad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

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
        if (blockEntity instanceof IElnElectricalNode electricalNode) {
            ElectricalLoad load = resolveElectricalLoad(electricalNode, context.getClickedFace());
            ThermalLoad thermal = electricalNode.getThermalLoad();
            if (load != null || thermal != null) {
                double u = load != null ? load.getVoltage() : 0.0;
                double i = load != null ? load.getCurrent() : 0.0;
                double p = Math.abs(u * i);
                double t = thermal != null
                        ? PhysicalConstant.ambientTemperatureCelsius + thermal.getTemperature()
                        : PhysicalConstant.ambientTemperatureCelsius;
                player.displayClientMessage(
                        Component.translatable("message.eln.multimeter.reading",
                                String.format(Locale.ROOT, "%.1f", u),
                                String.format(Locale.ROOT, "%.2f", i),
                                String.format(Locale.ROOT, "%.1f", p),
                                String.format(Locale.ROOT, "%.1f", t)),
                        true
                );
                return InteractionResult.CONSUME;
            }
        }

        player.displayClientMessage(
                Component.translatable("message.eln.multimeter.no_node"),
                true
        );
        return InteractionResult.CONSUME;
    }

    /**
     * Resolves the {@link ElectricalLoad} to probe on a generic {@link IElnElectricalNode},
     * preferring the clicked face and falling back to any exposed electrical port.
     */
    @Nullable
    public static ElectricalLoad resolveElectricalLoad(IElnElectricalNode node, @Nullable Direction preferredFace) {
        if (preferredFace != null) {
            ElectricalLoad direct = node.getElectricalLoadForDirection(preferredFace);
            if (direct != null) {
                return direct;
            }
        }
        for (Direction dir : Direction.values()) {
            ElectricalLoad candidate = node.getElectricalLoadForDirection(dir);
            if (candidate != null) {
                return candidate;
            }
        }
        return null;
    }
}
