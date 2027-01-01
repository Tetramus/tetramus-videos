package dev.netherroofscout;

/** Ślad gracza w jednym chunku. */
public record Finding(Type type, int x, int y, int z, int blocks) {
    public enum Type {
        FARM(0xFFFF4040), STORAGE(0xFFFFB020), BUILD(0xFFFFFF50), PORTAL(0xFFC060FF), HOLE(0xFF50D0FF), ROAD(0xFF909090);

        public final int color;

        Type(int color) {
            this.color = color;
        }

        /** Czy warto o tym od razu powiadomić na czacie. */
        public boolean isBase() {
            return this == FARM || this == STORAGE || this == BUILD;
        }
    }

    /** Liczniki bloków postawionych przez graczy na dachu w jednym chunku. */
    public static final class Counts {
        public int total, portal, storage, hopper, redstone, magma, turtleEgg, road, hole;

        /** @return rodzaj znaleziska albo null, jeśli to za mało, żeby je zaznaczyć */
        public Type classify(int minBlocks) {
            if (turtleEgg > 0 || magma >= 16 || portal >= 24 || redstone >= 12 || hopper >= 4) return Type.FARM;
            if (storage >= 4) return Type.STORAGE;
            if (portal > 0) return Type.PORTAL;
            if (total >= minBlocks) return road >= total * 0.85 && storage == 0 ? Type.ROAD : Type.BUILD;
            if (storage > 0) return Type.BUILD;
            return hole > 0 ? Type.HOLE : null;
        }
    }
}
