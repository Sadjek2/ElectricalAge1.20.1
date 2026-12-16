package mods.eln.integration;

import mods.eln.ElnMod;
import mods.eln.node.IElnElectricalNode;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.ThermalLoad;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

import java.util.Locale;

/**
 * Jade (WAILA) integration plugin displaying live electrical voltage, current,
 * and thermal temperature for any {@link IElnElectricalNode} block entity.
 */
@WailaPlugin
public class ElnJadePlugin implements IWailaPlugin {
    public static final ResourceLocation UID = new ResourceLocation(ElnMod.MOD_ID, "electrical_node");

    private static final String TAG_HAS_ELN = "ElnJadeActive";
    private static final String TAG_VOLTAGE = "ElnJadeVoltage";
    private static final String TAG_CURRENT = "ElnJadeCurrent";
    private static final String TAG_HAS_TEMP = "ElnJadeHasTemp";
    private static final String TAG_TEMP_C = "ElnJadeTempC";

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(NodeDataProvider.INSTANCE, BlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(NodeComponentProvider.INSTANCE, Block.class);
    }

    private enum NodeDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof IElnElectricalNode node)) {
                return;
            }
            ElectricalLoad load = findPrimaryLoad(node, accessor.getSide());
            ThermalLoad thermal = node.getThermalLoad();
            if (load == null && thermal == null) {
                return;
            }
            data.putBoolean(TAG_HAS_ELN, true);
            if (load != null) {
                double v = load.getVoltage();
                double i = load.getCurrent();
                data.putDouble(TAG_VOLTAGE, Double.isFinite(v) ? v : 0.0);
                data.putDouble(TAG_CURRENT, Double.isFinite(i) ? i : 0.0);
            }
            if (thermal != null) {
                double tempC = PhysicalConstant.ambientTemperatureCelsius + thermal.getTemperature();
                if (Double.isFinite(tempC)) {
                    data.putBoolean(TAG_HAS_TEMP, true);
                    data.putDouble(TAG_TEMP_C, tempC);
                }
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        private static ElectricalLoad findPrimaryLoad(IElnElectricalNode node, Direction preferredSide) {
            if (preferredSide != null) {
                ElectricalLoad sideLoad = node.getElectricalLoadForDirection(preferredSide);
                if (sideLoad != null) {
                    return sideLoad;
                }
            }
            for (Direction dir : Direction.values()) {
                ElectricalLoad load = node.getElectricalLoadForDirection(dir);
                if (load != null) {
                    return load;
                }
            }
            return null;
        }
    }

    private enum NodeComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.getBoolean(TAG_HAS_ELN)) {
                return;
            }
            if (data.contains(TAG_VOLTAGE)) {
                double voltage = data.getDouble(TAG_VOLTAGE);
                double current = data.getDouble(TAG_CURRENT);
                tooltip.add(Component.translatable(
                        "jade.eln.electrical",
                        String.format(Locale.ROOT, "%.1f", voltage),
                        String.format(Locale.ROOT, "%.2f", current)
                ));
            }
            if (data.getBoolean(TAG_HAS_TEMP)) {
                double tempC = data.getDouble(TAG_TEMP_C);
                tooltip.add(Component.translatable(
                        "jade.eln.temperature",
                        String.format(Locale.ROOT, "%.1f", tempC)
                ));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}
