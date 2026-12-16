package mods.eln.logic;

/**
 * Digital and threshold logic gate variants ported from ElectricalAge 1.7.10 {@code sixnode/LogicGate.kt}.
 */
public enum LogicGateType {
    NOT_GATE("not_gate", 1),
    AND_GATE("and_gate", 2),
    NAND_GATE("nand_gate", 2),
    OR_GATE("or_gate", 2),
    NOR_GATE("nor_gate", 2),
    XOR_GATE("xor_gate", 2),
    XNOR_GATE("xnor_gate", 2),
    SCHMITT_TRIGGER("schmitt_trigger", 1),
    D_FLIP_FLOP("d_flip_flop", 2),
    OSCILLATOR("oscillator", 1);

    private final String id;
    private final int inputCount;

    LogicGateType(String id, int inputCount) {
        this.id = id;
        this.inputCount = inputCount;
    }

    public String getId() {
        return id;
    }

    public int getInputCount() {
        return inputCount;
    }

    public boolean isTwoInput() {
        return inputCount == 2;
    }
}
