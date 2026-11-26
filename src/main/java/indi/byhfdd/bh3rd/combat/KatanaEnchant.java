package indi.byhfdd.bh3rd.combat;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import indi.byhfdd.bh3rd.network.KatanaEnchantNetwork;
import indi.byhfdd.bh3rd.network.KatanaEnchantNetwork.StateMessage;
import indi.byhfdd.bh3rd.weapon.KatanaCore;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import project.studio.manametalmod.MMM;
import project.studio.manametalmod.card.UseWeaponResult;
import project.studio.manametalmod.core.CareerCore;
import project.studio.manametalmod.entity.nbt.ManaMetalModRoot;
import project.studio.manametalmod.manor.ManorPermission;
import project.studio.manametalmod.manor.ManorPermissionType;
import project.studio.manametalmod.potion.PotionEffectM3;
import project.studio.manametalmod.potion.PotionM3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/** Timed mode bound to the held katana; cooldown belongs to the player rather than a weapon stack. */
public final class KatanaEnchant {

    public static final int MAX_ACTIVE_SLASHES = 64;
    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, KatanaEnchantSequence> TIMINGS = new ConcurrentHashMap<>();
    private static final Map<UUID, List<EntityKatanaSlash>> SLASHES = new ConcurrentHashMap<>();
    private static final Map<EntityPlayer, ClientState> CLIENT_STATES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final int[] STYLES = { 0, 2, 1, 3 };
    private static long clock;

    public static boolean isEnchanted(EntityPlayer player) {
        if (player == null || player.worldObj == null) return false;
        if (player.worldObj.isRemote) {
            ClientState state = CLIENT_STATES.get(player);
            if (state == null) return false;
            ItemStack held = player.getHeldItem();
            boolean current = player.isEntityAlive() && state.world == player.worldObj
                && state.slot == player.inventory.currentItem && held != null && held.getItem() == state.item
                && player.ticksExisted >= state.receivedAt && player.ticksExisted < state.expiresAt;
            if (!current) CLIENT_STATES.remove(player);
            return current;
        }
        Session session = SESSIONS.get(player.getUniqueID());
        return session != null && session.player == player && session.isCurrent() && session.timing.isActive(clock);
    }

    public static void setClientState(EntityPlayer player, boolean enabled) {
        setClientState(player, enabled, enabled ? KatanaEnchantSequence.ACTIVE_TICKS : 0);
    }

    public static void setClientState(EntityPlayer player, boolean enabled, int activeTicks) {
        if (player == null) return;
        ItemStack held = player.getHeldItem();
        if (enabled && activeTicks > 0 && player.worldObj != null && player.worldObj.isRemote && held != null
            && held.getItem() instanceof KatanaCore) CLIENT_STATES.put(player, new ClientState(player, held, activeTicks));
        else CLIENT_STATES.remove(player);
    }

    public static void clearClientStates() { CLIENT_STATES.clear(); }

    /** Deliberately excludes the normal attack-speed counter: firing has no ordinary-attack CD. */
    public static boolean canAct(EntityPlayer player) {
        return validWeaponState(player) && !player.isUsingItem();
    }

