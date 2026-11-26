package indi.byhfdd.bh3rd.combat;

/** Server-owned timing: a release can create exactly one impact, followed by recovery. */
public final class GreatswordSlamSequence {

    public static final int CHARGE_TICKS = 16;
    public static final int IMPACT_TICKS = 7;
    public static final int ACTION_TICKS = 24;
    public static final int MAX_CHARGE_TICKS = 100;
    public static final int COOLDOWN_TICKS = 160;
    public static final byte CHARGING = 0;
    public static final byte RELEASED = 1;
    public static final byte FINISHED = 2;
    public static final byte CANCELED = 3;

    private final long startedAt;
    private long releasedAt;
    private byte phase = CHARGING;
    private boolean impacted;

    public GreatswordSlamSequence(long now) { startedAt = now; }

    public boolean release(long now) {
        if (phase != CHARGING) return false;
        long held = now - startedAt;
        if (held < CHARGE_TICKS || held >= MAX_CHARGE_TICKS) {
            cancel();
            return false;
        }
        releasedAt = now;
        phase = RELEASED;
        return true;
    }

    /** Returns true only on the frame that applies damage, even if advance is called repeatedly. */
    public boolean advance(long now) {
        if (now < startedAt || (phase == CHARGING && now - startedAt >= MAX_CHARGE_TICKS)) cancel();
        if (phase != RELEASED) return false;
        long age = now - releasedAt;
        if (age >= ACTION_TICKS) {
            phase = FINISHED;
            return false;
        }
        if (!impacted && age >= IMPACT_TICKS) {
            impacted = true;
            return true;
        }
        return false;
    }

    public void cancel() { phase = CANCELED; }

    public byte phase() { return phase; }

    public boolean ended() { return phase == FINISHED || phase == CANCELED; }
}
