package mods.eln.fluid;

import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure-Java 17 port of {@code mods.eln.fluid.FuelRegistry} from ElectricalAge 1.7.10.
 * <p>
 * Stores fuel and working-fluid thermal properties (heat value in J/L before ELN scaling,
 * temperature factor, and cleanliness/wear factor) across {@link FuelCategory} groups.
 */
public final class FuelRegistry {
    public static final double DEFAULT_HEAT_VALUE_FACTOR = 0.0000675;
    public static final double DEFAULT_TEMPERATURE_FACTOR = 0.5;
    public static final double DEFAULT_CLEANLINESS_FACTOR = 0.3;

    public enum FuelCategory {
        DIESEL,
        GASOLINE,
        GAS,
        STEAM
    }

    public record FuelEntry(
            String name,
            FuelCategory category,
            double heatValue,
            double temperatureFactor,
            double cleanlinessFactor,
            String comment
    ) {
    }

    private static volatile double heatValueFactor = DEFAULT_HEAT_VALUE_FACTOR;
    private static final Map<String, FuelEntry> ENTRIES = new ConcurrentHashMap<>();

    static {
        registerDefaults();
    }

    private FuelRegistry() {
    }

    private static void registerDefaults() {
        // Heavy liquid fuels (Fuel Heat Furnaces)
        reg("creosote", FuelCategory.DIESEL, 750_000.0, 0.5, 0.3, "Coal tar creosote");
        reg("hootch", FuelCategory.DIESEL, 17_826_480.0 * 0.6, 0.5, 0.3, "Diluted ethanol");
        reg("biodiesel", FuelCategory.DIESEL, 32_560_000.0, 0.5, 0.3, "Biodiesel");
        reg("oil", FuelCategory.DIESEL, 35_800_000.0, 0.5, 0.3, "Crude oil");
        reg("heatingoil", FuelCategory.DIESEL, 36_500_000.0, 0.5, 0.3, "No. 2 fuel oil");
        reg("diesel", FuelCategory.DIESEL, 38_600_000.0, 0.5, 0.3, "Standard diesel");
        reg("heavyoil", FuelCategory.DIESEL, 39_100_000.0, 0.5, 0.3, "Heavy fuel oil");

        // Light liquid fuels (Combustion engines, Fuel Generators, Gas Turbines)
        reg("methanol", FuelCategory.GASOLINE, 15_760_000.0, 0.40, 0.05, "Clean-burning methanol");
        reg("biofuel", FuelCategory.GASOLINE, 17_826_480.0, 0.40, 0.05, "Bioethanol");
        reg("bioethanol", FuelCategory.GASOLINE, 17_826_480.0, 0.40, 0.05, "Bioethanol");
        reg("ethanol", FuelCategory.GASOLINE, 21_340_000.0, 0.40, 0.05, "Ethanol");
        reg("lpg", FuelCategory.GASOLINE, 24_840_000.0, 0.45, 0.05, "Liquefied petroleum gas");
        reg("naphtha", FuelCategory.GASOLINE, 31_400_000.0, 0.50, 0.25, "Petroleum naphtha");
        reg("fuel", FuelCategory.GASOLINE, 31_570_000.0, 0.55, 0.10, "Refined fuel");
        reg("gasoline", FuelCategory.GASOLINE, 32_200_000.0, 0.55, 0.10, "Standard gasoline");
        reg("kerosene", FuelCategory.GASOLINE, 34_800_000.0, 0.55, 0.10, "Jet A-1 kerosene");
        reg("rocket_fuel", FuelCategory.GASOLINE, 17_826_480.0 * 1.866, 0.60, 0.05, "Rocket fuel");

        // Burnable gases
        reg("oxyhydrogen", FuelCategory.GAS, 7_600.0 * 1000.0, 0.30, 0.0, "Oxyhydrogen");
        reg("hydrogen", FuelCategory.GAS, 10_800.0 * 1000.0, 0.20, 0.0, "Hydrogen");
        reg("ammonia", FuelCategory.GAS, 14_000.0 * 1000.0, 0.40, 0.20, "Ammonia");
        reg("coalgas", FuelCategory.GAS, 18_000.0 * 1000.0, 0.30, 0.30, "Coal gas");
        reg("syngas", FuelCategory.GAS, 20_000.0 * 1000.0, 0.35, 0.10, "Syngas");
        reg("biogas", FuelCategory.GAS, 22_000.0 * 1000.0, 0.35, 0.15, "Biogas");
        reg("gas", FuelCategory.GAS, 36_000.0 * 1000.0, 0.55, 0.10, "Natural/refinery gas");
        reg("naturalgas", FuelCategory.GAS, 36_000.0 * 1000.0, 0.55, 0.10, "Natural gas");

        // Steam working fluids (pre-scaling values)
        reg("spentsteam", FuelCategory.STEAM, 2.257 * 0.1, 0.05, 0.0, "Exhausted steam");
        reg("steam", FuelCategory.STEAM, 2.257, 0.15, 0.0, "Standard steam");
        reg("hotsteam", FuelCategory.STEAM, 2.257 * 2.0, 0.35, 0.0, "Hot steam");
        reg("superhotsteam", FuelCategory.STEAM, 2.257 * 4.0, 0.75, 0.0, "Super hot steam");
        reg("ultrahotsteam", FuelCategory.STEAM, 2.257 * 8.0, 1.0, 0.0, "Ultra hot steam");
    }

