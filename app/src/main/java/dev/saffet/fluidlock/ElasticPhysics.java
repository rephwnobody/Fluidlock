package dev.saffet.fluidlock;

/** Pure rendering math, with no knowledge of a key label or input event. */
final class ElasticPhysics {
    private ElasticPhysics() {}

    static float length(float x, float y) { return (float) Math.hypot(x, y); }

    /** Diminishing response bounded by limit, with slope close to 1 near zero. */
    static float pull(float distance, float limit) {
        if (!(distance > 0) || !(limit > 0)) return 0;
        if (!Float.isFinite(distance)) return limit;
        return limit * (distance / (limit + distance));
    }

    /** Finite damped elastic return. Negative values are a small visible overshoot. */
    static float settle(float progress) {
        if (!(progress > 0)) return 1;
        if (progress >= 1) return 0;
        double p = progress;
        return (float)(Math.exp(-5.6*p) * Math.cos(9.5*p) * (1-p*p));
    }

    static float unit(float x) { return Math.max(0, Math.min(1, x)); }
}
