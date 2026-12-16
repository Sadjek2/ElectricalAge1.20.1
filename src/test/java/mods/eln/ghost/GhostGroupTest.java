package mods.eln.ghost;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GhostGroupTest {

    @Test
    void addsDeduplicatesAndRemovesRectangles() {
        GhostGroup group = new GhostGroup();
        group.addRectangle(-1, 1, 0, 0, -1, 1);
        assertEquals(9, group.size());

        // Adding duplicate does not increase size
        group.addElement(0, 0, 0);
        assertEquals(9, group.size());

        // Remove center
        group.removeElement(0, 0, 0);
        assertEquals(8, group.size());

        // Remove rectangle
        group.removeRectangle(-1, 1, 0, 0, 1, 1);
        assertEquals(5, group.size());
    }
}
