package mods.eln.mechanical;

/**
 * Pure-Java 3D cardinal directions for mechanical shaft connectivity,
 * decoupled from Minecraft's {@code Direction} so shaft physics can be tested in JUnit 5.
 */
public enum ShaftDirection {
    NORTH,
    SOUTH,
    EAST,
    WEST,
    UP,
    DOWN;

    /**
     * @return the opposite cardinal direction.
     */
    public ShaftDirection opposite() {
        return switch (this) {
            case NORTH -> SOUTH;
            case SOUTH -> NORTH;
            case EAST -> WEST;
            case WEST -> EAST;
            case UP -> DOWN;
            case DOWN -> UP;
        };
    }
}
