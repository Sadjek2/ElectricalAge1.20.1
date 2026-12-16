package mods.eln.sim;

import mods.eln.sim.destruct.DestructionQueue;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.RootSystem;
import mods.eln.sim.mna.component.Component;
import mods.eln.sim.mna.state.State;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java 17 multi-rate electrical & thermal simulation orchestrator.
 * <p>
 * Drives {@link RootSystem} MNA sub-steps ({@code electricalPeriod}), fast/slow
 * {@link ThermalLoad} networks ({@code thermalPeriod} and {@code 0.05s}),
 * {@link IProcess} callbacks, and batched end-of-tick destruction via {@link DestructionQueue}.
 * Ported from {@code mods.eln.sim.Simulator} in ElectricalAge 1.7.10 without Forge tick coupling.
 */
public class Simulator {
    public RootSystem mna;

    private final ArrayList<IProcess> slowProcessList = new ArrayList<>();
    private final List<IProcess> slowPreProcessList = new ArrayList<>();
    private final List<IProcess> slowPostProcessList = new ArrayList<>();
    private final ArrayList<IProcess> electricalProcessList = new ArrayList<>();
    private final ArrayList<IProcess> thermalFastProcessList = new ArrayList<>();
    private final ArrayList<IProcess> thermalSlowProcessList = new ArrayList<>();
    private final ArrayList<ThermalConnection> thermalFastConnectionList = new ArrayList<>();
    private final ArrayList<ThermalConnection> thermalSlowConnectionList = new ArrayList<>();
    private final ArrayList<ThermalLoad> thermalFastLoadList = new ArrayList<>();
    private final ArrayList<ThermalLoad> thermalSlowLoadList = new ArrayList<>();
    private final DestructionQueue destructionQueue = new DestructionQueue();

    private boolean run = false;
    public final double electricalPeriod;
    public final double thermalPeriod;
    public final double callPeriod;
    private final int electricalInterSystemOverSampling;

    private double timeout = 0.0;
    private double electricalTimeout = 0.0;
    private double thermalTimeout = 0.0;

    public Simulator(
            double callPeriod,
            double electricalPeriod,
            int electricalInterSystemOverSampling,
            double thermalPeriod
    ) {
        this.callPeriod = callPeriod;
        this.electricalPeriod = electricalPeriod;
        this.electricalInterSystemOverSampling = electricalInterSystemOverSampling;
        this.thermalPeriod = thermalPeriod;
        this.mna = new RootSystem(electricalPeriod, electricalInterSystemOverSampling);
    }

    public void init() {
        clearLists();
        mna = new RootSystem(electricalPeriod, electricalInterSystemOverSampling);
        timeout = 0.0;
        electricalTimeout = 0.0;
        thermalTimeout = 0.0;
        run = true;
    }

    public void stop() {
        clearLists();
        mna = null;
        run = false;
    }

    private void clearLists() {
        slowProcessList.clear();
        slowPreProcessList.clear();
        slowPostProcessList.clear();
        electricalProcessList.clear();
        thermalFastProcessList.clear();
        thermalSlowProcessList.clear();
        thermalFastConnectionList.clear();
        thermalFastLoadList.clear();
        thermalSlowConnectionList.clear();
        thermalSlowLoadList.clear();
    }

    public boolean isRunning() {
        return run;
    }

    public ArrayList<IProcess> getElectricalProcessList() {
        return electricalProcessList;
    }

    public double getMinimalThermalC(double rs, double rp) {
        return thermalPeriod * 3.0 / (1.0 / (1.0 / rp + 1.0 / rs));
    }

    public boolean checkThermalLoad(double thermalRs, double thermalRp, double thermalC) {
        if (thermalC < getMinimalThermalC(thermalRs, thermalRp)) {
            throw new IllegalStateException("Thermal load outside safe limits.");
        }
        return true;
    }

    public void addElectricalComponent(Component c) {
        if (c != null && mna != null) {
            mna.addComponent(c);
        }
    }

    public void removeElectricalComponent(Component c) {
        if (c != null && mna != null) {
            mna.removeComponent(c);
        }
    }

    public void addElectricalLoad(State load) {
        if (load != null && mna != null) {
            mna.addState(load);
        }
    }

    public void removeElectricalLoad(State load) {
        if (load != null && mna != null) {
            mna.removeState(load);
        }
    }

    public boolean isRegistered(ElectricalLoad load) {
        return mna != null && mna.isRegistered(load);
    }

    public void addThermalConnection(ThermalConnection connection) {
        if (connection == null) {
            return;
        }
        if (connection.L1.isSlow() == connection.L2.isSlow()) {
            if (connection.L1.isSlow()) {
                thermalSlowConnectionList.add(connection);
            } else {
                thermalFastConnectionList.add(connection);
            }
        } else {
            throw new IllegalArgumentException("Cannot connect slow and fast ThermalLoad directly");
        }
    }

