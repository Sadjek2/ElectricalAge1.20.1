package mods.eln.cable;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.transformer.TransformerCore;
import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Independent QA tests for {@link HvCableTier}, {@link HvCableCore}, and packaging isolation.
 */
class HvCableIndependentTest {
    private static final double DT = 0.05;

    private static Simulator newSim(double electricalPeriod, int overSampling) {
        Simulator sim = new Simulator(DT, electricalPeriod, overSampling, 0.0025);
        sim.init();
        return sim;
    }

    private static double runSingleCableHeating(HvCableTier tier, Simulator sim, int ticks) {
        HvCableCore cable = new HvCableCore(tier, () -> 1.0);
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.01);
        ElectricalLoad dstLoad = new ElectricalLoad();
        dstLoad.setSerialResistance(0.01);

        // 10 A load current (safe below maximalCurrent = 24 A)
        double rLoad = tier.nominalVoltage() / 10.0;
        VoltageSource src = new VoltageSource("src", srcLoad, null).setVoltage(tier.nominalVoltage());
        Resistor dst = new Resistor(dstLoad, null).setResistance(rLoad);
        ElectricalConnection c1 = new ElectricalConnection(srcLoad, cable.getElectricalLoad());
        ElectricalConnection c2 = new ElectricalConnection(cable.getElectricalLoad(), dstLoad);

        sim.addElectricalLoad(srcLoad);
        sim.addElectricalLoad(dstLoad);
        sim.addElectricalComponent(src);
        sim.addElectricalComponent(dst);
        cable.attachToSimulator(sim);
        sim.addElectricalComponent(c1);
        sim.addElectricalComponent(c2);

