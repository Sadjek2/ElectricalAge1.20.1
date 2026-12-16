package mods.eln.furnace;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.ThermalResistor;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.heater.ResistorHeatThermalLoad;
import mods.eln.sim.mna.component.ResistorSwitch;
import mods.eln.sim.mna.misc.MnaConst;
import java.util.function.BooleanSupplier;
import org.jetbrains.annotations.Nullable;

/**
 * Pure-Java 17 simulation logic for the ElectricalAge Electrical Furnace.
 * <p>
 * Faithfully reproduces 1.7.10 {@code ElectricalFurnaceDescriptor}, {@code ElectricalFurnaceElement},
 * {@code ElectricalFurnaceProcess}, and {@code RegulatorThermalLoadToElectricalResistor} without any
 * Minecraft API dependencies.
 */
public class ElectricalFurnaceLogic {
    public static final double PORT_SERIAL_RESISTANCE = 0.0125;
    public static final double THERMAL_C = 40.0;
    public static final double ENERGY_NEEDED_PER_SMELT = 1000.0;
    public static final double MAX_TARGET_TEMP_REL = 800.0;
    public static final double MIN_RP = 0.1;
    public static final double REGULATOR_WORKING_POINT = 500.0;
    public static final double ANALOG_P = 10.0;
    public static final double ANALOG_I = 0.1;
    public static final double ANALOG_D = 0.1;

    private static final double[] PF_T_POINTS = {
            0.0, 20.0, 40.0, 80.0, 160.0, 240.0, 360.0, 540.0, 756.0, 1058.4, 1481.76
    };

    private static final double[] THERMAL_PLOST_POINTS = buildThermalPlostPoints();

    public static final FunctionTable PF_T = new FunctionTable(PF_T_POINTS, 800.0, 0.0, 100_000.0);
    public static final FunctionTable THERMAL_PLOST_F_T = new FunctionTable(THERMAL_PLOST_POINTS, 800.0, 0.001, 10_000_000.0);

    private static double[] buildThermalPlostPoints() {
        double[] points = new double[PF_T_POINTS.length];
        for (int idx = 0; idx < points.length; idx++) {
            double ratio = (idx + 1.0) / points.length;
            points[idx] = PF_T_POINTS[idx] * (ratio * ratio) * 2.0;
        }
        return points;
    }

    private final ElectricalLoad electricalLoad = new ElectricalLoad();
    private final ResistorSwitch heatingCorpResistor = new ResistorSwitch("heatResistor", electricalLoad, null);
    private final ThermalLoad thermalLoad = new ThermalLoad();
    private final ThermalResistor smeltResistor = new ThermalResistor(thermalLoad, ThermalLoad.externalLoad);
    private final ResistorHeatThermalLoad heatingCorpHeatProcess = new ResistorHeatThermalLoad(heatingCorpResistor, thermalLoad);
    private final IProcess regulatorProcess = this::stepRegulator;

    private final VoltageWatchdog voltageWatchdog;

    private HeatingElementSpec heatingElement = null;
    private RegulatorSpec regulatorSpec = RegulatorSpec.NONE;
    private double minimumResistance = MnaConst.highImpedance;
    private double conductionFactor = 1.0;

    private boolean powerOn = false;
    private boolean autoShutDown = true;

    // Regulator state (temperatures relative to ambient 20 °C)
    private double targetTemperatureRel = 0.0;
    private double onOffHysteresisDiv2 = 0.0;
    private double pidP = 0.0;
    private double pidI = 0.0;
    private double pidD = 0.0;
    private double hitLast = 0.0;
    private double errorIntegrated = 0.0;
    private boolean regulatorBoot = true;

    // Smelt state
    private boolean smeltInProcess = false;
    private double energyCounter = 0.0;

    public ElectricalFurnaceLogic() {
        electricalLoad.setSerialResistance(PORT_SERIAL_RESISTANCE);
        thermalLoad.set(Double.POSITIVE_INFINITY, MIN_RP, THERMAL_C);
        refreshThermalRp();
        smeltResistor.highImpedance();
        heatingCorpResistor.setState(false);
        heatingCorpResistor.setResistance(MnaConst.highImpedance);

        this.voltageWatchdog = new VoltageWatchdog(electricalLoad::getVoltage)
                .setNominalVoltage(100_000.0);
    }

    public void attachToSimulator(Simulator sim) {
        sim.addElectricalLoad(electricalLoad);
        sim.addElectricalComponent(heatingCorpResistor);
        sim.addThermalLoad(thermalLoad);
        sim.addThermalFastProcess(smeltResistor);
        sim.addThermalFastProcess(heatingCorpHeatProcess);
        sim.addThermalFastProcess(regulatorProcess);
    }

