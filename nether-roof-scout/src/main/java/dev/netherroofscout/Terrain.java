package dev.netherroofscout;

/** Uproszczony widok świata dla wyszukiwania drogi (bez zależności od Minecrafta). */
@FunctionalInterface
public interface Terrain {
    enum Cell {
        /** Powietrze lub coś bez kolizji. */
        OPEN,
        /** Niski blok (półpłytka, dywan), na który wchodzi się bez skoku. */
        LOW,
        /** Pełny blok: można na nim stać. */
        SOLID,
        /** Przeszkoda, na której nie należy stawać (płot, drzwi, skrzynia). */
        BLOCKED,
        /** Lawa, portal, ogień, magma itp. */
        DANGER,
        /** Niezaładowany chunk. */
        UNKNOWN
    }

    Cell at(int x, int y, int z);
}