        for (int i = 0; i < ticks; i++) {
            sim.step();
            cable.postSimulatorStep(DT);
        }
        assertFalse(cable.isDestroyed(), "Cable must not trip at 10 A for " + tier);
        return cable.getRelativeTemperatureCelsius();
    }

    @Test
    void heatingIsInvariantToOversamplingAndElectricalPeriod() {
        for (HvCableTier tier : HvCableTier.values()) {
            double tBase = runSingleCableHeating(tier, newSim(0.05, 1), 100);
            double tProd = runSingleCableHeating(tier, newSim(0.05, 50), 100);
            double tFast = runSingleCableHeating(tier, newSim(0.001, 50), 100);

            assertTrue(tBase > 0.1, "Expected measurable heating for " + tier);
            assertEquals(tBase, tProd, 1e-6,
                    "Heating must not scale with overSampling=50 for " + tier);
            assertEquals(tBase, tFast, 1e-6,
                    "Heating must be invariant to electricalPeriod=0.001 + overSampling=50 for " + tier);
        }
    }

    @Test
    void transformerAndFiveCableChainWithLineSimplificationTransfersPowerAccurately() {
        // Test 50V -> 200V, 200V -> 800V, 800V -> 3200V (all 1:4 step-up)
        double[] primaryVoltages = {50.0, 200.0, 800.0};
        HvCableTier[] tiers = {HvCableTier.MV_200V, HvCableTier.HV_800V, HvCableTier.VHV_3200V};

        for (int idx = 0; idx < tiers.length; idx++) {
            HvCableTier tier = tiers[idx];
            double vPrimary = primaryVoltages[idx];
            Simulator sim = newSim(0.05, 50);

            TransformerCore transformer = new TransformerCore(() -> 1.0);
            transformer.setRatio(TransformerCore.RatioPreset.STEP_UP_1_4.getRatio()); // 4x
            transformer.setPrimaryNominalVoltage(vPrimary * 1.25);
            transformer.setSecondaryNominalVoltage(tier.nominalVoltage() * 1.25);
            transformer.attachToSimulator(sim);

            ElectricalLoad srcLoad = new ElectricalLoad();
            srcLoad.setSerialResistance(0.01);
            VoltageSource src = new VoltageSource("src", srcLoad, null).setVoltage(vPrimary);
            sim.addElectricalLoad(srcLoad);
            sim.addElectricalComponent(src);
            sim.addElectricalComponent(new ElectricalConnection(srcLoad, transformer.getPrimaryPortLoad()));

            List<HvCableCore> chain = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                HvCableCore cable = new HvCableCore(tier, () -> 1.0);
                cable.attachToSimulator(sim);
                chain.add(cable);
            }

            sim.addElectricalComponent(new ElectricalConnection(
                    transformer.getSecondaryPortLoad(), chain.get(0).getElectricalLoad()));
            for (int i = 0; i < 4; i++) {
                sim.addElectricalComponent(new ElectricalConnection(
                        chain.get(i).getElectricalLoad(), chain.get(i + 1).getElectricalLoad()));
            }

            ElectricalLoad sinkLoad = new ElectricalLoad();
            sinkLoad.setSerialResistance(0.01);
            double rSink = tier.nominalVoltage() / 5.0; // ~5 A
            Resistor sink = new Resistor(sinkLoad, null).setResistance(rSink);
            sim.addElectricalLoad(sinkLoad);
            sim.addElectricalComponent(sink);
            sim.addElectricalComponent(new ElectricalConnection(chain.get(4).getElectricalLoad(), sinkLoad));

            for (int tick = 0; tick < 80; tick++) {
                sim.step();
                for (HvCableCore cable : chain) {
                    cable.postSimulatorStep(DT);
                }
            }

            assertFalse(transformer.isDestroyed(), "Transformer should survive for " + tier);
            double vStart = chain.get(0).getVoltage();
            double vEnd = chain.get(4).getVoltage();
            assertEquals(tier.nominalVoltage(), vStart, tier.nominalVoltage() * 0.05,
                    "Secondary voltage near nominal for " + tier);
            assertTrue(vStart > vEnd, "Voltage must drop along 5-cable chain for " + tier);

            // Middle cables (index 1..3) are simplified into Line; all 5 must report current and heat equally
            double temp0 = chain.get(0).getRelativeTemperatureCelsius();
            for (int i = 0; i < chain.size(); i++) {
                HvCableCore c = chain.get(i);
                assertFalse(c.isDestroyed(), "Cable " + i + " should survive for " + tier);
                assertTrue(c.getCurrent() > 4.0, "Line-simplified cable " + i + " must report current");
                assertEquals(temp0, c.getRelativeTemperatureCelsius(), 1e-4,
                        "All 5 cables in series chain must heat identically (index " + i + ")");
            }
        }
    }

    @Test
    void overvoltageAndSubzeroTemperatureTriggerWatchdogsOnce() {
        for (HvCableTier tier : HvCableTier.values()) {
            // Overvoltage > 1.3 * U_nom
            Simulator simV = newSim(0.05, 50);
            HvCableCore ovCable = new HvCableCore(tier, () -> 1.0);
            AtomicInteger ovDestructs = new AtomicInteger();
            ovCable.setDestructible(new IDestructible() {
                @Override
                public void destruct() {
                    ovDestructs.incrementAndGet();
                }

                @Override
                public String describe() {
                    return "ov-" + tier.registryName();
                }
            });

            ElectricalLoad srcLoad = new ElectricalLoad();
            srcLoad.setSerialResistance(0.01);
            VoltageSource overSource = new VoltageSource("ov", srcLoad, null)
                    .setVoltage(tier.nominalVoltage() * 2.0);
            simV.addElectricalLoad(srcLoad);
            simV.addElectricalComponent(overSource);
            ovCable.attachToSimulator(simV);
            simV.addElectricalComponent(new ElectricalConnection(srcLoad, ovCable.getElectricalLoad()));

            for (int i = 0; i < 60 && !ovCable.isDestroyed(); i++) {
                simV.step();
                ovCable.postSimulatorStep(DT);
            }
            // Flush one more step in case DestructionQueue runs on postSimulatorStep's next simulator.step()
            simV.step();
            ovCable.postSimulatorStep(DT);

            assertTrue(ovCable.isDestroyed(), "Overvoltage must destroy " + tier);
            assertEquals(1, ovDestructs.get(), "Destruct must fire exactly once for " + tier);

            // Subzero thermal limit (< -100 C relative)
            Simulator simT = newSim(0.05, 50);
            HvCableCore coldCable = new HvCableCore(tier, () -> 1.0);
            AtomicInteger coldDestructs = new AtomicInteger();
            coldCable.setDestructible(new IDestructible() {
                @Override
                public void destruct() {
                    coldDestructs.incrementAndGet();
                }

                @Override
                public String describe() {
                    return "cold-" + tier.registryName();
                }
            });
            coldCable.attachToSimulator(simT);
            coldCable.restoreRelativeTemperatureCelsius(-300.0);

            for (int i = 0; i < 120 && !coldCable.isDestroyed(); i++) {
                simT.step();
                coldCable.postSimulatorStep(DT);
            }
            simT.step();
            coldCable.postSimulatorStep(DT);
            assertTrue(coldCable.isDestroyed(), "Subzero temperature below -100C must destroy " + tier);
            assertEquals(1, coldDestructs.get(), "Cold destruct must fire exactly once for " + tier);
        }
    }

    @Test
    void restoreTemperatureIgnoresNonFiniteAndPreservesValidNegative() {
        HvCableCore cable = new HvCableCore(HvCableTier.MV_200V);
        cable.restoreRelativeTemperatureCelsius(-42.5);
        assertEquals(-42.5, cable.getRelativeTemperatureCelsius(), 1e-9);
        assertEquals(PhysicalConstant.ambientTemperatureCelsius - 42.5, cable.getTemperatureCelsius(), 1e-9);

        cable.restoreRelativeTemperatureCelsius(Double.NaN);
        cable.restoreRelativeTemperatureCelsius(Double.POSITIVE_INFINITY);
        cable.restoreRelativeTemperatureCelsius(Double.NEGATIVE_INFINITY);
        assertEquals(-42.5, cable.getRelativeTemperatureCelsius(), 1e-9);
    }

    @Test
    void detachAndReattachToDifferentSimulatorLeavesNoPhantomLoads() {
        Simulator simA = newSim(0.05, 50);
        Simulator simB = newSim(0.001, 50);
        HvCableCore cable = new HvCableCore(HvCableTier.HV_800V);

        cable.attachToSimulator(simA);
        assertTrue(cable.isAttached());
        assertTrue(simA.isRegistered(cable.getElectricalLoad()));

        // Reattaching to simB must cleanly detach from simA
        cable.attachToSimulator(simB);
        assertFalse(simA.isRegistered(cable.getElectricalLoad()));
        assertTrue(simB.isRegistered(cable.getElectricalLoad()));

        cable.detachFromSimulator(simB);
        cable.detachFromSimulator(simB); // idempotent
        assertFalse(cable.isAttached());
        assertFalse(simB.isRegistered(cable.getElectricalLoad()));

        simA.step();
        simB.step();
    }

    @Test
    void checkThermalLoadPassesOnFastElectricalPeriodSimulator() {
        Simulator fastSim = newSim(0.001, 50);
        for (HvCableTier tier : HvCableTier.values()) {
            assertTrue(tier.checkThermalLoad(fastSim), "checkThermalLoad failed on fast sim for " + tier);
        }
    }

    @Test
    void serverClassesHaveNoClientBytecodeReferences() throws IOException {
        Class<?>[] serverClasses = {
                HvCableTier.class,
                HvCableCore.class,
                HvCableBlock.class,
                HvCableBlockEntity.class,
                CableRegistries.class
        };
        for (Class<?> clazz : serverClasses) {
            List<String> utf8Constants = readConstantPoolUtf8(clazz);
            for (String entry : utf8Constants) {
                assertFalse(entry.contains("net/minecraft/client/"),
                        clazz.getName() + " references client class: " + entry);
                assertFalse(entry.contains("net/minecraftforge/client/"),
                        clazz.getName() + " references Forge client class: " + entry);
                assertFalse(entry.contains("com/mojang/blaze3d/"),
                        clazz.getName() + " references Blaze3D class: " + entry);
            }
        }
    }

    private static List<String> readConstantPoolUtf8(Class<?> clazz) throws IOException {
        String resource = clazz.getName().replace('.', '/') + ".class";
        try (InputStream is = clazz.getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(is, "Missing class resource: " + resource);
            DataInputStream dis = new DataInputStream(is);
            assertEquals(0xCAFEBABE, dis.readInt(), "Invalid class magic");
            dis.readUnsignedShort(); // minor
            dis.readUnsignedShort(); // major
            int cpCount = dis.readUnsignedShort();
            List<String> utf8s = new ArrayList<>();
            for (int i = 1; i < cpCount; i++) {
                int tag = dis.readUnsignedByte();
                switch (tag) {
                    case 1 -> { // CONSTANT_Utf8
                        int len = dis.readUnsignedShort();
                        byte[] bytes = dis.readNBytes(len);
                        utf8s.add(new String(bytes, StandardCharsets.UTF_8));
                    }
                    case 3, 4 -> dis.readInt(); // Integer, Float
                    case 5, 6 -> {
                        dis.readLong(); // Long, Double take 2 slots
                        i++;
                    }
                    case 7, 8, 16, 19, 20 -> dis.readUnsignedShort(); // Class, String, MethodType, Module, Package
                    case 9, 10, 11, 12, 17, 18 -> dis.readInt(); // Fieldref, Methodref, InterfaceMethodref, NameAndType, Dynamic, InvokeDynamic
                    case 15 -> { // MethodHandle
                        dis.readUnsignedByte();
                        dis.readUnsignedShort();
                    }
                    default -> throw new IOException("Unknown constant pool tag: " + tag);
                }
            }
            return utf8s;
        }
    }
}