    public void detachFromSimulator(Simulator sim) {
        sim.removeThermalFastProcess(regulatorProcess);
        sim.removeThermalFastProcess(heatingCorpHeatProcess);
        sim.removeThermalFastProcess(smeltResistor);
        sim.removeThermalLoad(thermalLoad);
        sim.removeElectricalComponent(heatingCorpResistor);
        sim.removeElectricalLoad(electricalLoad);
    }

    public void setDestructionTarget(@Nullable IDestructible target) {
        voltageWatchdog.setDestroys(target);
    }

    public void setHeatingElement(@Nullable HeatingElementSpec spec) {
        this.heatingElement = spec;
        if (spec == null) {
            this.minimumResistance = MnaConst.highImpedance;
            this.voltageWatchdog.setNominalVoltage(100_000.0);
        } else {
            this.minimumResistance = spec.resistance;
            this.voltageWatchdog.setNominalVoltage(spec.nominalVoltage);
        }
        applyRegulatorCommand(regulatorSpec.type == RegulatorSpec.Type.NONE ? 1.0 : 0.0);
    }

    @Nullable
    public HeatingElementSpec getHeatingElement() {
        return heatingElement;
    }

    public void setThermalConductionFactor(double conductionFactor) {
        this.conductionFactor = Math.max(0.05, conductionFactor);
    }

    public double getThermalConductionFactor() {
        return conductionFactor;
    }

    public void setRegulator(@Nullable RegulatorSpec spec) {
        RegulatorSpec next = spec == null ? RegulatorSpec.NONE : spec;
        switch (next.type) {
            case NONE -> {
                this.regulatorSpec = RegulatorSpec.NONE;
                applyRegulatorCommand(1.0);
            }
            case ON_OFF -> {
                this.regulatorSpec = next;
                this.onOffHysteresisDiv2 = next.hysteresis * REGULATOR_WORKING_POINT / 2.0;
                this.regulatorBoot = false;
                applyRegulatorCommand(0.0);
            }
            case ANALOG -> {
                double p = ANALOG_P / REGULATOR_WORKING_POINT;
                double i = ANALOG_I / REGULATOR_WORKING_POINT;
                double d = ANALOG_D / REGULATOR_WORKING_POINT;
                if (!regulatorBoot && (this.pidP != p || this.pidI != i || this.pidD != d
                        || this.regulatorSpec.type != RegulatorSpec.Type.ANALOG)) {
                    this.errorIntegrated = 0.0;
                    this.hitLast = thermalLoad.temperatureCelsius;
                }
                this.pidP = p;
                this.pidI = i;
                this.pidD = d;
                this.regulatorSpec = RegulatorSpec.ANALOG;
                this.regulatorBoot = false;
            }
        }
    }

    public RegulatorSpec getRegulatorSpec() {
        return regulatorSpec;
    }

    public void setPowerOn(boolean powerOn) {
        this.powerOn = powerOn;
        heatingCorpResistor.setState(powerOn);
    }

    public boolean isPowerOn() {
        return powerOn;
    }

    public void setAutoShutDown(boolean autoShutDown) {
        this.autoShutDown = autoShutDown;
    }

    public boolean isAutoShutDown() {
        return autoShutDown;
    }

    public void setTargetTemperatureRel(double targetTempRel) {
        this.targetTemperatureRel = Math.max(0.0, Math.min(MAX_TARGET_TEMP_REL, targetTempRel));
    }

    public double getTargetTemperatureRel() {
        return targetTemperatureRel;
    }

    public void setTemperatureRel(double tempRel) {
        thermalLoad.temperatureCelsius = tempRel;
        this.hitLast = tempRel;
        refreshThermalRp();
    }

    public double getTemperatureRel() {
        return thermalLoad.temperatureCelsius;
    }

    public double getTemperatureAbs() {
        return thermalLoad.temperatureCelsius + PhysicalConstant.ambientTemperatureCelsius;
    }

    public double getErrorIntegrated() {
        return errorIntegrated;
    }

    public void setErrorIntegrated(double errorIntegrated) {
        this.errorIntegrated = Double.isNaN(errorIntegrated) ? 0.0 : errorIntegrated;
    }

    public double getEnergyCounter() {
        return energyCounter;
    }

    public void setEnergyCounter(double energyCounter) {
        this.energyCounter = Math.max(0.0, energyCounter);
    }

    public boolean isSmeltInProcess() {
        return smeltInProcess;
    }

    public void setSmeltInProcess(boolean smeltInProcess) {
        this.smeltInProcess = smeltInProcess;
    }

    public void resetSmeltProgress() {
        this.energyCounter = 0.0;
        this.smeltInProcess = false;
    }

