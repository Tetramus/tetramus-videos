package pl.tetramus.farmscanner;

/** Wszystko, co wiemy o jednym chunku. Klasa bez zależności od Minecrafta, zapisywana do JSON. */
public final class ChunkRecord {
    public int x;
    public int z;
    /** Bloki postawione przez graczy (na dachu Netheru: wszystko nad bedrockiem poza grzybami). */
    public int blocks;
    public int hoppers;
    public int containers;
    public int redstone;
    public int portals;
    public int froglights;
    public int magmaCubes;
    public int frogs;
    public int hoglins;
    public int piglins;
    public int ghasts;
    public int otherMobs;
    public int minecarts;
    /** Ile razy widzieliśmy ruch: zmianę bloku, jadący wagonik, pracujący tłok. */
    public int activity;
    public int minY;
    public int maxY;
    public String player = "";
    public long lastSeen;
    public long lastActive;

    public ChunkRecord() {}

    public ChunkRecord(int x, int z) {
        this.x = x;
        this.z = z;
    }

    public int mobs() {
        return magmaCubes + frogs + hoglins + piglins + ghasts + otherMobs;
    }

    /** Czy chunk może być częścią farmy, a nie np. pojedynczym blokiem zostawionym przez gracza. */
    public boolean interesting() {
        return blocks >= 24 || hoppers > 0 || containers >= 2 || redstone >= 4 || froglights > 0 || minecarts > 0;
    }
}
