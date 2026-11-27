package indi.byhfdd.bh3rd.combat;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import indi.byhfdd.bh3rd.network.DaggerDashNetwork;
import indi.byhfdd.bh3rd.network.DaggerDashNetwork.Request;
import indi.byhfdd.bh3rd.network.ServerCommandQueue;
import indi.byhfdd.bh3rd.network.ServerPlayers;
import indi.byhfdd.bh3rd.weapon.DaggerCore;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Main-thread skill window, input recovery and cooldown. The client supplies only the button and slot. */
public final class DaggerDash {

    public static final int ACTIVE_TICKS = 160;
    public static final int COOLDOWN_TICKS = 240;
    private static final int DASH_RECOVERY_TICKS = 7;
    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> COOLDOWNS = new ConcurrentHashMap<>();
    private static volatile long clock;

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAttack(AttackEntityEvent event) {
        if (findSession(event.entityPlayer) != null) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.action == PlayerInteractEvent.Action.LEFT_CLICK_BLOCK && findSession(event.entityPlayer) != null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        clock++;
        Iterator<Session> sessions = SESSIONS.values().iterator();
        while (sessions.hasNext()) {
            Session session = sessions.next();
            if (session.isCurrent() && clock < session.activeUntil && DaggerDashDamage.canUse(session.player)
                && !GreatswordSlam.isBusy(session.player)) continue;
            sessions.remove();
            startCooldown(session);
            if (ServerPlayers.isOnline(session.player)) sync(session.player);
        }
        COOLDOWNS.values().removeIf(readyAt -> readyAt <= clock);
        for (int i = 0; i < 256; i++) {
            ServerCommandQueue.Command<EntityPlayerMP, Request> command = DaggerDashNetwork.pollCommand();
            if (command == null) break;
            handle(command.player, command.message);
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) { interrupt(event.player, true); }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) { interrupt(event.player, false); }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) { interrupt(event.player, true); }

    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) { interrupt(event.player, true); }

    public static void resetServer() {
        clock = 0;
        SESSIONS.clear();
        COOLDOWNS.clear();
        DaggerDashNetwork.clearCommands();
    }

    private static void handle(EntityPlayerMP player, Request request) {
        if (!ServerPlayers.isOnline(player) || player.openContainer != player.inventoryContainer
            || player.inventory.getItemStack() != null || request.slot != player.inventory.currentItem) return;
        Session session = findSession(player);
        if (request.action == DaggerDashNetwork.TOGGLE) {
            if (session != null) {
                SESSIONS.remove(player.getUniqueID());
                startCooldown(session);
            } else if (remainingCooldown(player) == 0 && !player.isUsingItem()
                && !GreatswordSlam.isBusy(player) && DaggerDashDamage.canUse(player)) {
                SESSIONS.put(player.getUniqueID(), new Session(player));
                player.worldObj.playSoundEffect(player.posX, player.posY, player.posZ, "random.orb", .45F, 1.65F);
            }
            sync(player);
        } else if (session != null && clock >= session.nextDash && !player.isUsingItem()
            && !GreatswordSlam.isBusy(player) && DaggerDashDamage.canUse(player)) {
            dash(session);
        }
    }

    private static void dash(Session session) {
        EntityPlayerMP player = session.player;
        float yaw = player.rotationYaw;
        DaggerDashMovement.Result movement = DaggerDashMovement.plan(player, yaw);
        if (movement == null) return;

        session.nextDash = clock + DASH_RECOVERY_TICKS;
        double startX = player.posX;
        double startY = player.boundingBox.minY;
        double startZ = player.posZ;
        if (movement.dx != 0 || movement.dz != 0) {
            player.motionX = 0;
            player.motionZ = 0;
            player.playerNetServerHandler.setPlayerLocation(startX + movement.dx, player.posY, startZ + movement.dz,
                yaw, player.rotationPitch);
        }
        boolean hit = movement.target != null && DaggerDashDamage.hit(player, session.weapon, movement.target);
        player.worldObj.playSoundEffect(startX, startY + 1, startZ, "manametalmod:sword3", .55F, 1.45F);
        if (hit) {
            player.worldObj.playSoundEffect(player.posX, startY + 1, player.posZ, "random.anvil_land", .30F, 1.7F);
        }
        DaggerDashNetwork.sendBurst(new DaggerDashNetwork.Burst(player, startX, startY, startZ, yaw, hit));
    }

    private static Session findSession(EntityPlayer player) {
        if (!(player instanceof EntityPlayerMP)) return null;
        Session session = SESSIONS.get(player.getUniqueID());
        return session != null && session.player == player && session.isCurrent() && clock < session.activeUntil
            ? session : null;
    }

    private static void startCooldown(Session session) {
        COOLDOWNS.put(session.player.getUniqueID(), Math.min(clock, session.activeUntil) + COOLDOWN_TICKS);
    }

    private static int remainingCooldown(EntityPlayerMP player) {
        return (int) Math.max(0, COOLDOWNS.getOrDefault(player.getUniqueID(), 0L) - clock);
    }

    private static void interrupt(EntityPlayer player, boolean sendState) {
        if (!(player instanceof EntityPlayerMP)) return;
        EntityPlayerMP serverPlayer = (EntityPlayerMP) player;
        DaggerDashNetwork.discardCommands(serverPlayer);
        Session session = SESSIONS.remove(player.getUniqueID());
        if (session != null) startCooldown(session);
        if (sendState) sync(serverPlayer);
    }

    private static void sync(EntityPlayerMP player) {
        Session session = findSession(player);
        int active = session == null ? 0 : (int) (session.activeUntil - clock);
        int cooldown = active == 0 ? remainingCooldown(player) : 0;
        DaggerDashNetwork.sendState(player, new DaggerDashNetwork.State(player, player.inventory.currentItem, active, cooldown));
    }

    private static final class Session {
        private final EntityPlayerMP player;
        private final ItemStack weapon;
        private final World world;
        private final int slot;
        private final long activeUntil = clock + ACTIVE_TICKS;
        private long nextDash = clock;

        private Session(EntityPlayerMP player) {
            this.player = player;
            weapon = player.getHeldItem();
            world = player.worldObj;
            slot = player.inventory.currentItem;
        }

        private boolean isCurrent() {
            return ServerPlayers.isOnline(player) && player.worldObj == world && player.inventory.currentItem == slot
                && player.getHeldItem() == weapon && weapon != null && weapon.getItem() instanceof DaggerCore;
        }
    }
}
