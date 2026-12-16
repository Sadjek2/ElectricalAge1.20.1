package mods.eln.advanced;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;

import java.util.function.DoubleSupplier;

/**
 * Pure Java 17 simulation core for Floodlights and Festive decorative lights.
 */
public class FloodlightCore {
    public static final double PORT_SERIES_RESISTANCE_OHM = 0.0125;

    public enum LightSpec {
        BASIC_FLOODLIGHT("basic_floodlight", 50.0, 100.0, 15),
        MOTORIZED_FLOODLIGHT("motorized_floodlight", 200.0, 250.0, 15),
        CHRISTMAS_TREE("christmas_tree", 50.0, 25.0, 14),
        HOLIDAY_CANDLE("holiday_candle", 50.0, 10.0, 12),
        STRING_LIGHTS("string_lights", 50.0, 15.0, 13);

        private final String id;
        private final double nominalVoltageV;
        private final double nominalPowerW;
        private final int maxLightLevel;

        LightSpec(String id, double nominalVoltageV, double nominalPowerW, int maxLightLevel) {
            this.id = id;
            this.nominalVoltageV = nominalVoltageV;
            this.nominalPowerW = nominalPowerW;
            this.maxLightLevel = maxLightLevel;
        }

        public String id() {
            return id;
        }

        public double nominalVoltageV() {
            return nominalVoltageV;
        }

        public double nominalPowerW() {
            return nominalPowerW;
        }

        public double resistanceOhm() {
            return (nominalVoltageV * nominalVoltageV) / nominalPowerW;
        }

        public int maxLightLevel() {
            return maxLightLevel;
        }
    }

    private final LightSpec spec;
    private final ElectricalLoad portLoad = new ElectricalLoad();
    private final Resistor lampResistor;
    private final Resistor portPullDown;
    private final VoltageWatchdog voltageWatchdog;
    private final IProcess slowProcess = this::stepSlow;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public FloodlightCore(LightSpec spec) {
        this(spec, null);
    }

    public FloodlightCore(LightSpec spec, DoubleSupplier watchdogRandomSupplier) {
        this.spec = spec;
        this.portLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        this.lampResistor = new Resistor(portLoad, null).setResistance(spec.resistanceOhm());
        this.portPullDown = new Resistor(portLoad, null).pullDown();
        this.voltageWatchdog = watchdogRandomSupplier != null
                ? new VoltageWatchdog(portLoad::getVoltage, watchdogRandomSupplier)
                : new VoltageWatchdog(portLoad::getVoltage);
        this.voltageWatchdog.setNominalVoltage(spec.nominalVoltageV());
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        attachedSimulator = simulator;
        simulator.addElectricalLoad(portLoad);
        simulator.addElectricalComponent(lampResistor);
        simulator.addElectricalComponent(portPullDown);
        simulator.addSlowProcess(slowProcess);
    }

    public void detachFromSimulator(Simulator simulator) {
        if (simulator == null) {
            return;
        }
        simulator.removeSlowProcess(slowProcess);
        simulator.removeElectricalComponent(portPullDown);
        simulator.removeElectricalComponent(lampResistor);
        simulator.removeElectricalLoad(portLoad);
        if (attachedSimulator == simulator) {
            attachedSimulator = null;
        }
    }

    private void stepSlow(double dtTick) {
        if (destroyed || dtTick <= 0.0) {
            return;
        }
        if (voltageWatchdog.process(dtTick)) {
            destroyed = true;
            lampResistor.highImpedance();
            if (destructible != null && attachedSimulator != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    public boolean isLit() {
        if (destroyed) {
            return false;
        }
        double v = portLoad.getVoltage();
        return Double.isFinite(v) && Math.abs(v) >= spec.nominalVoltageV() * 0.4;
    }

    public LightSpec getSpec() {
        return spec;
    }

    public ElectricalLoad getPortLoad() {
        return portLoad;
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public void setDestructible(IDestructible destructible) {
        this.destructible = destructible;
    }
}
