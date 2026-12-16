package mods.eln.core;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Common Forge configuration for ElectricalAge (Minecraft 1.20.1).
 * <p>
 * Exposes simulation timing parameters ({@code simulation.electricalFrequency},
 * {@code simulation.electricalInterSystemOverSampling}, and {@code simulation.thermalFrequency})
 * matching the 1.7.10 {@code ConfigHandler} / {@code Simulator} contract while preserving
 * 1.20.1 physics parity and server TPS:
 * <ul>
 *     <li>{@code electricalFrequency = 20.0} Hz ({@code electricalPeriod = 0.05} s):
 *     matches 1.7.10 and Minecraft's 20 TPS tick ({@code TICK_DT_SECONDS = 0.05} s), running
 *     one MNA step per tick just like {@code PhysicsParityReferenceTest}.</li>
 *     <li>{@code electricalInterSystemOverSampling = 50}:
 *     matches 1.7.10; for networks within {@code RootSystem.MAX_SUBSYSTEM_SIZE} (100 nodes)
 *     there are no {@code InterSystemAbstraction} bridges (zero TPS overhead), while larger
 *     partitioned networks converge accurately within a single tick.</li>
 *     <li>{@code thermalFrequency = 400.0} Hz ({@code thermalPeriod = 0.0025} s):
 *     matches 1.7.10; slow thermal loads ({@code ThermalLoad.setAsSlow()}, e.g. cables from
 *     {@code ThermalLoadInitializer}) continue stepping at {@code callPeriod = 0.05} s, while
 *     fast thermal loads satisfy {@code Simulator.checkThermalLoad} stability margins.</li>
 * </ul>
 */
public final class ElnConfig {
    public static final double DEFAULT_ELECTRICAL_FREQUENCY = 20.0;
    public static final double MIN_ELECTRICAL_FREQUENCY = 1.0;
    public static final double MAX_ELECTRICAL_FREQUENCY = 400.0;

    public static final int DEFAULT_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING = 50;
    public static final int MIN_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING = 1;
    public static final int MAX_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING = 500;

    public static final double DEFAULT_THERMAL_FREQUENCY = 400.0;
    public static final double MIN_THERMAL_FREQUENCY = 1.0;
    public static final double MAX_THERMAL_FREQUENCY = 2000.0;

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.DoubleValue ELECTRICAL_FREQUENCY;
    public static final ForgeConfigSpec.IntValue ELECTRICAL_INTER_SYSTEM_OVERSAMPLING;
    public static final ForgeConfigSpec.DoubleValue THERMAL_FREQUENCY;

    public static final ForgeConfigSpec.BooleanValue MQTT_ENABLED;
    public static final ForgeConfigSpec.ConfigValue<String> MQTT_HOST;
    public static final ForgeConfigSpec.IntValue MQTT_PORT;
    public static final ForgeConfigSpec.ConfigValue<String> MQTT_TOPIC_PREFIX;
    public static final ForgeConfigSpec.ConfigValue<String> MQTT_USERNAME;
    public static final ForgeConfigSpec.ConfigValue<String> MQTT_PASSWORD;
    public static final ForgeConfigSpec.DoubleValue MQTT_PUBLISH_INTERVAL_SECONDS;

    public static final ForgeConfigSpec SPEC;

