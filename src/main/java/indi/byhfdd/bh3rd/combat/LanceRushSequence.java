package indi.byhfdd.bh3rd.combat;

/** Server-owned charge, bounded movement window and ordinary-attack pulse cadence. */
public final class LanceRushSequence {

    public static final int CHARGE_TICKS = 12;
    public static final int RUSH_TICKS = 30;
    public static final int RECOVERY_TICKS = 6;
    public static final int MAX_CHARGE_TICKS = 100;
    public static final int MIN_STRIKE_INTERVAL = 10;
    public static final int COOLDOWN_TICKS = 100;
    public static final double SPEED = .46D;

    public static final byte CHARGING = 0;
    public static final byte RUSHING = 1;
    public static final byte FINISHED = 2;
    public static final byte CANCELED = 3;

    private final long startedAt;
    private long releasedAt = Long.MIN_VALUE;
    private long lastStrikeAt = Long.MIN_VALUE;
    private byte phase = CHARGING;

    public LanceRushSequence(long now) { startedAt = now; }

    public boolean release(long now) {
        if (phase != CHARGING) return false;
        long age = now - startedAt;
        if (age < CHARGE_TICKS || age >= MAX_CHARGE_TICKS) {
            cancel();
            return false;
        }
        releasedAt = now;
        phase = RUSHING;
        return true;
    }

    /** Finish before the caller moves or deals damage at the first tick outside the rush window. */
    public void advance(long now) {
        if (ended()) return;
        if (now < startedAt || (releasedAt != Long.MIN_VALUE && now < releasedAt)) {
            cancel();
        } else if (phase == CHARGING && now - startedAt >= MAX_CHARGE_TICKS) {
            cancel();
        } else if (phase == RUSHING && now - releasedAt >= RUSH_TICKS) {
            phase = FINISHED;
        }
    }

    /** A spent attack CD delays only the next pulse; it never cancels the ongoing charge movement. */
    public boolean pollStrike(long now, boolean nativeAttackReady) {
        advance(now);
        if (phase != RUSHING || !nativeAttackReady) return false;
        if (lastStrikeAt != Long.MIN_VALUE && now - lastStrikeAt < MIN_STRIKE_INTERVAL) return false;
        lastStrikeAt = now;
        return true;
    }

    public void cancel() { phase = CANCELED; }
    public byte phase() { return phase; }
    public boolean hasRushed() { return releasedAt != Long.MIN_VALUE; }
    public boolean ended() { return phase == FINISHED || phase == CANCELED; }
}
