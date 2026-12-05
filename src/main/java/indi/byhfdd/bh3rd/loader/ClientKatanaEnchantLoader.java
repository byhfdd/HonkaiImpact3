package indi.byhfdd.bh3rd.loader;

import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.client.effect.RenderKatanaSlash;
import indi.byhfdd.bh3rd.combat.EntityKatanaSlash;
import indi.byhfdd.bh3rd.combat.KatanaEnchant;
import indi.byhfdd.bh3rd.combat.WeaponSkillCareer;
import indi.byhfdd.bh3rd.combat.KatanaEnchantSequence;
import indi.byhfdd.bh3rd.network.ClientPacket;
import indi.byhfdd.bh3rd.network.KatanaEnchantNetwork;
import indi.byhfdd.bh3rd.weapon.KatanaCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.input.Keyboard;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** Each physical attack press produces one projectile request, independently of the vanilla held-attack loop. */
@SideOnly(Side.CLIENT)
public final class ClientKatanaEnchantLoader {
    private static boolean initialized;
    private final Set<EntityPlayer> observed = Collections.newSetFromMap(new WeakHashMap<EntityPlayer, Boolean>());
    private World world;
    private int ticks;
    private int activeUntil;
    private int cooldownUntil;

    private ClientKatanaEnchantLoader() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        RenderingRegistry.registerEntityRenderingHandler(EntityKatanaSlash.class, new RenderKatanaSlash());
        ClientKatanaEnchantLoader events = new ClientKatanaEnchantLoader();
        FMLCommonHandler.instance().bus().register(events);
        MinecraftForge.EVENT_BUS.register(events);
    }

    /** Called from the existing, rebindable weapon-SA key, only on its rising edge. */
    public static void toggle() {
        Minecraft mc = Minecraft.getMinecraft();
        if (!validInput(mc)) return;
        ItemStack held = mc.thePlayer.getHeldItem();
        if (held != null && held.getItem() instanceof KatanaCore) KatanaEnchantNetwork.toggle(mc.thePlayer.inventory.currentItem);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onMouse(MouseEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!validInput(mc) || !KatanaEnchant.isEnchanted(mc.thePlayer)
            || event.button - 100 != mc.gameSettings.keyBindAttack.getKeyCode()) return;
        if (event.buttonstate) fire(mc);
        // Prevent both the vanilla direct hit and its held-button auto-attack path.
        event.setCanceled(true);
        suppressAttack(mc);
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!validInput(mc) || !KatanaEnchant.isEnchanted(mc.thePlayer)) return;
        if (Keyboard.getEventKey() == mc.gameSettings.keyBindAttack.getKeyCode()) {
            if (Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent()) fire(mc);
            suppressAttack(mc);
        }
    }

    private static void fire(Minecraft mc) {
        if (!KatanaEnchant.canAct(mc.thePlayer)) return;
        KatanaEnchantNetwork.shoot(mc.thePlayer.inventory.currentItem);
        mc.thePlayer.swingItem();
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (world != mc.theWorld) {
            for (EntityPlayer player : observed) KatanaEnchant.setClientState(player, false);
            observed.clear();
            world = mc.theWorld;
            activeUntil = cooldownUntil = ticks;
            // Login/respawn receipts may already be queued when the new world is installed.
            // Preserve them here; the receiving connection and dimension are checked below.
            if (world == null) KatanaEnchantNetwork.clearStates();
        }
        if (world == null || mc.thePlayer == null || mc.getNetHandler() == null) {
            return;
        }
        if (!mc.isGamePaused()) ticks++;
        for (int count = 0; count < 256; count++) {
            ClientPacket<KatanaEnchantNetwork.StateMessage> pending = KatanaEnchantNetwork.pollState();
            if (pending == null) break;
            if (pending.connection != mc.getNetHandler() || pending.message.dimension != world.provider.dimensionId) continue;
            Entity entity = world.getEntityByID(pending.message.entityId);
            if (!(entity instanceof EntityPlayer)) continue;
            EntityPlayer player = (EntityPlayer) entity;
            if (pending.message.enabled && player == mc.thePlayer
                && player.inventory.currentItem != pending.message.slot) continue;
            boolean wasEnabled = KatanaEnchant.isEnchanted(player);
            KatanaEnchant.setClientState(player, pending.message.enabled, pending.message.activeTicks);
            if (player == mc.thePlayer) {
                activeUntil = ticks + pending.message.activeTicks;
                cooldownUntil = pending.message.enabled
                    ? activeUntil + KatanaEnchantSequence.COOLDOWN_TICKS : ticks + pending.message.cooldownTicks;
            }
            if (pending.message.enabled) {
                observed.add(player);
                if (player == mc.thePlayer && !wasEnabled) world.playSound(player.posX, player.posY + 1, player.posZ,
                    "random.orb", .5F, 1.65F, false);
            } else observed.remove(player);
        }
        observed.removeIf(player -> {
            if (player.worldObj != world || !KatanaEnchant.isEnchanted(player)) {
                // Locally observed weapon changes predict the cooldown until the server receipt arrives.
                if (player == mc.thePlayer && ticks < activeUntil) {
                    activeUntil = ticks;
                    cooldownUntil = ticks + KatanaEnchantSequence.COOLDOWN_TICKS;
                }
                KatanaEnchant.setClientState(player, false);
                return true;
            }
            return false;
        });
        if (KatanaEnchant.isEnchanted(mc.thePlayer)) suppressAttack(mc);
    }

    private static void suppressAttack(Minecraft mc) {
        KeyBinding attack = mc.gameSettings.keyBindAttack;
        KeyBinding.setKeyBindState(attack.getKeyCode(), false);
        while (attack.isPressed()) { /* a click was already sent through the skill channel */ }
    }

    private static boolean validInput(Minecraft mc) {
        return mc.thePlayer != null && mc.theWorld != null && mc.currentScreen == null
            && mc.inGameHasFocus && !mc.isGamePaused();
    }

    @SubscribeEvent
    public void onHud(RenderGameOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || mc.thePlayer == null || mc.currentScreen != null
            || mc.gameSettings.hideGUI) return;
        ItemStack held = mc.thePlayer.getHeldItem();
        if (held == null || !(held.getItem() instanceof KatanaCore) || !WeaponSkillCareer.matches(mc.thePlayer)) return;
        boolean active = KatanaEnchant.isEnchanted(mc.thePlayer);
        boolean cooling = !active && ticks < cooldownUntil;
        String key = ClientGreatswordSlamLoader.skillKeyName();
        String text = active ? I18n.format("skill.bh3rd.katana.active", seconds(activeUntil - ticks), key)
            : cooling ? I18n.format("skill.bh3rd.katana.cooldown", seconds(cooldownUntil - ticks))
            : I18n.format("skill.bh3rd.katana.hint", key);
        int x = event.resolution.getScaledWidth() / 2;
        int y = event.resolution.getScaledHeight() / 2 + 35;
        mc.fontRenderer.drawStringWithShadow(text, x - mc.fontRenderer.getStringWidth(text) / 2,
            y, cooling ? 0xA5A1BD : 0xBEEAFF);
        if (active || cooling) {
            float remaining = active ? (activeUntil - ticks) / (float) KatanaEnchantSequence.ACTIVE_TICKS
                : 1 - (cooldownUntil - ticks) / (float) KatanaEnchantSequence.COOLDOWN_TICKS;
            int width = (int) (84 * Math.max(0, Math.min(1, remaining)));
            Gui.drawRect(x - 43, y + 12, x + 43, y + 17, 0xA0101320);
            Gui.drawRect(x - 42, y + 13, x - 42 + width, y + 16, active ? 0xFF8EE7FF : 0xFF827AB8);
        }
    }

    private static String seconds(int ticks) {
        return String.format(java.util.Locale.ROOT, "%.1f", Math.max(0, ticks) / 20.0);
    }
}
