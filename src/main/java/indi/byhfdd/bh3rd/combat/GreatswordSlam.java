package indi.byhfdd.bh3rd.combat;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import indi.byhfdd.bh3rd.network.GreatswordSlamNetwork;
import indi.byhfdd.bh3rd.network.GreatswordSlamNetwork.StateMessage;
import indi.byhfdd.bh3rd.weapon.SwordCore;
import indi.byhfdd.bh3rd.weapon.HammerCore;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import project.studio.manametalmod.MMM;
import project.studio.manametalmod.card.UseWeaponResult;
import project.studio.manametalmod.entity.nbt.ManaMetalModRoot;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Owns accepted casts on the server. A client can request an action, never a duration, target or damage. */
public final class GreatswordSlam {

    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> COOLDOWNS = new ConcurrentHashMap<>();
    private static volatile EntityPlayer clientPlayer;
    private static volatile boolean clientBusy;
    private long clock;

    public static boolean isBusy(EntityPlayer player) {
        return player.worldObj.isRemote ? player == clientPlayer && clientBusy
            : SESSIONS.containsKey(player.getUniqueID()) || LanceRush.isBusy(player);
    }

    public static void setClientBusy(EntityPlayer player, boolean busy) {
        clientPlayer = player;
        clientBusy = busy;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAttack(AttackEntityEvent event) {
        if (isBusy(event.entityPlayer)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (isBusy(event.entityPlayer)) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LanceRush.logout(event.player);
        Session session = SESSIONS.remove(event.player.getUniqueID());
        if (session != null) send(session, GreatswordSlamNetwork.CANCEL);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        clock++;
        for (int count = 0; count < 256; count++) {
            GreatswordSlamNetwork.Command command = GreatswordSlamNetwork.pollCommand();
            if (command == null) break;
            EntityPlayerMP player = command.player;
            ItemStack held = player.getHeldItem();
            boolean lance = held != null && held.getItem() instanceof HammerCore;
            if (SESSIONS.containsKey(player.getUniqueID())) {
                if (lance && command.message.action == GreatswordSlamNetwork.START) {
                    GreatswordSlamNetwork.reply(player, new StateMessage(player, GreatswordSlamNetwork.CANCEL,
                        command.message.sequence, player.rotationYaw, 0, GreatswordSlamNetwork.LANCE));
                } else handle(command);
            } else if (LanceRush.isBusy(player)) {
                if (!lance && command.message.action == GreatswordSlamNetwork.START) {
                    GreatswordSlamNetwork.reply(player, new StateMessage(player, GreatswordSlamNetwork.CANCEL,
                        command.message.sequence, player.rotationYaw, remaining(player)));
                } else LanceRush.handle(command, clock);
            } else if (lance) LanceRush.handle(command, clock);
            else handle(command);
        }
        Iterator<Map.Entry<UUID, Session>> iterator = SESSIONS.entrySet().iterator();
        while (iterator.hasNext()) {
            Session session = iterator.next().getValue();
            if (!session.isCurrent() || !MMM.canUpdate(session.player)
                || (!session.struck && !MeleeAttackRules.canAttack(session.player))) {
                iterator.remove();
                send(session, GreatswordSlamNetwork.CANCEL);
                continue;
            }
            if (session.sequence.advance(clock)) {
                session.struck = true;
                GreatswordSlamDamage.strike(session.player, session.weapon, session.yaw);
                session.world.playSoundEffect(session.player.posX, session.player.posY, session.player.posZ,
                    "manametalmod:hammer", 1.7F, .65F);
                session.world.playSoundEffect(session.player.posX, session.player.posY, session.player.posZ,
                    "random.explode", .65F, .65F);
                send(session, GreatswordSlamNetwork.IMPACT);
            }
            if (session.sequence.ended()) {
                iterator.remove();
                send(session, session.sequence.phase() == GreatswordSlamSequence.CANCELED
                    ? GreatswordSlamNetwork.CANCEL : GreatswordSlamNetwork.FINISH);
            }
        }
        COOLDOWNS.entrySet().removeIf(entry -> entry.getValue() <= clock);
        LanceRush.tick(clock);
    }

    private void handle(GreatswordSlamNetwork.Command command) {
        EntityPlayerMP player = command.player;
        GreatswordSlamNetwork.ControlMessage message = command.message;
        Session current = SESSIONS.get(player.getUniqueID());
        if (message.action == GreatswordSlamNetwork.START) {
            if (current != null) return;
            ItemStack held = player.getHeldItem();
            if (remaining(player) > 0 || !isOnline(player) || player instanceof FakePlayer
                || !player.onGround || player.openContainer != player.inventoryContainer || player.isUsingItem()
                || message.slot != player.inventory.currentItem || held == null || !(held.getItem() instanceof SwordCore)
                || !MMM.canUpdate(player) || !MeleeAttackRules.canAttack(player) || !canUseWeapon(player)) {
                GreatswordSlamNetwork.reply(player,
                    new StateMessage(player, GreatswordSlamNetwork.CANCEL, message.sequence, player.rotationYaw, remaining(player)));
                return;
            }
            Session session = new Session(player, held, message.sequence, clock);
            SESSIONS.put(player.getUniqueID(), session);
            send(session, GreatswordSlamNetwork.START);
        } else if (current != null && current.player == player && current.id == message.sequence
            && current.slot == message.slot) {
            if (message.action == GreatswordSlamNetwork.CANCEL) {
                // Interruption before impact cancels damage, but never refunds a committed skill's cooldown.
                if (!current.struck) {
                    SESSIONS.remove(player.getUniqueID());
                    send(current, GreatswordSlamNetwork.CANCEL);
                }
            } else if (current.sequence.phase() == GreatswordSlamSequence.CHARGING) {
                if (!current.isCurrent() || !MeleeAttackRules.canAttack(player) || !MMM.canUpdate(player)
                    || !current.sequence.release(clock)) {
                    SESSIONS.remove(player.getUniqueID());
                    send(current, GreatswordSlamNetwork.CANCEL);
                } else {
                    current.yaw = player.rotationYaw;
                    COOLDOWNS.put(player.getUniqueID(), clock + GreatswordSlamSequence.COOLDOWN_TICKS);
                    player.worldObj.playSoundEffect(player.posX, player.posY, player.posZ, "manametalmod:sword3", .9F, .65F);
                    send(current, GreatswordSlamNetwork.RELEASE);
                }
            }
        }
    }

    private int remaining(EntityPlayer player) {
        Long until = COOLDOWNS.get(player.getUniqueID());
        return until == null ? 0 : (int) Math.max(0, until - clock);
    }

    private void send(Session session, byte phase) {
        GreatswordSlamNetwork.broadcast(new StateMessage(session.player, phase, session.id, session.yaw, remaining(session.player)));
    }

    private static boolean isOnline(EntityPlayerMP player) {
        return player.worldObj != null && player.isEntityAlive()
            && player.worldObj.getPlayerEntityByName(player.getCommandSenderName()) == player;
    }

    private static boolean canUseWeapon(EntityPlayer player) {
        ManaMetalModRoot root = MMM.getEntityNBT(player);
        return root != null && root.carrer != null && MMM.playerCanUseWeapon(player, root) == UseWeaponResult.success;
    }

    private static final class Session {
        private final EntityPlayerMP player;
        private final ItemStack weapon;
        private final World world;
        private final int slot;
        private final int id;
        private final GreatswordSlamSequence sequence;
        private float yaw;
        private boolean struck;

        private Session(EntityPlayerMP player, ItemStack weapon, int id, long clock) {
            this.player = player; this.weapon = weapon; this.id = id;
            world = player.worldObj;
            slot = player.inventory.currentItem;
            yaw = player.rotationYaw;
            sequence = new GreatswordSlamSequence(clock);
        }

        private boolean isCurrent() {
            return isOnline(player) && player.worldObj == world && player.onGround
                && player.inventory.currentItem == slot && player.getHeldItem() == weapon
                && player.openContainer == player.inventoryContainer && !player.isUsingItem();
        }
    }
}
