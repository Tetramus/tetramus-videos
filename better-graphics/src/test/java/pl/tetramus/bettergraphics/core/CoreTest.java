package pl.tetramus.bettergraphics.core;

/** Dependency-free checks: run with java -ea. */
public final class CoreTest {
    static void near(double want, double got) {
        if (Math.abs(want - got) > 1e-6) throw new AssertionError("expected " + want + ", got " + got);
    }

    public static void main(String[] a) {
        near(0x800080, Maths.mixColor(0xFF0000, 0x0000FF, 0.5));
        near(2, Maths.catmullRom(1, 2, 3, 4, 0)); near(3, Maths.catmullRom(1, 2, 3, 4, 1)); near(2.5, Maths.catmullRom(1, 2, 3, 4, 0.5));
        near(360, Maths.lerpAngle(350, 10, 0.5));

        var s = new SleepTransition(37000, 48000, 4);
        near(37000, s.visualTime());
        double prev = 0;
        while (!s.done()) { s.advance(0.05); if (s.visualTime() < prev) throw new AssertionError("time ran back"); prev = s.visualTime(); }
        near(48000, s.visualTime());

        var swamp = new Atmosphere(0, 0, 0, 0.2, 0.6, 0, 1);
        var cherry = new Atmosphere(0xFFFFFF, 0, 0, 0.4, 1, 1, 1);
        near(0.3, swamp.blend(cherry, 0.5).fogStart());
        near(0.8, new Atmosphere(0, 0, 0, 0.8, 0.1, 0, 1).fogEnd());

        near(0, CameraPose.lookAt(0, 0, 0, 0, 0, 5).yaw());
        near(-90, CameraPose.lookAt(0, 0, 0, 5, 0, 0).yaw());
        near(45, CameraPose.lookAt(0, 5, 0, 0, 0, 5).pitch());

        var lens = new Lens(37, 21, 60, 640, 360);
        double[] ray = lens.ray(100, 300), seen = lens.project(ray[0] * 3, ray[1] * 3, ray[2] * 3);
        near(100, seen[0]); near(300, seen[1]);
        double[] middle = new Lens(0, 0, 60, 640, 360).project(0, 0, 5), east = new Lens(0, 0, 60, 640, 360).project(-1, 1, 5);
        near(320, middle[0]); near(180, middle[1]);
        if (east[0] <= 320 || east[1] >= 180 || lens.project(-ray[0], -ray[1], -ray[2]) != null) throw new AssertionError("lens axes");
        double[][] square = {{0, 0}, {4, 0}, {4, 4}, {0, 4}};
        if (!Lens.inside(square, 1, 3) || Lens.inside(square, 5, 3)) throw new AssertionError("inside");

        var v = new PictureView(0, 0, 0, 50);
        v.pan(4, 0); near(4, v.offsetX()); near(0, v.offsetY());
        v.pan(-4, 3); near(0, v.offsetX()); near(3 * Math.sin(Math.toRadians(v.pitch())), v.offsetY());
        v.pan(1000, -3); near(50, Math.hypot(v.offsetX(), v.offsetY() / Math.sin(Math.toRadians(v.pitch()))));
        v.zoom(1000); near(4, v.size());

        var t = new Trail(2, 0.5, 3);
        t.add(0, 0, 0, 0); t.add(0.1, 0, 0, 0.1); near(0.1, t.points().getLast().x()); near(2, t.points().size());
        for (int i = 1; i < 5; i++) t.add(i, 0, 0, i * 0.1);
        near(3, t.points().size());
        near(0.5, t.alpha(new Trail.Point(0, 0, 0, 0), 1));
        t.expire(10); near(0, t.points().size());

        near(0xFF5FB0, EnchantStyle.CHERRY.color(0, 0)); near(0xFFE39A, EnchantStyle.CHERRY.color(0.5, 0));
        near(EnchantStyle.RAINBOW.color(0.25, 0), EnchantStyle.RAINBOW.color(1.25, 0));
        near(Math.PI / 2, Swing.angle(1, 0, 0, 0, 3, 0)); near(0, Swing.angle(0, 0, 0, 1, 0, 0));
        near(0, Swing.strength(0.05, 0.05)); near(1, Swing.strength(1, 0.05)); near(0, Swing.strength(1, 0));

        var piece = new Debris(0, 3, 0, 2, 4, 0, 0.4, 3, 5);
        double lowest = 9;
        for (int i = 0; i < 170; i++) { piece.advance(0.016, (x, y, z) -> y < 0 || x > 2); lowest = Math.min(lowest, piece.y); }
        if (lowest < 0.1 || piece.y > 0.5 || piece.x > 2 || piece.gone()) throw new AssertionError("debris left the ground: " + piece.x + " " + piece.y + " " + lowest);
        near(0.4, piece.scale());
        for (int i = 0; i < 20; i++) piece.advance(0.016, (x, y, z) -> y < 0);
        near(0, piece.scale());

        var grid = new LightGrid(24, 3, 3);
        for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) { grid.solid(12, y, z); grid.glass(4, y, z, 0xFF0000); }
        grid.source(7, 1, 1, 15, 0xFFFF00);
        grid.spread();
        near(15, grid.level(0, 7, 1, 1)); near(12, grid.level(0, 9, 2, 1)); near(0, grid.level(2, 9, 1, 1));
        near(0, grid.level(0, 13, 1, 1));
        near(11, grid.level(0, 3, 1, 1)); near(0, grid.level(1, 3, 1, 1));
        System.out.println("core OK");
    }
}
