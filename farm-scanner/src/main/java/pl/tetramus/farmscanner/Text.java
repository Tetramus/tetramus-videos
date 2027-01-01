package pl.tetramus.farmscanner;

/** Polskie nazwy i kolory typów farm. */
final class Text {
    private Text() {}

    static String name(String type) {
        return switch (type) {
            case "froglight" -> "Frog lighty";
            case "hoglin" -> "Skóra (hogliny)";
            case "ghast" -> "Ghasty";
            case "gold" -> "Złoto (pigliny)";
            case "farm" -> "Farma / maszyna";
            case "portal" -> "Portal";
            default -> "Budowla";
        };
    }

    static int color(String type) {
        return switch (type) {
            case "froglight" -> 0xFFFFC24D;
            case "hoglin" -> 0xFFE08A6A;
            case "ghast" -> 0xFFF2F2F2;
            case "gold" -> 0xFFFFE94D;
            case "farm" -> 0xFF5AC8FA;
            case "portal" -> 0xFFB070FF;
            default -> 0xFF9A9A9A;
        };
    }

    static String distance(double blocks) {
        return blocks < 1000 ? Math.round(blocks) + " m" : String.format(java.util.Locale.ROOT, "%.1f km", blocks / 1000);
    }

    /** Strzałka względem kierunku patrzenia gracza. Yaw 0 to południe (+Z). */
    static String arrow(double dx, double dz, float yaw) {
        double target = Math.toDegrees(Math.atan2(-dx, dz));
        int i = Math.floorMod((int) Math.round((target - yaw) / 45), 8);
        return new String[] {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"}[i];
    }
}