    static {
        BUILDER.push("simulation");

        ELECTRICAL_FREQUENCY = BUILDER
                .comment(
                        "Electrical MNA simulation step frequency in Hz (electricalPeriod = 1.0 / electricalFrequency).",
                        "Prefer a clean divisor or multiple of 20 (default: 20.0 Hz -> 0.05 s per step)."
                )
                .defineInRange(
                        "electricalFrequency",
                        DEFAULT_ELECTRICAL_FREQUENCY,
                        MIN_ELECTRICAL_FREQUENCY,
                        MAX_ELECTRICAL_FREQUENCY
                );

        ELECTRICAL_INTER_SYSTEM_OVERSAMPLING = BUILDER
                .comment(
                        "Number of relaxation sub-steps per MNA step for InterSystem bridges between subsystems (> 100 nodes).",
                        "1.7.10 recommends >= 50 for accurate convergence on large grids."
                )
                .defineInRange(
                        "electricalInterSystemOverSampling",
                        DEFAULT_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING,
                        MIN_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING,
                        MAX_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING
                );

        THERMAL_FREQUENCY = BUILDER
                .comment(
                        "Fast thermal network simulation step frequency in Hz (thermalPeriod = 1.0 / thermalFrequency).",
                        "Slow thermal loads (cables) still step once per tick (0.05 s); fast thermal loads require high frequency for stability."
                )
                .defineInRange(
                        "thermalFrequency",
                        DEFAULT_THERMAL_FREQUENCY,
                        MIN_THERMAL_FREQUENCY,
                        MAX_THERMAL_FREQUENCY
                );

        BUILDER.pop();

        BUILDER.push("mqtt");
        MQTT_ENABLED = BUILDER
                .comment("Enable asynchronous MQTT v3.1.1 telemetry client for MqttEnergyMeter and MqttSignalController.")
                .define("enabled", false);
        MQTT_HOST = BUILDER
                .comment("MQTT broker hostname or IP address.")
                .define("host", "127.0.0.1");
        MQTT_PORT = BUILDER
                .comment("MQTT broker TCP port.")
                .defineInRange("port", 1883, 1, 65535);
        MQTT_TOPIC_PREFIX = BUILDER
                .comment("Root topic prefix for published telemetry and subscribed commands.")
                .define("topicPrefix", "eln");
        MQTT_USERNAME = BUILDER
                .comment("Optional MQTT broker username.")
                .define("username", "");
        MQTT_PASSWORD = BUILDER
                .comment("Optional MQTT broker password.")
                .define("password", "");
        MQTT_PUBLISH_INTERVAL_SECONDS = BUILDER
                .comment("Telemetry publish interval in seconds (0.2 .. 60.0).")
                .defineInRange("publishIntervalSeconds", 1.0, 0.2, 60.0);
        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    private ElnConfig() {
    }

    /**
     * Returns validated simulation settings from the loaded Forge config, or safe defaults
     * if {@link #SPEC} has not been loaded yet (such as in pure JUnit 5 unit tests).
     */
    public static SimulationSettings getSimulationSettings() {
        if (SPEC.isLoaded()) {
            try {
                return SimulationSettings.of(
                        ELECTRICAL_FREQUENCY.get(),
                        ELECTRICAL_INTER_SYSTEM_OVERSAMPLING.get(),
                        THERMAL_FREQUENCY.get()
                );
            } catch (RuntimeException ignored) {
                // Fallback to defaults if Forge config state is unavailable.
            }
        }
        return SimulationSettings.defaults();
    }

    public static double getMqttPublishIntervalSeconds() {
        if (SPEC.isLoaded()) {
            try {
                return Math.max(0.2, Math.min(60.0, MQTT_PUBLISH_INTERVAL_SECONDS.get()));
            } catch (RuntimeException ignored) {
            }
        }
        return 1.0;
    }

    public static void applyMqttConfig() {
        if (!SPEC.isLoaded()) {
            return;
        }
        try {
            mods.eln.mqtt.MqttClientService.configure(
                    MQTT_ENABLED.get(),
                    MQTT_HOST.get(),
                    MQTT_PORT.get(),
                    MQTT_TOPIC_PREFIX.get(),
                    MQTT_USERNAME.get(),
                    MQTT_PASSWORD.get()
            );
        } catch (RuntimeException ignored) {
        }
    }

    /**
     * Immutable, bounds-validated snapshot of simulator timing parameters.
     */
    public record SimulationSettings(
            double electricalFrequency,
            int electricalInterSystemOverSampling,
            double thermalFrequency
    ) {
        public SimulationSettings {
            electricalFrequency = sanitizeFrequency(
                    electricalFrequency,
                    DEFAULT_ELECTRICAL_FREQUENCY,
                    MIN_ELECTRICAL_FREQUENCY,
                    MAX_ELECTRICAL_FREQUENCY
            );
            electricalInterSystemOverSampling = clampInt(
                    electricalInterSystemOverSampling,
                    MIN_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING,
                    MAX_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING
            );
            thermalFrequency = sanitizeFrequency(
                    thermalFrequency,
                    DEFAULT_THERMAL_FREQUENCY,
                    MIN_THERMAL_FREQUENCY,
                    MAX_THERMAL_FREQUENCY
            );
        }

        /**
         * Returns the default simulation settings matching 1.7.10 parity and 1.20.1 TPS targets.
         */
        public static SimulationSettings defaults() {
            return new SimulationSettings(
                    DEFAULT_ELECTRICAL_FREQUENCY,
                    DEFAULT_ELECTRICAL_INTER_SYSTEM_OVERSAMPLING,
                    DEFAULT_THERMAL_FREQUENCY
            );
        }

        /**
         * Creates a validated {@link SimulationSettings} snapshot, clamping out-of-range values
         * and falling back to defaults for non-finite frequencies.
         */
        public static SimulationSettings of(
                double electricalFrequency,
                int electricalInterSystemOverSampling,
                double thermalFrequency
        ) {
            return new SimulationSettings(
                    electricalFrequency,
                    electricalInterSystemOverSampling,
                    thermalFrequency
            );
        }

        /**
         * Electrical MNA step period in seconds ({@code 1.0 / electricalFrequency}).
         */
        public double electricalPeriodSeconds() {
            return 1.0 / electricalFrequency;
        }

        /**
         * Fast thermal step period in seconds ({@code 1.0 / thermalFrequency}).
         */
        public double thermalPeriodSeconds() {
            return 1.0 / thermalFrequency;
        }

        private static double sanitizeFrequency(double value, double fallback, double min, double max) {
            if (!Double.isFinite(value)) {
                return fallback;
            }
            return Math.max(min, Math.min(max, value));
        }

        private static int clampInt(int value, int min, int max) {
            return Math.max(min, Math.min(max, value));
        }
    }
}