    public double getSmeltProgress() {
        if (!smeltInProcess) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, energyCounter / ENERGY_NEEDED_PER_SMELT));
    }

    public double getSmeltProgressPerSecond() {
        if (!smeltInProcess) {
            return 0.0;
        }
        return (smeltResistor.getPower() + 0.1) / ENERGY_NEEDED_PER_SMELT;
    }

    public double getHeaterPower() {
        return heatingCorpResistor.getPower();
    }

    public boolean isHeating() {
        return getHeaterPower() > 5.0;
    }

    public double getVoltage() {
        return electricalLoad.getVoltage();
    }

    public double getCurrent() {
        return electricalLoad.getCurrent();
    }

    public ElectricalLoad getElectricalLoad() {
        return electricalLoad;
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public ResistorSwitch getHeatingCorpResistor() {
        return heatingCorpResistor;
    }

    public ThermalResistor getSmeltResistor() {
        return smeltResistor;
    }

    public VoltageWatchdog getVoltageWatchdog() {
        return voltageWatchdog;
    }

    /**
     * Synchronizes electrical switch state before {@link Simulator#step()}.
     */
    public void preSimulatorStep() {
        heatingCorpResistor.setState(powerOn);
    }

    /**
     * Slow tick (0.05 s) matching 1.7.10 {@code ElectricalFurnaceProcess.process(time)} and watchdogs.
     *
     * @param onSmeltComplete called when an item finishes smelting; returns {@code true} if another item can still be smelted.
     */
    public void tickSlow(double dtSeconds, boolean canSmelt, boolean inputChanged, @Nullable BooleanSupplier onSmeltComplete) {
        refreshThermalRp();

        if (inputChanged || !canSmelt || !smeltInProcess) {
            initSmelt(canSmelt);
        }

        if (smeltInProcess) {
            energyCounter += smeltResistor.getPower() * dtSeconds;
            if (energyCounter > ENERGY_NEEDED_PER_SMELT) {
                energyCounter -= ENERGY_NEEDED_PER_SMELT;
                boolean canContinue = onSmeltComplete == null ? canSmelt : onSmeltComplete.getAsBoolean();
                if (!canContinue) {
                    initSmelt(false);
                }
            }
        }

        updateSmeltResistor();

        if (autoShutDown) {
            setPowerOn(smeltInProcess);
        }

        voltageWatchdog.process(dtSeconds);
    }

    private void initSmelt(boolean canSmelt) {
        if (!canSmelt) {
            smeltInProcess = false;
            energyCounter = 0.0;
        } else {
            smeltInProcess = true;
            energyCounter = 0.0;
        }
    }

    public void refreshThermalRp() {
        double lost = THERMAL_PLOST_F_T.getValue(thermalLoad.temperatureCelsius);
        double rp = (thermalLoad.temperatureCelsius / lost) / conductionFactor;
        if (rp < MIN_RP || Double.isNaN(rp)) {
            rp = MIN_RP;
        }
        thermalLoad.setRp(rp);
    }

    private void updateSmeltResistor() {
        if (!smeltInProcess) {
            smeltResistor.highImpedance();
        } else {
            double temp = Math.abs(thermalLoad.temperatureCelsius) + 1.0;
            double power = PF_T.getValue(temp);
            if (power <= 1e-9) {
                smeltResistor.highImpedance();
            } else {
                smeltResistor.setThermalResistance(temp / power);
            }
        }
    }

    private void stepRegulator(double dtSeconds) {
        double hit = thermalLoad.temperatureCelsius;
        switch (regulatorSpec.type) {
            case NONE -> applyRegulatorCommand(1.0);
            case ON_OFF -> {
                if (hit > targetTemperatureRel + onOffHysteresisDiv2) {
                    applyRegulatorCommand(0.0);
                } else if (hit < targetTemperatureRel - onOffHysteresisDiv2) {
                    applyRegulatorCommand(1.0);
                }
            }
            case ANALOG -> {
                double error = targetTemperatureRel - hit;
                double fP = error * pidP;
                double cmd = fP - (hit - hitLast) * pidD * dtSeconds;

                errorIntegrated += error * dtSeconds * pidI;
                if (errorIntegrated > 1.0 - fP) {
                    errorIntegrated = 1.0 - fP;
                    if (errorIntegrated < 0.0) {
                        errorIntegrated = 0.0;
                    }
                } else if (errorIntegrated < (-1.0 + fP)) {
                    errorIntegrated = -1.0 + fP;
                    if (errorIntegrated > 0.0) {
                        errorIntegrated = 0.0;
                    }
                }

                cmd += errorIntegrated;
                if (cmd > 1.0) {
                    applyRegulatorCommand(1.0);
                } else if (cmd < -1.0) {
                    applyRegulatorCommand(-1.0);
                } else {
                    applyRegulatorCommand(cmd);
                }
                hitLast = hit;
            }
        }
    }

    private void applyRegulatorCommand(double cmd) {
        if (minimumResistance >= MnaConst.highImpedance * 0.5 || cmd <= 0.001) {
            heatingCorpResistor.setResistance(MnaConst.highImpedance);
        } else if (cmd >= 1.0) {
            heatingCorpResistor.setResistance(minimumResistance);
        } else {
            heatingCorpResistor.setResistance(minimumResistance / cmd);
        }
    }
}
