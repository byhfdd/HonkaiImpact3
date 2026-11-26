package indi.byhfdd.bh3rd.client.animation;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.combat.LanceRushSequence;
import indi.byhfdd.bh3rd.weapon.HammerCore;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import java.util.Map;
import java.util.WeakHashMap;

/** Accepted knight-lance visuals; movement and damage remain entirely on the server. */
@SideOnly(Side.CLIENT)
public final class LanceRushAnimation {

    private static final int CHARGE = 0;
    private static final int RUSH = 1;
    private static final int RECOVER = 2;
    private static final Map<EntityLivingBase, State> STATES = new WeakHashMap<>();

    private LanceRushAnimation() {}

    public static void start(EntityLivingBase entity) {
        if (!supports(entity)) return;
        State prior = current(entity);
        MeleePose pose = prior == null
            ? MeleeAnimations.INSTANCE.sample(entity, entity.getHeldItem(), MeleeStyle.STANDARD)
            : prior.sample(entity.ticksExisted, entity.rotationYaw);
        STATES.put(entity, new State(entity, pose));
    }

    public static void release(EntityLivingBase entity) {
        if (entity != null) release(entity, entity.rotationYaw);
    }

    public static void release(EntityLivingBase entity, float yaw) {
        if (!supports(entity)) return;
        State state = current(entity);
        if (state == null) {
            state = new State(entity, MeleePose.ZERO);
            state.time -= LanceRushMotion.CHARGE_TICKS;
            STATES.put(entity, state);
        }
        if (state.phase == RUSH) return;
        state.start = state.sample(entity.ticksExisted, entity.rotationYaw);
        state.phase = RUSH;
        state.time = entity.ticksExisted;
        state.castYaw = Float.isFinite(yaw) ? yaw : entity.rotationYaw;
    }

    public static void pulse(EntityLivingBase entity) {
        if (!supports(entity)) return;
        State state = current(entity);
        if (state == null || state.phase != RUSH) {
            release(entity);
            state = current(entity);
        }
        if (state != null) state.pulseTime = entity.ticksExisted;
    }

    public static void cancel(EntityLivingBase entity) {
        State state = current(entity);
        if (state == null || state.phase == RECOVER) return;
        state.start = state.sample(entity.ticksExisted, entity.rotationYaw);
        state.phase = RECOVER;
        state.time = entity.ticksExisted;
        state.wasSwinging = entity.isSwingInProgress;
        state.lastSwingTick = entity.swingProgressInt;
    }

    public static boolean isActive(EntityLivingBase entity) { return current(entity) != null; }

    public static MeleePose sample(EntityLivingBase entity, float partialTicks) {
        State state = current(entity);
        return state == null ? MeleePose.ZERO : state.sample(now(entity, partialTicks), entity.rotationYaw);
    }

    public static MeleeTrailFrame sampleTrail(EntityLivingBase entity, float partialTicks) {
        State state = current(entity);
        if (state == null || state.phase != RUSH) return MeleeTrailFrame.EMPTY;
        double now = now(entity, partialTicks);
        MeleeTrailFrame frame = LanceRushMotion.trail(now - state.time, state.start, now - state.pulseTime);
        for (int i = 0; i < frame.poses.length; i++) {
            frame.poses[i] = LanceRushMotion.aim(frame.poses[i], entity.rotationYaw, state.castYaw, now - state.time);
        }
        return frame;
    }

    /** Like the slam recovery, cancellation yields immediately to a newly accepted ordinary swing. */
    static MeleePose takeCanceledPoseForAttack(EntityLivingBase entity) {
        State state = current(entity);
        if (state == null || state.phase != RECOVER) return null;
        boolean fresh = entity.isSwingInProgress && (!state.wasSwinging || entity.swingProgressInt < state.lastSwingTick);
        state.wasSwinging = entity.isSwingInProgress;
        state.lastSwingTick = entity.swingProgressInt;
        if (!fresh) return null;
        MeleePose pose = state.sample(entity.ticksExisted - Math.max(0, entity.swingProgressInt), entity.rotationYaw);
        STATES.remove(entity);
        return pose;
    }

    public static void tick(World world) {
        STATES.entrySet().removeIf(entry -> entry.getKey().worldObj != world || !entry.getValue().valid(entry.getKey()));
    }

    private static State current(EntityLivingBase entity) {
        State state = STATES.get(entity);
        if (state != null && !state.valid(entity)) { STATES.remove(entity); return null; }
        return state;
    }

    private static boolean supports(EntityLivingBase entity) {
        if (entity == null || !entity.isEntityAlive() || entity.worldObj == null) return false;
        ItemStack held = entity.getHeldItem();
        return held != null && held.getItem() instanceof HammerCore && !MeleeAnimations.isUsingItem(entity);
    }

    private static int slot(EntityLivingBase entity) {
        return entity instanceof EntityPlayer ? ((EntityPlayer) entity).inventory.currentItem : -1;
    }

    private static double now(EntityLivingBase entity, float partialTicks) {
        return entity.ticksExisted + (Float.isFinite(partialTicks) ? Math.max(0, Math.min(1, partialTicks)) : 0);
    }

    private static final class State {
        private final Item item;
        private final int slot;
        private final World world;
        private final int created;
        private int phase = CHARGE;
        private double time;
        private double pulseTime = Double.NEGATIVE_INFINITY;
        private MeleePose start;
        private float castYaw;
        private boolean wasSwinging;
        private int lastSwingTick;

        private State(EntityLivingBase entity, MeleePose start) {
            item = entity.getHeldItem().getItem(); slot = slot(entity); world = entity.worldObj;
            created = entity.ticksExisted; time = created; this.start = start;
        }

        private boolean valid(EntityLivingBase entity) {
            if (!supports(entity) || entity.worldObj != world || entity.ticksExisted < created
                || entity.getHeldItem().getItem() != item || slot(entity) != slot) return false;
            double age = entity.ticksExisted - time;
            return age >= 0 && age < (phase == CHARGE ? LanceRushSequence.MAX_CHARGE_TICKS + 20
                : phase == RUSH ? LanceRushMotion.RUSH_TICKS + 10 : LanceRushMotion.RECOVERY_TICKS);
        }

        private MeleePose sample(double now, float yaw) {
            if (phase == RUSH) return LanceRushMotion.aim(
                LanceRushMotion.rush(now - time, start, now - pulseTime), yaw, castYaw, now - time);
            if (phase == RECOVER) return LanceRushMotion.recover(now - time, start);
            return LanceRushMotion.charge(now - time, start);
        }
    }
}
