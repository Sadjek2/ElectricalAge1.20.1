package mods.eln.node;

import mods.eln.blocks.CopperCableBlock;
import mods.eln.blocks.CopperCableVisualState;
import mods.eln.blocks.DcGeneratorBlock;
import mods.eln.blocks.FuelGeneratorBlock;
import mods.eln.blocks.LampBlock;
import mods.eln.blocks.SurfaceMountHelper;
import mods.eln.blocks.SwitchBlock;
import mods.eln.blocks.TestCapacitorBlock;
import mods.eln.blocks.TestTransformerBlock;
import mods.eln.core.ModRegistries;
import mods.eln.menu.DcGeneratorMenu;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.LampPhysics;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.heater.ElectricalLoadHeatThermalLoad;
import mods.eln.sim.mna.component.Capacitor;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.ResistorSwitch;
import mods.eln.sim.mna.component.Transformer;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.sim.mna.misc.MnaConst;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity representing an electrical node in the Minecraft world.
 * Owns native {@code sim/} components ({@link ElectricalLoad}, {@link ThermalLoad},
 * {@link ResistorSwitch}, {@link Transformer}, {@link Capacitor}, {@link VoltageSource})
 * registered into the per-level {@link Simulator}.
 */
public class ElnNodeBlockEntity extends BlockEntity implements MenuProvider, IElnElectricalNode {
    public static final double TEST_CAPACITOR_FARADS = 0.1;

    private static final String TAG_VOLTAGE = "ElnVoltage";
    private static final String TAG_CURRENT = "ElnCurrent";
    private static final String TAG_POWER = "ElnPower";
    private static final String TAG_TEMPERATURE = "ElnTemperature";
    private static final String TAG_CONFIGURED_VOLTAGE = "ElnConfiguredVoltage";
    private static final String TAG_LAMP_LIFE = "ElnLampLife";
    private static final String TAG_TRANSFORMER_RATIO = "ElnTransformerRatio";
    private static final String TAG_SECONDARY_VOLTAGE = "ElnSecondaryVoltage";

    private double voltage = 0.0;
    private double secondaryVoltage = 0.0;
    private double transformerRatio = 0.25;
    private double observedTerminalVoltage = 0.0;
    private double observedTerminalVoltageB = 0.0;
    private double current = 0.0;
    private double power = 0.0;
    private double temperature = PhysicalConstant.ambientTemperatureCelsius;
    private double configuredVoltage = ElnNodeKind.GENERATOR.sourceVoltage;
    private double lampLife = 1.0;
    private ContainerData dcContainerData;
    private ThermalWatchdog thermalWatchdog;
    private VoltageWatchdog voltageWatchdog;
    private VoltageWatchdog voltageWatchdogB;
    private boolean watchdogsInitialized = false;

    // Native Simulator entities (active while registered in WorldCircuitManager)
    protected Simulator attachedSimulator;
    protected ElectricalLoad primaryLoad;
    protected ElectricalLoad secondaryLoad;
    protected ElectricalLoad internalLoad;
    private Resistor pullDown;
    private Resistor pullDownB;
    private Resistor loadResistor;
    private ResistorSwitch resistorSwitch;
    private Transformer transformer;
    private Capacitor capacitor;
    private VoltageSource voltageSource;
    protected Resistor sourceSeriesResistor;
    private ThermalLoad thermalLoad;
    private ElectricalLoadHeatThermalLoad heaterProcess;

    public ElnNodeBlockEntity(BlockPos pos, BlockState state) {
        this(ModRegistries.NODE_BLOCK_ENTITY.get(), pos, state);
    }

    protected ElnNodeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ElnNodeKind getNodeKind() {
        Block block = getBlockState().getBlock();
        if (block instanceof DcGeneratorBlock) {
            return ElnNodeKind.GENERATOR;
        }
        if (block instanceof SwitchBlock) {
            return ElnNodeKind.SWITCH;
        }
        if (block instanceof LampBlock) {
            return ElnNodeKind.LAMP;
        }
        if (block instanceof TestTransformerBlock) {
            return ElnNodeKind.TEST_TRANSFORMER;
        }
        if (block instanceof TestCapacitorBlock) {
            return ElnNodeKind.TEST_CAPACITOR;
        }
        return ElnNodeKind.CABLE;
    }

    public boolean isConducting() {
        BlockState state = getBlockState();
        if (state.getBlock() instanceof SwitchBlock) {
            return state.getValue(SwitchBlock.CLOSED);
        }
        return true;
    }

