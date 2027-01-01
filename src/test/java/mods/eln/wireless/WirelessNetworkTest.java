package mods.eln.wireless;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WirelessNetworkTest {
    @BeforeEach
    void clear() {
        WirelessNetwork.clearAll();
    }

    @Test
    void signalPropagatesWithinRangeAndIsolatesChannels() {
        var tx = new WirelessNetwork.NodeKey("minecraft:overworld", 0, 64, 0);
        var rxNear = new WirelessNetwork.NodeKey("minecraft:overworld", 30, 64, 0);
        var rxFar = new WirelessNetwork.NodeKey("minecraft:overworld", 120, 64, 0);
        var rxOtherDim = new WirelessNetwork.NodeKey("minecraft:the_nether", 10, 64, 0);

        WirelessNetwork.updateTransmitter(tx, 3, 4.2, WirelessNetwork.computeEffectiveRange(0), false);
        assertEquals(4.2, WirelessNetwork.sampleChannel(rxNear, 3, 48.0), 1e-6);
        assertEquals(0.0, WirelessNetwork.sampleChannel(rxNear, 4, 48.0), 1e-6);
        assertEquals(0.0, WirelessNetwork.sampleChannel(rxFar, 3, 48.0), 1e-6);
        assertEquals(0.0, WirelessNetwork.sampleChannel(rxOtherDim, 3, 48.0), 1e-6);

        // Antennas extend effective range cleanly
        double boosted = WirelessNetwork.computeEffectiveRange(3);
        assertEquals(4.2, WirelessNetwork.sampleChannel(rxFar, 3, boosted), 1e-6);
    }
}
