package indi.byhfdd.bh3rd.loader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.client.animation.DaggerDashAnimation;
import indi.byhfdd.bh3rd.client.effect.DaggerDashEffects;
import indi.byhfdd.bh3rd.combat.DaggerDash;
import indi.byhfdd.bh3rd.combat.GreatswordSlam;
import indi.byhfdd.bh3rd.combat.WeaponSkillCareer;
import indi.byhfdd.bh3rd.network.ClientPacket;
import indi.byhfdd.bh3rd.network.DaggerDashNetwork;
import indi.byhfdd.bh3rd.weapon.DaggerCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.input.Keyboard;

@SideOnly(Side.CLIENT)
public final class ClientDaggerDashLoader {

    private static boolean initialized;
    private World world;
    private EntityPlayer player;
    private Item activeWeapon;
    private int slot = -1;
    private int ticks;
    private int activeUntil;
    private int cooldownUntil;

    private ClientDaggerDashLoader() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        ClientDaggerDashLoader events = new ClientDaggerDashLoader();
        FMLCommonHandler.instance().bus().register(events);
        MinecraftForge.EVENT_BUS.register(events);
        DaggerDashEffects.init();
    }

    public static void toggle() {
        Minecraft mc = Minecraft.getMinecraft();
        if (!validInput(mc) || !holdsDagger(mc.thePlayer)) return;
        mc.playerController.updateController();
        DaggerDashNetwork.request(DaggerDashNetwork.TOGGLE, mc.thePlayer.inventory.currentItem);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onMouse(MouseEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!validInput(mc) || !isActive(mc.thePlayer) || event.button < 0
            || event.button - 100 != mc.gameSettings.keyBindAttack.getKeyCode()) return;
        if (event.buttonstate) requestDash(mc);
        event.setCanceled(true);
        suppressAttack(mc.gameSettings.keyBindAttack);
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!validInput(mc) || !isActive(mc.thePlayer)
            || Keyboard.getEventKey() != mc.gameSettings.keyBindAttack.getKeyCode()) return;
        if (Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent()) requestDash(mc);
        suppressAttack(mc.gameSettings.keyBindAttack);
    }

    private void requestDash(Minecraft mc) {
        if (!mc.thePlayer.onGround || mc.thePlayer.isUsingItem() || GreatswordSlam.isBusy(mc.thePlayer)) return;
        mc.playerController.updateController();
        DaggerDashNetwork.request(DaggerDashNetwork.DASH, slot);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (world != mc.theWorld || player != mc.thePlayer) {
            world = mc.theWorld;
            player = mc.thePlayer;
            activeWeapon = null;
            activeUntil = cooldownUntil = ticks;
            if (world == null) DaggerDashNetwork.clearReceipts();
        }
        if (world == null || player == null || mc.getNetHandler() == null) return;
        if (!mc.isGamePaused()) ticks++;
        for (int count = 0; count < 256; count++) {
            ClientPacket<IMessage> receipt = DaggerDashNetwork.pollReceipt();
            if (receipt == null) break;
            if (receipt.connection != mc.getNetHandler()) continue;
            if (receipt.message instanceof DaggerDashNetwork.State) receiveState((DaggerDashNetwork.State) receipt.message);
            else if (receipt.message instanceof DaggerDashNetwork.Burst) receiveBurst((DaggerDashNetwork.Burst) receipt.message);
        }
        if (activeWeapon != null && !isActive(player)) {
            if (activeUntil > ticks) cooldownUntil = ticks + DaggerDash.COOLDOWN_TICKS;
            activeWeapon = null;
            activeUntil = ticks;
        }
        if (isActive(player)) suppressAttack(mc.gameSettings.keyBindAttack);
    }

    private void receiveState(DaggerDashNetwork.State state) {
        if (state.dimension != player.dimension || state.entityId != player.getEntityId()) return;
        if (state.activeTicks > 0) {
            cooldownUntil = ticks + state.activeTicks + DaggerDash.COOLDOWN_TICKS;
            if (!holdsDagger(player) || player.inventory.currentItem != state.slot) return;
            activeWeapon = player.getHeldItem().getItem();
            slot = state.slot;
            activeUntil = ticks + state.activeTicks;
        } else {
            activeWeapon = null;
            activeUntil = ticks;
            cooldownUntil = ticks + state.cooldownTicks;
        }
    }

    private void receiveBurst(DaggerDashNetwork.Burst burst) {
        if (burst.dimension != world.provider.dimensionId) return;
        DaggerDashEffects.spawn(world, burst.startX, burst.startY, burst.startZ,
            burst.endX, burst.endY, burst.endZ, burst.yaw, burst.hit);
        Entity actor = world.getEntityByID(burst.entityId);
        if (actor instanceof EntityPlayer) DaggerDashAnimation.start((EntityPlayer) actor);
    }

    @SubscribeEvent
    public void onHud(RenderGameOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || mc.currentScreen != null || mc.gameSettings.hideGUI
            || !holdsDagger(mc.thePlayer) || !WeaponSkillCareer.matches(mc.thePlayer)) return;
        boolean active = isActive(mc.thePlayer);
        boolean cooling = !active && ticks < cooldownUntil;
        String text = active ? I18n.format("skill.bh3rd.dagger.active", seconds(activeUntil - ticks))
            : cooling ? I18n.format("skill.bh3rd.dagger.cooldown", seconds(cooldownUntil - ticks))
            : I18n.format("skill.bh3rd.dagger.hint", ClientGreatswordSlamLoader.skillKeyName());
        int x = event.resolution.getScaledWidth() / 2;
        int y = event.resolution.getScaledHeight() / 2 + 35;
        mc.fontRenderer.drawStringWithShadow(text, x - mc.fontRenderer.getStringWidth(text) / 2, y,
            cooling ? 0xBBA5C0 : 0xFFCBF1);
        if (active || cooling) {
            float progress = active ? (activeUntil - ticks) / (float) DaggerDash.ACTIVE_TICKS
                : 1 - (cooldownUntil - ticks) / (float) DaggerDash.COOLDOWN_TICKS;
            int width = (int) (84 * Math.max(0, Math.min(1, progress)));
            Gui.drawRect(x - 43, y + 12, x + 43, y + 17, 0xA01A101F);
            Gui.drawRect(x - 42, y + 13, x - 42 + width, y + 16, active ? 0xFFF176DF : 0xFF926C9C);
        }
    }

    private boolean isActive(EntityPlayer actor) {
        if (actor == null || actor != player || !actor.isEntityAlive() || activeWeapon == null
            || ticks >= activeUntil || actor.inventory.currentItem != slot) return false;
        ItemStack held = actor.getHeldItem();
        return held != null && held.getItem() == activeWeapon && WeaponSkillCareer.matches(actor);
    }

    private static boolean holdsDagger(EntityPlayer player) {
        ItemStack held = player == null ? null : player.getHeldItem();
        return held != null && held.getItem() instanceof DaggerCore;
    }

    private static boolean validInput(Minecraft mc) {
        return mc.thePlayer != null && mc.theWorld != null && mc.currentScreen == null
            && mc.inGameHasFocus && !mc.isGamePaused();
    }

    private static void suppressAttack(KeyBinding attack) {
        KeyBinding.setKeyBindState(attack.getKeyCode(), false);
        while (attack.isPressed()) { /* handled through the dash request */ }
    }

    private static String seconds(int ticks) {
        int tenths = (Math.max(0, ticks) + 1) / 2;
        return (tenths / 10) + "." + (tenths % 10);
    }
}