    private static void reg(String name, FuelCategory category, double heatValue,
                            double temperatureFactor, double cleanlinessFactor, String comment) {
        String key = normalizeName(name);
        ENTRIES.put(key, new FuelEntry(key, category, heatValue, temperatureFactor, cleanlinessFactor, comment));
    }

    public static void register(FuelEntry entry) {
        if (entry == null || entry.name() == null || entry.name().isBlank()) {
            return;
        }
        String key = normalizeName(entry.name());
        ENTRIES.put(key, new FuelEntry(
                key,
                entry.category(),
                Double.isFinite(entry.heatValue()) ? Math.max(0.0, entry.heatValue()) : 0.0,
                Double.isFinite(entry.temperatureFactor()) ? entry.temperatureFactor() : DEFAULT_TEMPERATURE_FACTOR,
                Double.isFinite(entry.cleanlinessFactor()) ? entry.cleanlinessFactor() : DEFAULT_CLEANLINESS_FACTOR,
                entry.comment() != null ? entry.comment() : ""
        ));
    }

    public static String normalizeName(@Nullable String fluidName) {
        if (fluidName == null) {
            return "";
        }
        String trimmed = fluidName.trim().toLowerCase(Locale.ROOT);
        int colon = trimmed.indexOf(':');
        if (colon >= 0 && colon + 1 < trimmed.length()) {
            trimmed = trimmed.substring(colon + 1);
        }
        if (trimmed.startsWith("flowing_")) {
            trimmed = trimmed.substring("flowing_".length());
        }
        return trimmed;
    }

    public static double getHeatValueFactor() {
        return heatValueFactor;
    }

    public static void setHeatValueFactor(double factor) {
        if (Double.isFinite(factor) && factor >= 0.0) {
            heatValueFactor = factor;
        }
    }

    @Nullable
    public static FuelEntry getEntry(@Nullable String fluidName) {
        String key = normalizeName(fluidName);
        return key.isEmpty() ? null : ENTRIES.get(key);
    }

    public static boolean isKnownFuel(@Nullable String fluidName) {
        return getEntry(fluidName) != null;
    }

    /**
     * Returns the Minecraft heat energy in Joules per 1 mB of the given fluid.
     */
    public static double heatEnergyPerMilliBucket(@Nullable String fluidName) {
        FuelEntry entry = getEntry(fluidName);
        if (entry == null) {
            return 0.0;
        }
        if (entry.category() == FuelCategory.STEAM) {
            return entry.heatValue();
        }
        return heatValueFactor * entry.heatValue();
    }

    public static double temperatureFactor(@Nullable String fluidName) {
        FuelEntry entry = getEntry(fluidName);
        return entry != null ? entry.temperatureFactor() : DEFAULT_TEMPERATURE_FACTOR;
    }

    public static double cleanlinessFactor(@Nullable String fluidName) {
        FuelEntry entry = getEntry(fluidName);
        return entry != null ? entry.cleanlinessFactor() : DEFAULT_CLEANLINESS_FACTOR;
    }

    public static List<String> getFuelNames(FuelCategory category) {
        return ENTRIES.values().stream()
                .filter(e -> e.category() == category)
                .map(FuelEntry::name)
                .sorted()
                .toList();
    }

    public static Map<String, FuelEntry> getAllEntries() {
        Map<String, FuelEntry> copy = new LinkedHashMap<>();
        ENTRIES.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> copy.put(e.getKey(), e.getValue()));
        return Collections.unmodifiableMap(copy);
    }
}