    private static boolean validWeaponState(EntityPlayer player) {
        if (player == null || player.worldObj == null || player instanceof FakePlayer || !player.isEntityAlive()
            || !MMM.canUpdate(player) || PotionEffectM3.isPotion(player, PotionM3.potionPlayerDef)
            || !ManorPermission.playerHasManorPermission(player, ManorPermissionType.DAMAGE_ENTITY)) return false;
        ItemStack held = player.getHeldItem();
        if (held == null || !(held.getItem() instanceof KatanaCore)) return false;
        ManaMetalModRoot root = MMM.getEntityNBT(player);
        return root != null && root.carrer != null && CareerCore.getPlayerCarrer(root) == CareerCore.Samurai
            && MMM.playerCanUseWeapon(player, root) == UseWeaponResult.success;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAttack(AttackEntityEvent event) {
        if (isEnchanted(event.entityPlayer)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.action == PlayerInteractEvent.Action.LEFT_CLICK_BLOCK && isEnchanted(event.entityPlayer)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        List<EntityKatanaSlash> shots = SLASHES.remove(event.player.getUniqueID());
        if (shots != null) for (EntityKatanaSlash shot : shots) shot.setDead();
        interrupt(event.player.getUniqueID());
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        interrupt(event.player.getUniqueID());
        sync(event.player);
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        interrupt(event.player.getUniqueID());
        sync(event.player);
    }

    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        interrupt(event.player.getUniqueID());
        sync(event.player);
    }

    @SubscribeEvent
    public void onStartTracking(net.minecraftforge.event.entity.player.PlayerEvent.StartTracking event) {
        if (!(event.entityPlayer instanceof EntityPlayerMP) || !(event.target instanceof EntityPlayerMP)) return;
        EntityPlayerMP target = (EntityPlayerMP) event.target;
        Session session = SESSIONS.get(target.getUniqueID());
        if (session != null && session.isCurrent() && session.timing.isActive(clock) && validWeaponState(target)) {
            KatanaEnchantNetwork.reply((EntityPlayerMP) event.entityPlayer, message(target, session.slot, true));
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        clock++;
        for (Map.Entry<UUID, Session> entry : SESSIONS.entrySet()) {
            Session session = entry.getValue();
            if (!session.timing.isActive(clock) || !session.isCurrent()
                || !validWeaponState(session.player) || GreatswordSlam.isBusy(session.player)) {
                if (SESSIONS.remove(entry.getKey(), session)) {
                    session.timing.finish(clock);
                    publish(session, false, false, 0);
                }
            }
        }
        for (Iterator<Map.Entry<UUID, List<EntityKatanaSlash>>> iterator = SLASHES.entrySet().iterator(); iterator.hasNext();) {
            List<EntityKatanaSlash> shots = iterator.next().getValue();
            shots.removeIf(KatanaEnchant::pruneSlash);
            if (shots.isEmpty()) iterator.remove();
        }
        for (int count = 0; count < 512; count++) {
            KatanaEnchantNetwork.Command command = KatanaEnchantNetwork.pollCommand();
            if (command == null) break;
            handle(command);
        }
        TIMINGS.entrySet().removeIf(entry -> entry.getValue().isReady(clock) && !SESSIONS.containsKey(entry.getKey()));
    }

    private static void handle(KatanaEnchantNetwork.Command command) {
        EntityPlayerMP player = command.player;
        int slot = command.message.slot;
        if (!isOnline(player) || slot != player.inventory.currentItem) return;
        Session session = SESSIONS.get(player.getUniqueID());
        if (command.message.action == KatanaEnchantNetwork.TOGGLE) {
            if (session != null) {
                SESSIONS.remove(player.getUniqueID());
                session.timing.finish(clock);
                publish(session, false, false, 0);
            } else if (player.openContainer == player.inventoryContainer && canAct(player) && !GreatswordSlam.isBusy(player)) {
                KatanaEnchantSequence timing = TIMINGS.computeIfAbsent(player.getUniqueID(), ignored -> new KatanaEnchantSequence());
                if (!timing.activate(clock)) {
                    KatanaEnchantNetwork.reply(player, message(player, slot, false));
                    return;
                }
                session = new Session(player, timing);
                SESSIONS.put(player.getUniqueID(), session);
                publish(session, true, false, 0);
            } else KatanaEnchantNetwork.reply(player, message(player, slot, false));
            return;
        }
        if (session == null || !session.timing.isActive(clock) || !session.isCurrent() || !canAct(player) || GreatswordSlam.isBusy(player)
            || player.openContainer != player.inventoryContainer || player.inventory.getItemStack() != null) return;
        List<EntityKatanaSlash> shots = SLASHES.computeIfAbsent(player.getUniqueID(), ignored -> new ArrayList<>());
        shots.removeIf(KatanaEnchant::pruneSlash);
        // This is a live-entity resource bound, not a cadence timer; multiple clicks in one tick are accepted.
        if (shots.size() >= MAX_ACTIVE_SLASHES) return;
        int style = styleForShot(session.shot++);
        EntityKatanaSlash slash = new EntityKatanaSlash(player.worldObj, player, session.weapon, style);
        if (slash.isDead || !player.worldObj.spawnEntityInWorld(slash)) return;
        shots.add(slash);
        player.swingItem();
        player.worldObj.playSoundEffect(player.posX, player.posY + 1, player.posZ, "manametalmod:sword3", .42F, 1.15F + style * .07F);
        publish(session, true, true, style);
    }

    static int styleForShot(int shot) { return STYLES[Math.floorMod(shot, STYLES.length)]; }

    private static boolean pruneSlash(EntityKatanaSlash slash) {
        if (slash.isDead) return true;
        Entity owner = slash.worldObj == null ? null : slash.worldObj.getEntityByID(slash.getOwnerId());
        if (!(owner instanceof EntityPlayerMP) || !isOnline((EntityPlayerMP) owner)
            || owner.worldObj != slash.worldObj
            || !slash.worldObj.getChunkProvider().chunkExists(MathHelper.floor_double(slash.posX) >> 4,
                MathHelper.floor_double(slash.posZ) >> 4)) {
            slash.setDead();
            return true;
        }
        return false;
    }

    private static boolean isOnline(EntityPlayerMP player) {
        return player != null && player.worldObj != null && player.isEntityAlive()
            && player.worldObj.getPlayerEntityByName(player.getCommandSenderName()) == player;
    }

    private static void publish(Session session, boolean enabled, boolean pulse, int style) {
        StateMessage message = message(session.player, session.slot, enabled);
        message.pulse = pulse;
        message.style = style;
        KatanaEnchantNetwork.broadcast(session.player, message);
    }

    private static void interrupt(UUID playerId) {
        Session session = SESSIONS.remove(playerId);
        if (session != null) {
            session.timing.finish(clock);
            publish(session, false, false, 0);
        }
    }

    private static void sync(EntityPlayer player) {
        if (player instanceof EntityPlayerMP) {
            KatanaEnchantNetwork.reply((EntityPlayerMP) player, message((EntityPlayerMP) player, player.inventory.currentItem, false));
        }
    }

    private static StateMessage message(EntityPlayerMP player, int slot, boolean enabled) {
        KatanaEnchantSequence timing = TIMINGS.get(player.getUniqueID());
        int active = enabled && timing != null ? timing.activeTicks(clock) : 0;
        int cooldown = timing == null ? 0 : timing.cooldownTicks(clock);
        return new StateMessage(player, slot, active > 0, active, active > 0 ? 0 : cooldown);
    }

    private static final class Session {
        private final EntityPlayerMP player;
        private final ItemStack weapon;
        private final World world;
        private final int slot;
        private final KatanaEnchantSequence timing;
        private int shot;
        private Session(EntityPlayerMP player, KatanaEnchantSequence timing) {
            this.player = player; weapon = player.getHeldItem(); world = player.worldObj; slot = player.inventory.currentItem;
            this.timing = timing;
        }
        private boolean isCurrent() {
            return isOnline(player) && player.worldObj == world && player.getHeldItem() == weapon
                && player.inventory.currentItem == slot && weapon.getItem() instanceof KatanaCore;
        }
    }

    private static final class ClientState {
        private final World world;
        private final Item item;
        private final int slot;
        private final long receivedAt;
        private final long expiresAt;
        private ClientState(EntityPlayer player, ItemStack held, int activeTicks) {
            world = player.worldObj; item = held.getItem(); slot = player.inventory.currentItem;
            receivedAt = player.ticksExisted;
            expiresAt = receivedAt + Math.min(KatanaEnchantSequence.ACTIVE_TICKS, activeTicks);
        }
    }
}
