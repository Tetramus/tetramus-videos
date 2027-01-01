package pl.tetramus.bettergraphics.core;

/** Client-side sky clock that sweeps smoothly to morning instead of jumping. */
public final class SleepTransition {
    private final long from, to;
    private final double duration;
    private double elapsed;

    public SleepTransition(long from, long to, double durationSeconds) {
        if (durationSeconds <= 0) throw new IllegalArgumentException("duration must be positive");
        this.from = from;
        this.to = to;
        duration = durationSeconds;
    }

    public void advance(double seconds) { elapsed = Math.min(duration, elapsed + seconds); }

    public double visualTime() { return Maths.lerp(from, to, Maths.smoothstep(elapsed / duration)); }

    public double progress() { return elapsed / duration; }

    public boolean done() { return elapsed >= duration; }
}