    public boolean isSourceActive() {
        BlockState state = getBlockState();
        if (state.getBlock() instanceof DcGeneratorBlock) {
            return state.getValue(DcGeneratorBlock.POWERED);
        }
        return false;
    }

    public double getSourceVoltage() {
        return getNodeKind() == ElnNodeKind.GENERATOR ? configuredVoltage : getNodeKind().sourceVoltage;
    }

    public double getConfiguredVoltage() {
        return configuredVoltage;
    }

    public void setConfiguredVoltage(double configuredVoltage) {
        this.configuredVoltage = Math.max(0.0, Math.min(1000.0, configuredVoltage));
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.dc_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new DcGeneratorMenu(containerId, playerInventory, this);
    }

    public ContainerData getContainerData() {
        if (dcContainerData == null) {
            dcContainerData = new ContainerData() {
                @Override
                public int get(int index) {
                    return switch (index) {
                        case 0 -> (int) Math.round(configuredVoltage * 10.0);
                        case 1 -> isSourceActive() ? 1 : 0;
                        case 2 -> (int) Math.round(getVoltage() * 10.0);
                        case 3 -> (int) Math.round(getCurrent() * 100.0);
                        case 4 -> (int) Math.round(getPower());
                        case 5 -> (int) Math.round(getTemperature() * 10.0);
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {
                }

                @Override
                public int getCount() {
                    return DcGeneratorMenu.DATA_COUNT;
                }
            };
        }
        return dcContainerData;
    }

    public double getSourceInternalResistance() {
        return getNodeKind().sourceInternalResistance;
    }

    public double getSourceMaxCurrent() {
        return Double.POSITIVE_INFINITY;
    }

    public double getSourceTargetPower() {
        return 0.0;
    }

    public double getSourceMaxVoltage() {
        return getSourceVoltage();
    }

    public double getTransformerRatio() {
        return transformerRatio;
    }

    public double toggleTransformerRatio() {
        this.transformerRatio = this.transformerRatio > 1.0 ? 0.25 : 4.0;
        if (transformer != null) {
            transformer.setRatio(this.transformerRatio);
        }
        setChanged();
        return this.transformerRatio;
    }

    public double getSecondaryVoltage() {
        return secondaryVoltage;
    }

    public void setSecondaryVoltage(double secondaryVoltage) {
        this.secondaryVoltage = secondaryVoltage;
    }

    @Override
    public BlockPos getNodePos() {
        return getBlockPos();
    }

    @Override
    public boolean isNodeRemoved() {
        return isRemoved();
    }

    @Override
    public boolean canConnectInDirection(Direction direction) {
        if (getNodeKind() == ElnNodeKind.SWITCH) {
            BlockState state = getBlockState();
            if (state.hasProperty(SwitchBlock.FACING)) {
                return direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD)
                        || direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK);
            }
            return direction == Direction.NORTH || direction == Direction.SOUTH;
        }
        if (getNodeKind() == ElnNodeKind.TEST_TRANSFORMER) {
            BlockState state = getBlockState();
            if (state.hasProperty(TestTransformerBlock.FACING)) {
                Direction facing = state.getValue(TestTransformerBlock.FACING);
                return direction == facing || direction == facing.getOpposite();
            }
        }
        return true;
    }

    public boolean hasThermalLoad() {
        return getNodeKind().hasThermalLoad;
    }

    public double getLampLife() {
        return lampLife;
    }

    public boolean isLampBurnedOut() {
        return getNodeKind() == ElnNodeKind.LAMP && lampLife <= 0.0;
    }

    public double getVoltage() {
        return voltage;
    }

    public double getCurrent() {
        return current;
    }

    public double getPower() {
        return power;
    }

    public double getTemperature() {
        return temperature;
    }

