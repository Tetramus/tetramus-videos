package pl.tetramus.bettergraphics.core;

/** Look of one biome. Fog distances are fractions of the render distance. */
public record Atmosphere(int fog, int sky, int clouds, double fogStart, double fogEnd, double stars, double strength) {
    public Atmosphere {
        fogStart = Maths.clamp01(fogStart);
        fogEnd = Math.max(fogStart, Maths.clamp01(fogEnd));
        stars = Maths.clamp01(stars);
        strength = Maths.clamp01(strength);
    }

    public Atmosphere blend(Atmosphere o, double t) {
        t = Maths.clamp01(t);
        return new Atmosphere(Maths.mixColor(fog, o.fog, t), Maths.mixColor(sky, o.sky, t),
                Maths.mixColor(clouds, o.clouds, t), Maths.lerp(fogStart, o.fogStart, t),
                Maths.lerp(fogEnd, o.fogEnd, t), Maths.lerp(stars, o.stars, t),
                Maths.lerp(strength, o.strength, t));
    }

    public Atmosphere withStrength(double s) {
        return new Atmosphere(fog, sky, clouds, fogStart, fogEnd, stars, s);
    }
}
