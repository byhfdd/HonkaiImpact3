package indi.byhfdd.bh3rd.client.animation;

import indi.byhfdd.bh3rd.combat.GreatswordSlamSequence;

/** Camera-space keyframes for the greatsword's deliberate lift, accelerating drop and heavy recovery. */
public final class GreatswordSlamMotion {

    public static final int CHARGE_TICKS = GreatswordSlamSequence.CHARGE_TICKS;
    public static final int IMPACT_TICKS = GreatswordSlamSequence.IMPACT_TICKS;
    public static final int ACTION_TICKS = GreatswordSlamSequence.ACTION_TICKS;
    public static final int CANCEL_TICKS = 5;

    private static final float DRAW_BACK_TICKS = 5.0f;
    private static final float DROP_START = 2.25f;
    private static final float IMPACT_HOLD_END = 10.0f;
    private static final float RECOVERY_START = 13.0f;

    private static final MeleePose DRAW_BACK = new MeleePose(-.24f, .20f, .12f, -24, 12, -14);
    private static final MeleePose RAISED = new MeleePose(-.48f, .50f, .14f, 34, -4, -27);
    private static final MeleePose WIND_UP = new MeleePose(-.48f, .62f, .23f, 52, -4, -27);
    private static final MeleePose CONTACT = new MeleePose(-.42f, -.46f, -.48f, -132, 2, -23);
    private static final MeleePose FOLLOW_THROUGH = new MeleePose(-.42f, -.50f, -.42f, -138, 2, -23);

    private GreatswordSlamMotion() {}

    public static MeleePose charge(double age, MeleePose start) {
        if (!Double.isFinite(age)) return MeleePose.ZERO;
        if (age <= 0) return start;
        if (age < DRAW_BACK_TICKS) return blend(start, DRAW_BACK, age / DRAW_BACK_TICKS);
        if (age < CHARGE_TICKS) {
            return blend(DRAW_BACK, RAISED, (age - DRAW_BACK_TICKS) / (CHARGE_TICKS - DRAW_BACK_TICKS));
        }
        // A small continuous pulse conveys sustained weight without shaking the actual camera or player.
        float pulse = (float) Math.sin((age - CHARGE_TICKS) * .34);
        float breath = (float) Math.sin((age - CHARGE_TICKS) * .17);
        return new MeleePose(RAISED.x, RAISED.y + breath * .009f, RAISED.z,
            RAISED.pitch + pulse * .65f, RAISED.yaw, RAISED.roll + breath * .35f);
    }

    public static MeleePose release(double age, MeleePose start) {
        if (!Double.isFinite(age)) return MeleePose.ZERO;
        if (age <= 0) return start;
        if (age < DROP_START) return blend(start, WIND_UP, age / DROP_START);
        if (age < IMPACT_TICKS) {
            float progress = (float) ((age - DROP_START) / (IMPACT_TICKS - DROP_START));
            // Accelerate into contact. This is intentionally different from the slow, eased preparation.
            float accelerated = progress * progress * progress;
            return MeleePose.interpolate(WIND_UP, CONTACT, accelerated);
        }
        if (age < IMPACT_HOLD_END) return CONTACT;
        if (age < RECOVERY_START) {
            return blend(CONTACT, FOLLOW_THROUGH,
                (age - IMPACT_HOLD_END) / (RECOVERY_START - IMPACT_HOLD_END));
        }
        return blend(FOLLOW_THROUGH, MeleePose.ZERO,
            (age - RECOVERY_START) / (ACTION_TICKS - RECOVERY_START));
    }

    public static MeleePose cancel(double age, MeleePose start) {
        if (!Double.isFinite(age)) return MeleePose.ZERO;
        return blend(start, MeleePose.ZERO, age / CANCEL_TICKS);
    }

    public static MeleeTrailFrame trail(double age, MeleePose releaseStart) {
        if (!Double.isFinite(age) || age <= DROP_START || age >= IMPACT_TICKS + 2.0) {
            return MeleeTrailFrame.EMPTY;
        }
        double end = Math.min(IMPACT_TICKS, age);
        double start = Math.max(DROP_START, end - 2.5);
        float fadeIn = (float) Math.min(1.0, (end - DROP_START) / 1.2);
        float fadeOut = age <= IMPACT_TICKS ? 1.0f : (float) ((IMPACT_TICKS + 2.0 - age) / 2.0);
        MeleePose[] poses = new MeleePose[12];
        for (int index = 0; index < poses.length; index++) {
            poses[index] = release(start + (end - start) * index / (poses.length - 1), releaseStart);
        }
        // Four identifies the golden slam ribbon, distinct from the ordinary three-strike combo.
        return new MeleeTrailFrame(poses, fadeIn * fadeOut, 4);
    }

    private static MeleePose blend(MeleePose start, MeleePose end, double amount) {
        return MeleeAnimation.interpolate(start, end, (float) Math.max(0.0, Math.min(1.0, amount)));
    }
}