    @Nullable
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        ElnNodeKind kind = getNodeKind();
        if (kind == ElnNodeKind.SWITCH) {
            BlockState state = getBlockState();
            if (state.hasProperty(SwitchBlock.FACING)) {
                if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD)) {
                    return primaryLoad;
                }
                if (direction == SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK)) {
                    return secondaryLoad;
                }
                return null;
            }
            if (direction == Direction.NORTH) {
                return primaryLoad;
            }
            if (direction == Direction.SOUTH) {
                return secondaryLoad;
            }
            return null;
        }
        if (kind == ElnNodeKind.TEST_TRANSFORMER) {
            BlockState state = getBlockState();
            Direction facing = state.hasProperty(TestTransformerBlock.FACING)
                    ? state.getValue(TestTransformerBlock.FACING)
                    : Direction.NORTH;
            if (direction == facing) {
                return secondaryLoad;
            }
            if (direction == facing.getOpposite()) {
                return primaryLoad;
            }
            return null;
        }
        return primaryLoad;
    }

    @Nullable
    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public void attachToSimulator(Simulator sim) {
        if (attachedSimulator == sim) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        attachedSimulator = sim;

        ElnNodeKind kind = getNodeKind();
        primaryLoad = new ElectricalLoad();
        primaryLoad.setSerialResistance(kind.seriesResistance);
        if (kind == ElnNodeKind.TEST_CAPACITOR) {
            primaryLoad.setVoltage(this.voltage);
        }
        sim.addElectricalLoad(primaryLoad);
        pullDown = new Resistor(primaryLoad, null).pullDown();
        sim.addElectricalComponent(pullDown);

        if (hasThermalLoad() && kind.coolingFactor > 0.0 && kind.thermalConductance > 0.0 && kind.thermalMass > 0.0) {
            double relTemp = this.temperature - PhysicalConstant.ambientTemperatureCelsius;
            thermalLoad = new ThermalLoad(
                    relTemp,
                    1.0 / kind.coolingFactor,
                    1.0 / kind.thermalConductance,
                    kind.thermalMass
            );
            thermalLoad.setAsSlow();
            sim.addThermalLoad(thermalLoad);

            heaterProcess = new ElectricalLoadHeatThermalLoad(primaryLoad, thermalLoad);
            if (Double.isFinite(kind.maxSelfHeatingRateCPerSec) && kind.maxSelfHeatingRateCPerSec > 0.0) {
                heaterProcess.limitTemperatureRate(kind.maxSelfHeatingRateCPerSec);
            }
            sim.addThermalSlowProcess(heaterProcess);
        }

        switch (kind) {
            case SWITCH -> {
                secondaryLoad = new ElectricalLoad();
                secondaryLoad.setSerialResistance(kind.seriesResistance);
                sim.addElectricalLoad(secondaryLoad);
                pullDownB = new Resistor(secondaryLoad, null).pullDown();
                sim.addElectricalComponent(pullDownB);

                resistorSwitch = new ResistorSwitch("switch", primaryLoad, secondaryLoad);
                resistorSwitch.setResistance(kind.seriesResistance);
                resistorSwitch.setState(isConducting());
                sim.addElectricalComponent(resistorSwitch);
            }
            case LAMP -> {
                loadResistor = new Resistor(primaryLoad, null)
                        .setResistance(isLampBurnedOut() ? MnaConst.highImpedance : kind.loadResistance);
                sim.addElectricalComponent(loadResistor);
            }
            case GENERATOR -> {
                attachSourceToSimulator(sim);
                syncSourceParameters();
            }
            case TEST_TRANSFORMER -> {
                secondaryLoad = new ElectricalLoad();
                secondaryLoad.setSerialResistance(kind.seriesResistance);
                sim.addElectricalLoad(secondaryLoad);
                pullDownB = new Resistor(secondaryLoad, null).pullDown();
                sim.addElectricalComponent(pullDownB);

                transformer = new Transformer(primaryLoad, secondaryLoad);
                transformer.setRatio(transformerRatio);
                sim.addElectricalComponent(transformer);
            }
            case TEST_CAPACITOR -> {
                capacitor = new Capacitor(primaryLoad, null);
                capacitor.setCoulombs(TEST_CAPACITOR_FARADS);
                sim.addElectricalComponent(capacitor);
            }
            case CABLE -> primaryLoad.setCanBeSimplifiedByLine(true);
        }
    }

    protected void attachSourceToSimulator(Simulator sim) {
        internalLoad = new ElectricalLoad();
        sim.addElectricalLoad(internalLoad);
        sourceSeriesResistor = new Resistor(internalLoad, primaryLoad);
        sim.addElectricalComponent(sourceSeriesResistor);
        voltageSource = new VoltageSource("dc_gen", internalLoad, null);
        sim.addElectricalComponent(voltageSource);
    }

    protected void detachSourceFromSimulator(Simulator sim) {
        if (voltageSource != null) {
            sim.removeElectricalComponent(voltageSource);
            voltageSource = null;
        }
    }

    protected void syncSourceParameters() {
        if (sourceSeriesResistor == null || voltageSource == null) {
            return;
        }
        if (isSourceActive()) {
            voltageSource.setVoltage(getSourceVoltage());
            sourceSeriesResistor.setResistance(Math.max(1e-4, getSourceInternalResistance()));
        } else {
            voltageSource.setVoltage(0.0);
            sourceSeriesResistor.setResistance(MnaConst.highImpedance);
        }
    }

    public void detachFromSimulator(Simulator sim) {
        if (sim != null) {
            if (heaterProcess != null) {
                sim.removeThermalSlowProcess(heaterProcess);
            }
            if (thermalLoad != null) {
                sim.removeThermalLoad(thermalLoad);
            }
            detachSourceFromSimulator(sim);
            if (sourceSeriesResistor != null) {
                sim.removeElectricalComponent(sourceSeriesResistor);
            }
            if (resistorSwitch != null) {
                sim.removeElectricalComponent(resistorSwitch);
            }
            if (loadResistor != null) {
                sim.removeElectricalComponent(loadResistor);
            }
            if (transformer != null) {
                sim.removeElectricalComponent(transformer);
            }
            if (capacitor != null) {
                sim.removeElectricalComponent(capacitor);
            }
            if (pullDown != null) {
                sim.removeElectricalComponent(pullDown);
            }
            if (pullDownB != null) {
                sim.removeElectricalComponent(pullDownB);
            }
            if (internalLoad != null) {
                sim.removeElectricalLoad(internalLoad);
            }
            if (secondaryLoad != null) {
                sim.removeElectricalLoad(secondaryLoad);
            }
            if (primaryLoad != null) {
                sim.removeElectricalLoad(primaryLoad);
            }
        }

        heaterProcess = null;
        thermalLoad = null;
        sourceSeriesResistor = null;
        resistorSwitch = null;
        loadResistor = null;
        transformer = null;
        capacitor = null;
        pullDown = null;
        pullDownB = null;
        internalLoad = null;
        secondaryLoad = null;
        primaryLoad = null;
        attachedSimulator = null;
    }

    public void preSimulatorStep(double dtSeconds) {
        ElnNodeKind kind = getNodeKind();
        switch (kind) {
            case SWITCH -> {
                if (resistorSwitch != null) {
                    boolean conducting = isConducting();
                    if (resistorSwitch.getState() != conducting) {
                        resistorSwitch.setState(conducting);
                    }
                }
            }
            case LAMP -> {
                if (loadResistor != null) {
                    double targetR = isLampBurnedOut() ? MnaConst.highImpedance : kind.loadResistance;
                    if (Math.abs(loadResistor.getResistance() - targetR) > 1e-9) {
                        loadResistor.setResistance(targetR);
                    }
                }
            }
            case GENERATOR -> syncSourceParameters();
            case TEST_TRANSFORMER -> {
                if (transformer != null && Math.abs(transformer.getRatio() - transformerRatio) > 1e-9) {
                    transformer.setRatio(transformerRatio);
                }
            }
            default -> {
            }
        }
    }

    public void postSimulatorStep(double dtSeconds) {
        if (primaryLoad == null) {
            return;
        }
        ElnNodeKind kind = getNodeKind();

        double newVoltage = cleanZero(primaryLoad.getVoltage());
        double newCurrent;
        double newPower;
        double termA = Math.abs(newVoltage);
        double termB = termA;

        switch (kind) {
            case SWITCH -> {
                termB = secondaryLoad != null ? Math.abs(cleanZero(secondaryLoad.getVoltage())) : 0.0;
                if (isConducting() && resistorSwitch != null) {
                    newCurrent = cleanZero(Math.abs(resistorSwitch.getCurrent()));
                    newPower = Math.abs(newVoltage) * newCurrent;
                } else {
                    newVoltage = 0.0;
                    newCurrent = 0.0;
                    newPower = 0.0;
                }
            }
            case LAMP -> {
                if (!isLampBurnedOut() && loadResistor != null) {
                    newCurrent = cleanZero(Math.abs(loadResistor.getCurrent()));
                    newPower = Math.abs(newVoltage) * newCurrent;
                } else {
                    newCurrent = 0.0;
                    newPower = 0.0;
                }
            }
            case GENERATOR -> {
                newCurrent = cleanZero(readSourceCurrent());
                newPower = Math.abs(newVoltage) * newCurrent;
            }
            case TEST_TRANSFORMER -> {
                double secV = secondaryLoad != null ? cleanZero(secondaryLoad.getVoltage()) : 0.0;
                this.secondaryVoltage = secV;
                newCurrent = cleanZero(primaryLoad.getCurrent());
                newPower = Math.abs(newVoltage) * newCurrent;
            }
            default -> {
                newCurrent = cleanZero(primaryLoad.getCurrent());
                newPower = 2.0 * newCurrent * newCurrent * kind.seriesResistance;
            }
        }

        double newTemp = thermalLoad != null
                ? PhysicalConstant.ambientTemperatureCelsius + thermalLoad.getTemperature()
                : PhysicalConstant.ambientTemperatureCelsius;

        boolean changed = Math.abs(this.voltage - newVoltage) > 1e-3
                || Math.abs(this.current - newCurrent) > 1e-3
                || Math.abs(this.power - newPower) > 1e-3
                || Math.abs(this.temperature - newTemp) > 1e-2;

        this.voltage = newVoltage;
        this.observedTerminalVoltage = termA;
        this.observedTerminalVoltageB = termB;
        this.current = newCurrent;
        this.power = newPower;
        this.temperature = newTemp;

        if (level != null && !level.isClientSide()) {
            ensureWatchdogsInitialized();
            if (thermalWatchdog != null && thermalWatchdog.process(dtSeconds)) {
                return;
            }
            if (voltageWatchdog != null && voltageWatchdog.process(dtSeconds)) {
                return;
            }
            if (voltageWatchdogB != null && voltageWatchdogB.process(dtSeconds)) {
                return;
            }
        }

        if (level != null && !level.isClientSide() && kind == ElnNodeKind.LAMP) {
            boolean wasAlive = this.lampLife > 0.0;
            double nextLife = LampPhysics.stepLife(
                    this.lampLife,
                    this.voltage,
                    kind.nominalVoltage,
                    LampPhysics.DEFAULT_NOMINAL_LIFE_SECONDS,
                    dtSeconds
            );
            if (Math.abs(nextLife - this.lampLife) > 1e-6) {
                this.lampLife = nextLife;
                changed = true;
            }
            if (wasAlive && this.lampLife <= 0.0) {
                level.playSound(null, worldPosition, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.7f, 1.4f);
            }

            BlockState state = getBlockState();
            int targetLight = isLampBurnedOut()
                    ? 0
                    : LampPhysics.computeLightLevel(this.voltage, kind.nominalVoltage);
            boolean shouldBeLit = targetLight > 0;
            if (state.hasProperty(LampBlock.LIT) && state.hasProperty(LampBlock.LIGHT_LEVEL)) {
                if (state.getValue(LampBlock.LIT) != shouldBeLit
                        || state.getValue(LampBlock.LIGHT_LEVEL) != targetLight) {
                    level.setBlock(
                            worldPosition,
                            state.setValue(LampBlock.LIT, shouldBeLit).setValue(LampBlock.LIGHT_LEVEL, targetLight),
                            Block.UPDATE_ALL
                    );
                }
            }
        }

        if (changed) {
            setChanged();
        }
    }

    protected double readSourceCurrent() {
        return (isSourceActive() && voltageSource != null) ? Math.abs(voltageSource.getCurrent()) : 0.0;
    }

    private static double cleanZero(double v) {
        return (Double.isNaN(v) || Math.abs(v) < 1e-6) ? 0.0 : v;
    }

    private void ensureWatchdogsInitialized() {
        if (watchdogsInitialized || level == null || level.isClientSide()) {
            return;
        }
        watchdogsInitialized = true;
        ElnNodeKind kind = getNodeKind();
        WorldExplosion explosion = new WorldExplosion(level, worldPosition, kind.name()).cableExplosion();
        IDestructible deferredExplosion = new IDestructible() {
            @Override
            public void destruct() {
                WorldCircuitManager.queueDestruction(level, explosion);
            }

            @Override
            public String describe() {
                return explosion.describe();
            }
        };

        if (hasThermalLoad() && kind.maxTemperatureC > 0.0) {
            double timeoutReset = Math.max(1.0, kind.maxTemperatureC - PhysicalConstant.ambientTemperatureCelsius);
            thermalWatchdog = new ThermalWatchdog(this::getTemperature)
                    .setTemperatureLimits(kind.maxTemperatureC, PhysicalConstant.minTemperatureCelsius, timeoutReset);
            thermalWatchdog.setDestroys(deferredExplosion);
        }
        if (kind.hasVoltageWatchdog && kind.nominalVoltage > 0.0) {
            voltageWatchdog = new VoltageWatchdog(() -> observedTerminalVoltage)
                    .setNominalVoltage(kind.nominalVoltage);
            voltageWatchdog.setDestroys(deferredExplosion);
            if (kind == ElnNodeKind.SWITCH) {
                voltageWatchdogB = new VoltageWatchdog(() -> observedTerminalVoltageB)
                        .setNominalVoltage(kind.nominalVoltage);
                voltageWatchdogB.setDestroys(deferredExplosion);
            }
        }
    }

    @Override
    public void setBlockState(BlockState newState) {
        BlockState oldState = getBlockState();
        super.setBlockState(newState);
        if (level != null && !level.isClientSide() && attachedSimulator != null && hasFacingChanged(oldState, newState)) {
            WorldCircuitManager.refreshConnections(level, this);
        }
    }

    private static boolean hasFacingChanged(BlockState oldState, BlockState newState) {
        if (oldState.hasProperty(SwitchBlock.FACING) && newState.hasProperty(SwitchBlock.FACING)) {
            return oldState.getValue(SwitchBlock.FACING) != newState.getValue(SwitchBlock.FACING);
        }
        if (oldState.hasProperty(FuelGeneratorBlock.FACING) && newState.hasProperty(FuelGeneratorBlock.FACING)) {
            return oldState.getValue(FuelGeneratorBlock.FACING) != newState.getValue(FuelGeneratorBlock.FACING);
        }
        if (oldState.hasProperty(TestTransformerBlock.FACING) && newState.hasProperty(TestTransformerBlock.FACING)) {
            return oldState.getValue(TestTransformerBlock.FACING) != newState.getValue(TestTransformerBlock.FACING);
        }
        return false;
    }

    @Override
    public @NotNull ModelData getModelData() {
        if (level != null && getBlockState().getBlock() instanceof CopperCableBlock) {
            return ModelData.builder()
                    .with(CopperCableVisualState.MODEL_PROPERTY,
                            CopperCableVisualState.compute(level, worldPosition, getBlockState()))
                    .build();
        }
        return super.getModelData();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.register(level, this);
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.unregister(level, this);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.unregister(level, this);
        }
        super.onChunkUnloaded();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_VOLTAGE, voltage);
        tag.putDouble(TAG_CURRENT, current);
        tag.putDouble(TAG_POWER, power);
        tag.putDouble(TAG_TEMPERATURE, temperature);
        tag.putDouble(TAG_CONFIGURED_VOLTAGE, configuredVoltage);
        tag.putDouble(TAG_LAMP_LIFE, lampLife);
        tag.putDouble(TAG_TRANSFORMER_RATIO, transformerRatio);
        tag.putDouble(TAG_SECONDARY_VOLTAGE, secondaryVoltage);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_VOLTAGE)) {
            this.voltage = tag.getDouble(TAG_VOLTAGE);
            if (primaryLoad != null && getNodeKind() == ElnNodeKind.TEST_CAPACITOR) {
                primaryLoad.setVoltage(this.voltage);
            }
        }
        if (tag.contains(TAG_CURRENT)) {
            this.current = tag.getDouble(TAG_CURRENT);
        }
        if (tag.contains(TAG_POWER)) {
            this.power = tag.getDouble(TAG_POWER);
        }
        if (tag.contains(TAG_TEMPERATURE)) {
            this.temperature = tag.getDouble(TAG_TEMPERATURE);
            if (thermalLoad != null) {
                thermalLoad.temperatureCelsius = this.temperature - PhysicalConstant.ambientTemperatureCelsius;
            }
        }
        if (tag.contains(TAG_CONFIGURED_VOLTAGE)) {
            this.configuredVoltage = Math.max(0.0, Math.min(1000.0, tag.getDouble(TAG_CONFIGURED_VOLTAGE)));
        }
        if (tag.contains(TAG_LAMP_LIFE)) {
            this.lampLife = Math.max(0.0, Math.min(1.0, tag.getDouble(TAG_LAMP_LIFE)));
        }
        if (tag.contains(TAG_TRANSFORMER_RATIO)) {
            this.transformerRatio = tag.getDouble(TAG_TRANSFORMER_RATIO) > 1.0 ? 4.0 : 0.25;
            if (transformer != null) {
                transformer.setRatio(this.transformerRatio);
            }
        }
        if (tag.contains(TAG_SECONDARY_VOLTAGE)) {
            this.secondaryVoltage = tag.getDouble(TAG_SECONDARY_VOLTAGE);
        }
    }
}