    public void removeThermalConnection(ThermalConnection connection) {
        if (connection != null) {
            thermalSlowConnectionList.remove(connection);
            thermalFastConnectionList.remove(connection);
        }
    }

    public void addThermalLoad(ThermalLoad load) {
        if (load != null) {
            if (load.isSlow()) {
                thermalSlowLoadList.add(load);
            } else {
                thermalFastLoadList.add(load);
            }
        }
    }

    public void removeThermalLoad(ThermalLoad load) {
        if (load != null) {
            thermalSlowLoadList.remove(load);
            thermalFastLoadList.remove(load);
        }
    }

    public void addSlowProcess(IProcess process) {
        if (process != null) {
            slowProcessList.add(process);
        }
    }

    public void removeSlowProcess(IProcess process) {
        if (process != null) {
            slowProcessList.remove(process);
        }
    }

    public void addSlowPreProcess(IProcess process) {
        if (process != null) {
            slowPreProcessList.add(process);
        }
    }

    public void removeSlowPreProcess(IProcess process) {
        if (process != null) {
            slowPreProcessList.remove(process);
        }
    }

    public void addSlowPostProcess(IProcess process) {
        if (process != null) {
            slowPostProcessList.add(process);
        }
    }

    public void removeSlowPostProcess(IProcess process) {
        if (process != null) {
            slowPostProcessList.remove(process);
        }
    }

    public void addElectricalProcess(IProcess process) {
        if (process != null) {
            electricalProcessList.add(process);
        }
    }

    public void removeElectricalProcess(IProcess process) {
        if (process != null) {
            electricalProcessList.remove(process);
        }
    }

    public void addThermalFastProcess(IProcess process) {
        if (process != null) {
            thermalFastProcessList.add(process);
        }
    }

    public void removeThermalFastProcess(IProcess process) {
        if (process != null) {
            thermalFastProcessList.remove(process);
        }
    }

    public void addThermalSlowProcess(IProcess process) {
        if (process != null) {
            thermalSlowProcessList.add(process);
        }
    }

    public void removeThermalSlowProcess(IProcess process) {
        if (process != null) {
            thermalSlowProcessList.remove(process);
        }
    }

    public void addToDestructableSet(IDestructible d) {
        destructionQueue.enqueue(d);
    }

    /**
     * Advances the simulation by one {@code callPeriod} (typically 0.05s = 1 Minecraft tick).
     */
    public void step() {
        if (mna == null) {
            return;
        }

        for (IProcess process : slowPreProcessList.toArray(new IProcess[0])) {
            process.process(callPeriod);
        }

        timeout += callPeriod;

        while (timeout > 0.0) {
            if (timeout < electricalTimeout && timeout < thermalTimeout) {
                thermalTimeout -= timeout;
                electricalTimeout -= timeout;
                timeout = 0.0;
                break;
            }

            double dt;
            if (electricalTimeout <= thermalTimeout) {
                dt = electricalTimeout;
                electricalTimeout += electricalPeriod;

                mna.step();
                for (IProcess p : electricalProcessList) {
                    p.process(electricalPeriod);
                }
            } else {
                dt = thermalTimeout;
                thermalTimeout += thermalPeriod;

                thermalStep(thermalPeriod, thermalFastConnectionList, thermalFastProcessList, thermalFastLoadList);
            }
            thermalTimeout -= dt;
            electricalTimeout -= dt;
            timeout -= dt;
        }

        thermalStep(callPeriod, thermalSlowConnectionList, thermalSlowProcessList, thermalSlowLoadList);

        for (IProcess process : slowProcessList.toArray(new IProcess[0])) {
            process.process(callPeriod);
        }

        destructionQueue.flush();

        for (IProcess process : slowPostProcessList.toArray(new IProcess[0])) {
            process.process(callPeriod);
        }
    }

    private static void thermalStep(
            double dt,
            Iterable<ThermalConnection> connectionList,
            Iterable<IProcess> processList,
            Iterable<ThermalLoad> loadList
    ) {
        for (ThermalConnection c : connectionList) {
            double i = (c.L2.temperatureCelsius - c.L1.temperatureCelsius) / (c.L2.Rs + c.L1.Rs);
            c.L1.PcTemp += i;
            c.L2.PcTemp -= i;
            c.L1.PrsTemp += Math.abs(i);
            c.L2.PrsTemp += Math.abs(i);
        }
        if (processList != null) {
            for (IProcess process : processList) {
                process.process(dt);
            }
        }
        for (ThermalLoad load : loadList) {
            load.PcTemp -= load.temperatureCelsius / load.Rp;
            load.temperatureCelsius += load.PcTemp * dt / load.heatCapacity;

            load.Pc = load.PcTemp;
            load.Prs = load.PrsTemp;
            load.Psp = load.PspTemp;
            load.PcTemp = 0.0;
            load.PrsTemp = 0.0;
            load.PspTemp = 0.0;
        }
    }
}
