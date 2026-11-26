package indi.byhfdd.bh3rd.client.animation;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.combat.GreatswordSlamSequence;
import indi.byhfdd.bh3rd.weapon.SwordCore;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/** Main-thread visual playback, started only by accepted skill state messages. */
@SideOnly(Side.CLIENT)
public final class GreatswordSlamAnimation {

    private static final Map<EntityLivingBase, State> STATES = new WeakHashMap<>();
    private static final int CHARGING = 0;
    private static final int RELEASING = 1;
    private static final int CANCELING = 2;

    private GreatswordSlamAnimation() {}

    public static void start(EntityLivingBase entity) {
        if (!supports(entity)) return;
        State previous = current(entity);
        MeleePose start = previous == null
            ? MeleeAnimations.INSTANCE.sample(entity, entity.getHeldItem(), MeleeStyle.STANDARD)
            : previous.sample(entity.ticksExisted);
        STATES.put(entity, new State(entity, start));
    }

    public static void release(EntityLivingBase entity) {
        if (!supports(entity)) return;
        State state = current(entity);
        if (state == null) {
            state = new State(entity, MeleePose.ZERO);
            state.phaseTime -= GreatswordSlamMotion.CHARGE_TICKS;
            STATES.put(entity, state);
        }
        if (state.phase == RELEASING) return;
        state.start = state.sample(entity.ticksExisted);
        state.phase = RELEASING;
        state.phaseTime = entity.ticksExisted;
    }

    public static void impact(EntityLivingBase entity) {
        if (!supports(entity)) return;
        State state = current(entity);
        if (state == null || state.phase != RELEASING) {
            release(entity);
            state = current(entity);
        }
        // Align the contact hold with the authoritative damage/impact message, independent of latency.
        if (state != null) state.phaseTime = entity.ticksExisted - GreatswordSlamMotion.IMPACT_TICKS;
    }

    public static void cancel(EntityLivingBase entity) {
        State state = current(entity);
        if (state == null || state.phase == CANCELING) return;
        state.start = state.sample(entity.ticksExisted);
        state.phase = CANCELING;
        state.phaseTime = entity.ticksExisted;
        state.wasSwinging = entity.isSwingInProgress;
        state.lastSwingTick = entity.swingProgressInt;
    }

    /** A fresh ordinary swing can interrupt cancellation, preserving the pose at its actual start tick. */
    static MeleePose takeCanceledPoseForAttack(EntityLivingBase entity) {
        State state = current(entity);
        if (state == null || state.phase != CANCELING) return null;
        boolean freshSwing = entity.isSwingInProgress
            && (!state.wasSwinging || entity.swingProgressInt < state.lastSwingTick);
        state.wasSwinging = entity.isSwingInProgress;
        state.lastSwingTick = entity.swingProgressInt;
        if (!freshSwing) return null;
        double beganAt = entity.ticksExisted - Math.max(0, entity.swingProgressInt);
        MeleePose pose = state.sample(beganAt);
        STATES.remove(entity);
        return pose;
    }

    public static boolean isActive(EntityLivingBase entity) { return current(entity) != null; }

    public static MeleePose sample(EntityLivingBase entity, float partialTicks) {
        State state = current(entity);
        return state == null ? MeleePose.ZERO : state.sample(now(entity, partialTicks));
    }

    public static MeleeTrailFrame sampleTrail(EntityLivingBase entity, float partialTicks) {
        State state = current(entity);
        return state == null || state.phase != RELEASING ? MeleeTrailFrame.EMPTY
            : GreatswordSlamMotion.trail(now(entity, partialTicks) - state.phaseTime, state.start);
    }

    /** Called once per client tick so off-screen actors cannot leave stale skill states behind. */
    public static void tick(World world) {
        Iterator<Map.Entry<EntityLivingBase, State>> iterator = STATES.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<EntityLivingBase, State> entry = iterator.next();
            if (entry.getKey().worldObj != world || !entry.getValue().isCurrent(entry.getKey())) iterator.remove();
        }
    }

    private static State current(EntityLivingBase entity) {
        State state = STATES.get(entity);
        if (state != null && !state.isCurrent(entity)) {
            STATES.remove(entity);
            return null;
        }
        return state;
    }

    private static boolean supports(EntityLivingBase entity) {
        if (entity == null || !entity.isEntityAlive() || entity.worldObj == null) return false;
        ItemStack held = entity.getHeldItem();
        return held != null && held.getItem() instanceof SwordCore && !MeleeAnimations.isUsingItem(entity);
    }

    private static int slot(EntityLivingBase entity) {
        return entity instanceof EntityPlayer ? ((EntityPlayer) entity).inventory.currentItem : -1;
    }

    private static double now(EntityLivingBase entity, float partialTicks) {
        return entity.ticksExisted + (Double.isFinite(partialTicks) ? Math.max(0, Math.min(1, partialTicks)) : 0.0);
    }

    private static final class State {
        private final Item item;
        private final int slot;
        private final World world;
        private final int created;
        private int phase = CHARGING;
        private double phaseTime;
        private MeleePose start;
        private boolean wasSwinging;
        private int lastSwingTick;

        private State(EntityLivingBase entity, MeleePose start) {
            item = entity.getHeldItem().getItem();
            slot = slot(entity);
            world = entity.worldObj;
            created = entity.ticksExisted;
            phaseTime = created;
            this.start = start;
        }

        private boolean isCurrent(EntityLivingBase entity) {
            if (!supports(entity) || entity.worldObj != world || entity.ticksExisted < created
                || entity.getHeldItem().getItem() != item || slot(entity) != slot) return false;
            double age = entity.ticksExisted - phaseTime;
            if (phase == RELEASING) return age < GreatswordSlamMotion.ACTION_TICKS;
            if (phase == CANCELING) return age < GreatswordSlamMotion.CANCEL_TICKS;
            // Also bound charge visuals if an actor stops being tracked before a cancellation arrives.
            return age < GreatswordSlamSequence.MAX_CHARGE_TICKS + 20;
        }

        private MeleePose sample(double now) {
            if (phase == RELEASING) return GreatswordSlamMotion.release(now - phaseTime, start);
            if (phase == CANCELING) return GreatswordSlamMotion.cancel(now - phaseTime, start);
            return GreatswordSlamMotion.charge(now - phaseTime, start);
        }
    }
}
