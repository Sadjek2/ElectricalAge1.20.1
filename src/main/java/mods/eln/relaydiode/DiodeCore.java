package mods.eln.relaydiode;

import mods.eln.sim.DiodeProcess;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.ThermalLoadInitializer;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.ResistorSwitch;

/**
 * Pure-Java 17 simulation core for {@link DiodeBlockEntity}, enabling deterministic unit testing
 * without Minecraft world dependencies.
 */
public class DiodeCore {
    private final DiodeTier tier;
    private final ThermalLoadInitializer.ThermalParams thermalParams;

    private ElectricalLoad anodeLoad;
    private ElectricalLoad cathodeLoad;
    private ResistorSwitch resistorSwitch;
    private Resistor pullDownAnode;
    private Resistor pullDownCathode;
    private ThermalLoad thermalLoad;
    private DiodeProcess diodeProcess;
    private DiodeHeatThermalLoad heaterProcess;
    private ThermalWatchdog thermalWatchdog;

    private double temperatureC = PhysicalConstant.ambientTemperatureCelsius;
    private double anodeVoltage = 0.0;
    private double cathodeVoltage = 0.0;
    private double current = 0.0;
    private boolean conducting = false;

    public DiodeCore(DiodeTier tier) {
        this.tier = tier;
        this.thermalParams = tier.thermalParams();
    }

    public void attachToSimulator(Simulator sim, IDestructible destructible) {
        anodeLoad = new ElectricalLoad();
        anodeLoad.setSerialResistance(tier.portSeriesResistance);
        anodeLoad.setVoltage(anodeVoltage);

        cathodeLoad = new ElectricalLoad();
        cathodeLoad.setSerialResistance(tier.portSeriesResistance);
        cathodeLoad.setVoltage(cathodeVoltage);

        resistorSwitch = new ResistorSwitch("diodeSwitch", anodeLoad, cathodeLoad);
        resistorSwitch.setResistance(tier.onResistance);
        resistorSwitch.setState(conducting);

        pullDownAnode = new Resistor(anodeLoad, null).pullDown();
        pullDownCathode = new Resistor(cathodeLoad, null).pullDown();

        double relTemp = temperatureC - PhysicalConstant.ambientTemperatureCelsius;
        thermalLoad = new ThermalLoad(
                relTemp,
                1.0 / thermalParams.coolingFactor(),
                1.0 / thermalParams.thermalConductance(),
                thermalParams.thermalMass()
        );
        thermalLoad.setAsSlow();

        diodeProcess = new DiodeProcess(resistorSwitch);
        heaterProcess = new DiodeHeatThermalLoad(resistorSwitch, thermalLoad);

        double timeoutReset = Math.max(1.0, thermalParams.maxTemperatureC() - PhysicalConstant.ambientTemperatureCelsius);
        thermalWatchdog = new ThermalWatchdog(this::getTemperatureC)
                .setTemperatureLimits(thermalParams.maxTemperatureC(), PhysicalConstant.minTemperatureCelsius, timeoutReset);
        thermalWatchdog.setDestroys(destructible);

        sim.addElectricalLoad(anodeLoad);
        sim.addElectricalLoad(cathodeLoad);
        sim.addElectricalComponent(resistorSwitch);
        sim.addElectricalComponent(pullDownAnode);
        sim.addElectricalComponent(pullDownCathode);
        sim.addThermalLoad(thermalLoad);
        sim.addElectricalProcess(diodeProcess);
        sim.addThermalSlowProcess(heaterProcess);
    }

    public void detachFromSimulator(Simulator sim) {
        if (diodeProcess != null) {
            sim.removeElectricalProcess(diodeProcess);
        }
        if (heaterProcess != null) {
            sim.removeThermalSlowProcess(heaterProcess);
        }
        if (resistorSwitch != null) {
            sim.removeElectricalComponent(resistorSwitch);
        }
        if (pullDownAnode != null) {
            sim.removeElectricalComponent(pullDownAnode);
        }
        if (pullDownCathode != null) {
            sim.removeElectricalComponent(pullDownCathode);
        }
        if (anodeLoad != null) {
            sim.removeElectricalLoad(anodeLoad);
        }
        if (cathodeLoad != null) {
            sim.removeElectricalLoad(cathodeLoad);
        }
        if (thermalLoad != null) {
            sim.removeThermalLoad(thermalLoad);
        }
        diodeProcess = null;
        heaterProcess = null;
        resistorSwitch = null;
        pullDownAnode = null;
        pullDownCathode = null;
        anodeLoad = null;
        cathodeLoad = null;
        thermalLoad = null;
        thermalWatchdog = null;
    }

    public void postSimulatorStep(double dtSeconds) {
        if (anodeLoad != null) {
            anodeVoltage = anodeLoad.getVoltage();
            current = anodeLoad.getCurrent();
        }
        if (cathodeLoad != null) {
            cathodeVoltage = cathodeLoad.getVoltage();
        }
        if (resistorSwitch != null) {
            conducting = resistorSwitch.getState();
        }
        if (thermalLoad != null) {
            temperatureC = PhysicalConstant.ambientTemperatureCelsius + thermalLoad.getTemperature();
        }
        if (thermalWatchdog != null) {
            thermalWatchdog.process(dtSeconds);
        }
    }

    public DiodeTier getTier() {
        return tier;
    }

    public ElectricalLoad getAnodeLoad() {
        return anodeLoad;
    }

    public ElectricalLoad getCathodeLoad() {
        return cathodeLoad;
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public ResistorSwitch getResistorSwitch() {
        return resistorSwitch;
    }

    public ThermalWatchdog getThermalWatchdog() {
        return thermalWatchdog;
    }

    public double getTemperatureC() {
        return temperatureC;
    }

    public void setTemperatureC(double temperatureC) {
        this.temperatureC = temperatureC;
        if (thermalLoad != null) {
            thermalLoad.temperatureCelsius = temperatureC - PhysicalConstant.ambientTemperatureCelsius;
        }
    }

    public double getAnodeVoltage() {
        return anodeVoltage;
    }

    public void setAnodeVoltage(double anodeVoltage) {
        this.anodeVoltage = anodeVoltage;
        if (anodeLoad != null) {
            anodeLoad.setVoltage(anodeVoltage);
        }
    }

    public double getCathodeVoltage() {
        return cathodeVoltage;
    }

    public void setCathodeVoltage(double cathodeVoltage) {
        this.cathodeVoltage = cathodeVoltage;
        if (cathodeLoad != null) {
            cathodeLoad.setVoltage(cathodeVoltage);
        }
    }

    public double getCurrent() {
        return current;
    }

    public boolean isConducting() {
        return conducting;
    }

    public void setConducting(boolean conducting) {
        this.conducting = conducting;
        if (resistorSwitch != null) {
            resistorSwitch.setState(conducting);
        }
    }
}
