package mods.eln.ghost;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * Pure-Java 17 port of {@code mods.eln.ghost.GhostGroup} from ElectricalAge 1.7.10.
 * <p>
 * Represents a relative 3D multiblock footprint of {@link GhostOffset} coordinates
 * around a master block position.
 */
public class GhostGroup {
    public record GhostOffset(int dx, int dy, int dz) {
    }

    private final List<GhostOffset> elements = new ArrayList<>();

    public void addElement(int dx, int dy, int dz) {
        GhostOffset offset = new GhostOffset(dx, dy, dz);
        if (!elements.contains(offset)) {
            elements.add(offset);
        }
    }

    public void removeElement(int dx, int dy, int dz) {
        Iterator<GhostOffset> it = elements.iterator();
        while (it.hasNext()) {
            GhostOffset g = it.next();
            if (g.dx() == dx && g.dy() == dy && g.dz() == dz) {
                it.remove();
            }
        }
    }

    public void addRectangle(int x1, int x2, int y1, int y2, int z1, int z2) {
        int minX = Math.min(x1, x2);
        int maxX = Math.max(x1, x2);
        int minY = Math.min(y1, y2);
        int maxY = Math.max(y1, y2);
        int minZ = Math.min(z1, z2);
        int maxZ = Math.max(z1, z2);
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    addElement(x, y, z);
                }
            }
        }
    }

    public void removeRectangle(int x1, int x2, int y1, int y2, int z1, int z2) {
        int minX = Math.min(x1, x2);
        int maxX = Math.max(x1, x2);
        int minY = Math.min(y1, y2);
        int maxY = Math.max(y1, y2);
        int minZ = Math.min(z1, z2);
        int maxZ = Math.max(z1, z2);
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    removeElement(x, y, z);
                }
            }
        }
    }

    public List<GhostOffset> getElements() {
        return Collections.unmodifiableList(elements);
    }

    public int size() {
        return elements.size();
    }
}
