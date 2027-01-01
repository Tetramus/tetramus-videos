package pl.tetramus.farmscanner;

/** Grupa sąsiednich chunków uznana za jedną budowlę. Współrzędne to bloki. */
public record Farm(String type, int x, int y, int z, int chunks, int score, boolean active,
                   String player, int hoppers, int containers, int mobs, int activity, long lastSeen) {

    public double distanceTo(double px, double pz) {
        return Math.hypot(x - px, z - pz);
    }
}
