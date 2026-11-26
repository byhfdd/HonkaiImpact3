package indi.byhfdd.bh3rd.client.effect;

/** Bounded, render-rate independent curves for the slam's short camera impulse. */
final class SlamEffectMath {

    private SlamEffectMath() {}

    static float envelope(double age, double lifetime) {
        if (!Double.isFinite(age) || !Double.isFinite(lifetime) || lifetime <= 0 || age < 0 || age >= lifetime) return 0;
        float remaining = (float) (1 - age / lifetime);
        return remaining * remaining;
    }

    static float distanceStrength(double distanceSquared, double radius) {
        if (!Double.isFinite(distanceSquared) || !Double.isFinite(radius) || distanceSquared < 0 || radius <= 0) return 0;
        if (distanceSquared >= radius * radius) return 0;
        return (float) Math.pow(1 - Math.sqrt(distanceSquared) / radius, 2);
    }

    static float shake(double age, float strength, double frequency, double phase) {
        if (!Double.isFinite(age) || !Float.isFinite(strength) || !Double.isFinite(frequency) || !Double.isFinite(phase)) return 0;
        return (float) Math.sin(age * frequency + phase) * envelope(age, 10) * Math.max(0, Math.min(1, strength));
    }
}
