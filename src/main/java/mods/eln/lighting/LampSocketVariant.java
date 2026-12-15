package mods.eln.lighting;

import java.util.EnumSet;
import java.util.Set;

/**
 * Lamp socket housing variants ported from ElectricalAge 1.7.10 {@code sixnode/lampsocket}.
 */
public enum LampSocketVariant {
    CLASSIC("classic_lamp_socket", EnumSet.of(
            LampTechnology.INCANDESCENT, LampTechnology.CARBON, LampTechnology.LED, LampTechnology.FARMING
    ), 0),
    SIMPLE("simple_lamp_socket", EnumSet.of(
            LampTechnology.INCANDESCENT, LampTechnology.CARBON, LampTechnology.LED, LampTechnology.FARMING
    ), 0),
    FLAT("flat_lamp_socket", EnumSet.of(
            LampTechnology.INCANDESCENT, LampTechnology.CARBON, LampTechnology.LED, LampTechnology.HALOGEN
    ), 0),
    FLUORESCENT("fluorescent_lamp_socket", EnumSet.of(
            LampTechnology.FLUORESCENT, LampTechnology.LED
    ), 0),
    ROBUST("robust_lamp_socket", EnumSet.of(
            LampTechnology.INCANDESCENT, LampTechnology.CARBON, LampTechnology.LED, LampTechnology.HALOGEN, LampTechnology.FARMING
    ), 0),
    SCONCE("sconce_lamp_socket", EnumSet.of(
            LampTechnology.INCANDESCENT, LampTechnology.CARBON, LampTechnology.LED
    ), 0),
    STREET_LIGHT("street_light", EnumSet.of(
            LampTechnology.INCANDESCENT, LampTechnology.FLUORESCENT, LampTechnology.LED, LampTechnology.HALOGEN
    ), 16);

    private final String id;
    private final Set<LampTechnology> acceptedTechnologies;
    private final int spotRange;

    LampSocketVariant(String id, Set<LampTechnology> acceptedTechnologies, int spotRange) {
        this.id = id;
        this.acceptedTechnologies = Set.copyOf(acceptedTechnologies);
        this.spotRange = spotRange;
    }

    public String getId() {
        return id;
    }

    public Set<LampTechnology> getAcceptedTechnologies() {
        return acceptedTechnologies;
    }

    public int getSpotRange() {
        return spotRange;
    }

    public boolean accepts(LampBulbSpec bulb) {
        return bulb != null && acceptedTechnologies.contains(bulb.getTechnology());
    }
}
