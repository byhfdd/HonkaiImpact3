package indi.byhfdd.bh3rd.client.animation;

import indi.byhfdd.bh3rd.combat.LanceRushSequence;

/** A braced, forward-pointing shaft. Only a confirmed strike produces the larger thrust pulse. */
public final class LanceRushMotion {

    public static final int CHARGE_TICKS = LanceRushSequence.CHARGE_TICKS;
    public static final int RUSH_TICKS = LanceRushSequence.RUSH_TICKS;
    public static final int RECOVERY_TICKS = LanceRushSequence.RECOVERY_TICKS;
    private static final double LEVEL_TICKS = 2.5;
    private static final double PULSE_TICKS = 6;
    private static final MeleePose BRACED = new MeleePose(-.26f, .12f, .17f, -83, 4, -5);
    private static final MeleePose FORWARD = new MeleePose(-.28f, .12f, -.29f, -90, 1, -3);

    private LanceRushMotion() {}

    public static MeleePose charge(double age, MeleePose start) {
        if (!Double.isFinite(age)) return MeleePose.ZERO;
        return blend(start, BRACED, age / CHARGE_TICKS);
    }

    public static MeleePose rush(double age, MeleePose start, double pulseAge) {
        if (!Double.isFinite(age)) return MeleePose.ZERO;
        if (age <= 0) return start;
        if (age < LEVEL_TICKS) return blend(start, FORWARD, age / LEVEL_TICKS);
        float pulse = pulse(pulseAge);
        float vibration = (float) (Math.sin((age - LEVEL_TICKS) * 1.2) * .007);
        return new MeleePose(FORWARD.x, FORWARD.y + vibration,
            FORWARD.z - pulse * .26f, FORWARD.pitch + pulse * .6f,
            FORWARD.yaw, FORWARD.roll);
    }

    public static MeleePose recover(double age, MeleePose start) {
        if (!Double.isFinite(age)) return MeleePose.ZERO;
        return blend(start, MeleePose.ZERO, age / RECOVERY_TICKS);
    }

    /** A fixed world-space thrust must move oppositely to a later camera turn. */
    public static MeleePose aim(MeleePose pose, float viewYaw, float castYaw, double age) {
        if (!Float.isFinite(viewYaw) || !Float.isFinite(castYaw) || !Double.isFinite(age)) return pose;
        double difference = ((viewYaw - (double) castYaw) % 360 + 540) % 360 - 180;
        float offset = (float) Math.max(-65, Math.min(65, difference)) * ease(age / LEVEL_TICKS);
        return new MeleePose(pose.x, pose.y, pose.z, pose.pitch, pose.yaw + offset, pose.roll);
    }

    public static float pulse(double age) {
        if (!Double.isFinite(age) || age <= 0 || age >= PULSE_TICKS) return 0;
        if (age < 1) return ease(age);
        if (age < 2) return 1;
        return 1 - ease((age - 2) / (PULSE_TICKS - 2));
    }

    public static MeleeTrailFrame trail(double rushAge, MeleePose start, double pulseAge) {
        if (!Double.isFinite(rushAge) || !Double.isFinite(pulseAge) || rushAge < LEVEL_TICKS
            || pulseAge <= 0 || pulseAge >= 2.8) return MeleeTrailFrame.EMPTY;
        MeleePose[] poses = new MeleePose[8];
        double oldest = Math.max(0, pulseAge - .9);
        for (int i = 0; i < poses.length; i++) {
            double sampleAge = oldest + (pulseAge - oldest) * i / (poses.length - 1);
            poses[i] = rush(rushAge - pulseAge + sampleAge, start, sampleAge);
        }
        float opacity = (float) Math.min(1, pulseAge * 2) * (float) Math.min(1, (2.8 - pulseAge) / .8);
        return new MeleeTrailFrame(poses, opacity * .75f, 5);
    }

    private static float ease(double progress) {
        double t = Math.max(0, Math.min(1, progress));
        return (float) (t * t * t * (t * (t * 6 - 15) + 10));
    }

    private static MeleePose blend(MeleePose start, MeleePose end, double progress) {
        return MeleePose.interpolate(start, end, ease(progress));
    }
}
