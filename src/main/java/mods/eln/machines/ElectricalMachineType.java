package mods.eln.machines;

/**
 * Functional category of a standard ElectricalAge processing machine.
 */
public enum ElectricalMachineType {
    MACERATOR("macerator"),
    COMPRESSOR("compressor"),
    PLATE_MACHINE("plate_machine"),
    MAGNETIZER("magnetizer");

    private final String id;

    ElectricalMachineType(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }
}
