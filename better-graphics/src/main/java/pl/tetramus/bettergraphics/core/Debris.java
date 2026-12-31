package pl.tetramus.bettergraphics.core;

/** Flight of one block fragment: gravity, bounces and rolling to a stop. */
public final class Debris {
    /** Tells whether a point lies inside the terrain. */
    public interface Terrain { boolean solid(double x, double y, double z); }

    private static final double GRAVITY = 22, BOUNCE = 0.38, GRIP = 0.6, POP_SECONDS = 0.22;

    public double x, y, z, vx, vy, vz;
    private final double size, life, spin;
    private double age, turn;

    public Debris(double x, double y, double z, double vx, double vy, double vz, double size, double life, double spin) {
        this.x = x; this.y = y; this.z = z;
        this.vx = vx; this.vy = vy; this.vz = vz;
        this.size = size; this.life = life; this.spin = spin;
    }

    public void advance(double dt, Terrain terrain) {
        age += dt;
        vy -= GRAVITY * dt;
        double half = size / 2;
        // Fragments that start inside the ground fly out first.
        if (!terrain.solid(x, y, z)) {
            if (terrain.solid(x + vx * dt + Math.copySign(half, vx), y, z)) vx *= -BOUNCE;
            if (terrain.solid(x, y, z + vz * dt + Math.copySign(half, vz))) vz *= -BOUNCE;
            if (terrain.solid(x, y + vy * dt + Math.copySign(half, vy), z)) {
                vy = Math.abs(vy) < 1.5 ? 0 : -vy * BOUNCE;
                vx *= GRIP;
                vz *= GRIP;
            }
        }
        x += vx * dt; y += vy * dt; z += vz * dt;
        turn += spin * Math.min(1, Math.hypot(vx, vz) / 4) * dt;
    }

    public double turn() { return turn; }

    public boolean gone() { return age >= life; }

    /** Current edge length: full size, then a short swell and a quick shrink. */
    public double scale() {
        double left = (life - age) / POP_SECONDS;
        return left >= 1 ? size : size * Math.max(0, left * (1 + 1.6 * (1 - left)));
    }
}
