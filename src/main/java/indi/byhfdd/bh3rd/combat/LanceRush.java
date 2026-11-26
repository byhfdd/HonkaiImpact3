package indi.byhfdd.bh3rd.combat;

import indi.byhfdd.bh3rd.network.GreatswordSlamNetwork;
import indi.byhfdd.bh3rd.network.GreatswordSlamNetwork.ControlMessage;
import indi.byhfdd.bh3rd.network.GreatswordSlamNetwork.StateMessage;
import indi.byhfdd.bh3rd.network.ServerPlayers;
import indi.byhfdd.bh3rd.weapon.HammerCore;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;
import project.studio.manametalmod.MMM;
import project.studio.manametalmod.card.UseWeaponResult;
import project.studio.manametalmod.entity.nbt.ManaMetalModRoot;
import project.studio.manametalmod.manor.ManorPermission;
import project.studio.manametalmod.manor.ManorPermissionType;
import project.studio.manametalmod.potion.PotionEffectM3;
import project.studio.manametalmod.potion.PotionM3;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Main-thread knight-lance SA: bounded forward motion and attacks gated by the native normal-attack CD. */
public final class LanceRush {

    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> COOLDOWNS = new ConcurrentHashMap<>();
    private static long currentClock;

    private LanceRush() {}

    public static boolean isBusy(EntityPlayer player) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote) return false;
        Session session = SESSIONS.get(player.getUniqueID());
        return session != null && session.player == player && session.world == player.worldObj;
    }

    /** Called by the common skill router, after it derives the skill from the held weapon/session. */
    static void handle(EntityPlayerMP player, ControlMessage message, long clock, boolean otherSkillActive) {
        currentClock = clock;
        Session current = SESSIONS.get(player.getUniqueID());
        if (message.action == GreatswordSlamNetwork.START) {
            if (current != null) return;
            ItemStack held = player.getHeldItem();
            if (otherSkillActive || remaining(player) > 0 || player instanceof FakePlayer || !isGrounded(player)
                || player.openContainer != player.inventoryContainer || player.isUsingItem()
                || message.slot != player.inventory.currentItem || held == null
                || !(held.getItem() instanceof HammerCore) || !Float.isFinite(player.rotationYaw)
                || !canAct(player) || !MeleeAttackRules.canAttack(player)) {
                GreatswordSlamNetwork.reply(player, packet(player, GreatswordSlamNetwork.CANCEL,
                    message.sequence, player.rotationYaw));
                return;
            }
            Session session = new Session(player, held, message.sequence, clock);
            SESSIONS.put(player.getUniqueID(), session);
            send(session, GreatswordSlamNetwork.START);
        } else if (current != null && current.player == player && current.id == message.sequence
            && current.slot == message.slot) {
            if (message.action == GreatswordSlamNetwork.CANCEL) {
                SESSIONS.remove(player.getUniqueID());
                stop(current);
                send(current, GreatswordSlamNetwork.CANCEL);
            } else if (current.sequence.phase() == LanceRushSequence.CHARGING) {
                if (!current.isCurrent() || !canAct(player) || !MeleeAttackRules.canAttack(player)
                    || !Float.isFinite(player.rotationYaw) || !current.sequence.release(clock)) {
                    SESSIONS.remove(player.getUniqueID());
                    stop(current);
                    send(current, GreatswordSlamNetwork.CANCEL);
                } else {
                    current.yaw = player.rotationYaw;
                    COOLDOWNS.put(player.getUniqueID(), clock + LanceRushSequence.COOLDOWN_TICKS);
                    player.worldObj.playSoundEffect(player.posX, player.posY, player.posZ,
                        "manametalmod:sword3", .8F, .85F);
                    send(current, GreatswordSlamNetwork.RELEASE);
                }
            }
        }
    }

    public static void tick(long clock) {
        currentClock = clock;
        Iterator<Map.Entry<UUID, Session>> iterator = SESSIONS.entrySet().iterator();
        while (iterator.hasNext()) {
            Session session = iterator.next().getValue();
            session.sequence.advance(clock);
            if (session.sequence.ended()) {
                iterator.remove();
                stop(session);
                send(session, session.sequence.phase() == LanceRushSequence.FINISHED
                    ? GreatswordSlamNetwork.FINISH : GreatswordSlamNetwork.CANCEL);
                continue;
            }
            if (!session.isCurrent() || !canAct(session.player)
                || (session.sequence.phase() == LanceRushSequence.CHARGING
                    && !MeleeAttackRules.canAttack(session.player))) {
                iterator.remove();
                stop(session);
                send(session, GreatswordSlamNetwork.CANCEL);
                continue;
            }
            if (session.sequence.phase() != LanceRushSequence.RUSHING) continue;
            // Movement remains ordinary, collision-checked physics; an unsafe step ends the rush.
            if (!LanceRushStrike.move(session.player, session.yaw, LanceRushSequence.SPEED)) {
                iterator.remove();
                stop(session);
                send(session, GreatswordSlamNetwork.FINISH);
                continue;
            }
            if (session.sequence.pollStrike(clock, MeleeAttackRules.canAttack(session.player))) {
                boolean hit = LanceRushStrike.strike(session.player, session.weapon, session.yaw);
                StateMessage pulse = packet(session.player, GreatswordSlamNetwork.IMPACT, session.id, session.yaw);
                pulse.hit = hit;
                GreatswordSlamNetwork.broadcast(pulse);
            }
        }
        COOLDOWNS.entrySet().removeIf(entry -> entry.getValue() <= clock);
    }

    static void resetServer() {
        SESSIONS.clear();
        COOLDOWNS.clear();
    }

    static void interrupt(EntityPlayer player) {
        Session session = SESSIONS.remove(player.getUniqueID());
        if (session == null || session.player != player) return;
        stop(session);
        send(session, GreatswordSlamNetwork.CANCEL);
    }

    private static int remaining(EntityPlayer player) {
        Long until = COOLDOWNS.get(player.getUniqueID());
        return until == null ? 0 : (int) Math.max(0, until - currentClock);
    }

    private static StateMessage packet(EntityPlayerMP player, byte phase, int sequence, float yaw) {
        return new StateMessage(player, phase, sequence, yaw, remaining(player), GreatswordSlamNetwork.LANCE);
    }

    private static void send(Session session, byte phase) {
        if (session.player.worldObj != session.world) return;
        GreatswordSlamNetwork.broadcast(packet(session.player, phase, session.id, session.yaw));
    }

    private static void stop(Session session) {
        if (!session.sequence.hasRushed() || session.player.worldObj != session.world) return;
        // Cancel only the momentum owned by this skill. Gravity, jumping and other vertical physics remain native.
        session.player.motionX = 0;
        session.player.motionZ = 0;
        session.player.velocityChanged = true;
        if (session.player.playerNetServerHandler != null) {
            session.player.playerNetServerHandler.sendPacket(new S12PacketEntityVelocity(session.player));
        }
    }

    private static boolean isGrounded(EntityPlayer player) {
        return player.onGround && !player.isInWater() && player.ridingEntity == null;
    }

    /** These conditions exclude attack cooldown, so one pulse's cooldown cannot interrupt the next movement tick. */
    private static boolean canAct(EntityPlayerMP player) {
        if (!MMM.canUpdate(player) || PotionEffectM3.isPotion(player, PotionM3.potionPlayerDef)
            || !ManorPermission.playerHasManorPermission(player, ManorPermissionType.DAMAGE_ENTITY)) return false;
        ManaMetalModRoot root = MMM.getEntityNBT(player);
        return root != null && root.carrer != null && MMM.playerCanUseWeapon(player, root) == UseWeaponResult.success;
    }

    private static final class Session {
        private final EntityPlayerMP player;
        private final ItemStack weapon;
        private final World world;
        private final int slot;
        private final int id;
        private final LanceRushSequence sequence;
        private float yaw;

        private Session(EntityPlayerMP player, ItemStack weapon, int id, long clock) {
            this.player = player;
            this.weapon = weapon;
            this.id = id;
            world = player.worldObj;
            slot = player.inventory.currentItem;
            yaw = player.rotationYaw;
            sequence = new LanceRushSequence(clock);
        }

        private boolean isCurrent() {
            return player.worldObj == world && ServerPlayers.isOnline(player) && isGrounded(player)
                && player.inventory.currentItem == slot && player.getHeldItem() == weapon
                && player.openContainer == player.inventoryContainer && !player.isUsingItem();
        }
    }
}
