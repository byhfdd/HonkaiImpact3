package indi.byhfdd.bh3rd.combat;

/** One player's server-owned active window followed by recovery; weapon changes never create a new clock. */
public final class KatanaEnchantSequence {

    public static final int ACTIVE_TICKS = 200;
    public static final int COOLDOWN_TICKS = 300;

    private boolean active;
    private long activeUntil;
    private long readyAt;

    public boolean activate(long now) {
        advance(now);
        if (now < 0 || active || now < readyAt) return false;
        active = true;
        activeUntil = now + ACTIVE_TICKS;
        readyAt = activeUntil + COOLDOWN_TICKS;
        return true;
    }

    /** Early interruption starts recovery once. Natural expiry retains its scheduled recovery deadline. */
    public void finish(long now) {
        advance(now);
        if (!active) return;
        active = false;
        activeUntil = now;
        readyAt = now + COOLDOWN_TICKS;
    }

    public void advance(long now) {
        if (active && now >= activeUntil) active = false;
    }

    public boolean isActive(long now) { advance(now); return active; }

    public int activeTicks(long now) {
        advance(now);
        return active ? (int) Math.min(ACTIVE_TICKS, Math.max(0, activeUntil - now)) : 0;
    }

    public int cooldownTicks(long now) {
        advance(now);
        return active ? 0 : (int) Math.min(COOLDOWN_TICKS, Math.max(0, readyAt - now));
    }

    public boolean isReady(long now) { return !isActive(now) && now >= readyAt; }
}
