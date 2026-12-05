package indi.byhfdd.bh3rd.loader;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.client.animation.GreatswordSlamAnimation;
import indi.byhfdd.bh3rd.client.animation.LanceRushAnimation;
import indi.byhfdd.bh3rd.client.effect.GreatswordSlamEffects;
import indi.byhfdd.bh3rd.client.effect.LanceRushEffects;
import indi.byhfdd.bh3rd.combat.GreatswordSlam;
import indi.byhfdd.bh3rd.combat.GreatswordSlamSequence;
import indi.byhfdd.bh3rd.combat.MeleeAttackRules;
import indi.byhfdd.bh3rd.combat.LanceRushSequence;
import indi.byhfdd.bh3rd.combat.LanceRushStrike;
import indi.byhfdd.bh3rd.combat.WeaponSkillCareer;
import indi.byhfdd.bh3rd.network.ClientPacket;
import indi.byhfdd.bh3rd.network.GreatswordSlamNetwork;
import indi.byhfdd.bh3rd.weapon.SwordCore;
import indi.byhfdd.bh3rd.weapon.HammerCore;
import indi.byhfdd.bh3rd.weapon.DaggerCore;
import indi.byhfdd.bh3rd.weapon.BowCore;
import indi.byhfdd.bh3rd.weapon.KatanaCore;
import indi.byhfdd.bh3rd.weapon.SickleCore;
import indi.byhfdd.bh3rd.network.RangedSkillNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import project.studio.manametalmod.core.CareerCore;

import java.util.HashMap;
import java.util.Map;
import java.util.Arrays;
import java.util.Iterator;

/** Rebindable hold/release input and main-thread delivery of server-approved skill visuals. */
@SideOnly(Side.CLIENT)
public final class ClientGreatswordSlamLoader {

    private static final KeyBinding SA = new KeyBinding("key.bh3rd.slam", Keyboard.KEY_Y, "key.categories.bh3rd");
    private static boolean initialized;
    private World world;
    private boolean pressed;
    private boolean active;
    private boolean accepted;
    private boolean released;
    private boolean inputSuppressed;
    private int sequence;
    private int slot;
    private ItemStack weapon;
    private int ticks;
    private int startedAt;
    private int lastResponse;
    private final int[] cooldownUntil = new int[2];
    private byte selectedSkill;
    private int noticeUntil;
    private final Map<Integer, net.minecraft.entity.player.EntityPlayer> chargingActors = new HashMap<>();
    private final Map<Integer, RushView> rushingActors = new HashMap<>();

    private ClientGreatswordSlamLoader() {}

    public static String skillKeyName() { return GameSettings.getKeyDisplayString(SA.getKeyCode()); }

    public static void init() {
        if (initialized) return;
        initialized = true;
        ClientRegistry.registerKeyBinding(SA);
        ClientGreatswordSlamLoader events = new ClientGreatswordSlamLoader();
        FMLCommonHandler.instance().bus().register(events);
        MinecraftForge.EVENT_BUS.register(events);
        GreatswordSlamEffects.init();
        LanceRushEffects.init();
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) { input(); }

    @SubscribeEvent
    public void onMouse(InputEvent.MouseInputEvent event) { input(); }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (world != mc.theWorld) {
            world = mc.theWorld;
            active = false;
            accepted = false;
            released = false;
            pressed = SA.getIsKeyPressed();
            weapon = null;
            chargingActors.clear();
            rushingActors.clear();
            Arrays.fill(cooldownUntil, ticks);
            GreatswordSlam.setClientBusy(mc.thePlayer, false);
            GreatswordSlamAnimation.tick(world);
            LanceRushAnimation.tick(world);
        }
        if (world == null || mc.thePlayer == null || mc.getNetHandler() == null) {
            if (mc.getNetHandler() == null) GreatswordSlamNetwork.clearStates();
            GreatswordSlam.setClientBusy(null, false);
            return;
        }
        if (!mc.isGamePaused()) ticks++;
        for (int count = 0; count < 256; count++) {
            ClientPacket<GreatswordSlamNetwork.StateMessage> pending = GreatswordSlamNetwork.pollState();
            if (pending == null) break;
            if (pending.connection == mc.getNetHandler() && pending.message.dimension == world.provider.dimensionId) {
                apply(mc, pending.message);
            }
        }
        input();
        if (active && (!validScreen(mc) || mc.thePlayer.inventory.currentItem != slot
            || mc.thePlayer.getHeldItem() != weapon || !mc.thePlayer.isEntityAlive()
            || !WeaponSkillCareer.matches(mc.thePlayer)
            || ticks - lastResponse > GreatswordSlamSequence.MAX_CHARGE_TICKS + 40)) {
            GreatswordSlamNetwork.control(GreatswordSlamNetwork.CANCEL, slot, sequence);
            animate(mc.thePlayer, selectedSkill, GreatswordSlamNetwork.CANCEL, mc.thePlayer.rotationYaw);
            stopRush(mc.thePlayer.getEntityId());
            active = false;
        }
        GreatswordSlam.setClientBusy(mc.thePlayer, active);
        if (active) {
            suppress(mc.gameSettings.keyBindAttack);
            suppress(mc.gameSettings.keyBindUseItem);
            inputSuppressed = true;
        } else if (inputSuppressed) {
            if (validScreen(mc)) {
                restorePhysical(mc.gameSettings.keyBindAttack);
                restorePhysical(mc.gameSettings.keyBindUseItem);
            }
            inputSuppressed = false;
        }
        chargingActors.values().removeIf(actor -> actor.isDead || actor.worldObj != world
            || !(GreatswordSlamAnimation.isActive(actor) || LanceRushAnimation.isActive(actor)));
        if (!mc.isGamePaused()) {
            for (net.minecraft.entity.player.EntityPlayer actor : chargingActors.values()) {
                if (actor.getHeldItem() != null && actor.getHeldItem().getItem() instanceof HammerCore) LanceRushEffects.charge(actor);
                else GreatswordSlamEffects.charge(actor);
            }
            Iterator<RushView> iterator = rushingActors.values().iterator();
            while (iterator.hasNext()) {
                RushView rush = iterator.next();
                if (rush.actor.isDead || rush.actor.worldObj != world || !LanceRushAnimation.isActive(rush.actor)
                    || ticks - rush.startedAt >= LanceRushSequence.RUSH_TICKS + 10) {
                    if (rush.actor == mc.thePlayer && active) {
                        GreatswordSlamNetwork.control(GreatswordSlamNetwork.CANCEL, slot, sequence);
                        active = false;
                        GreatswordSlam.setClientBusy(mc.thePlayer, false);
                        LanceRushAnimation.cancel(mc.thePlayer);
                        LanceRushStrike.stop(mc.thePlayer, false);
                    }
                    LanceRushEffects.finish(rush.actor.getEntityId());
                    iterator.remove();
                    continue;
                }
                if (rush.actor == mc.thePlayer && active && released && validScreen(mc)
                    && !LanceRushStrike.applyMotion(mc.thePlayer, rush.yaw, LanceRushSequence.SPEED, false)) {
                    GreatswordSlamNetwork.control(GreatswordSlamNetwork.CANCEL, slot, sequence);
                    active = false;
                    GreatswordSlam.setClientBusy(mc.thePlayer, false);
                    LanceRushAnimation.cancel(mc.thePlayer);
                    mc.thePlayer.motionX = 0;
                    mc.thePlayer.motionZ = 0;
                    LanceRushEffects.finish(mc.thePlayer.getEntityId());
                    iterator.remove();
                    continue;
                }
                LanceRushEffects.rush(rush.actor, rush.yaw);
            }
        }
    }

    private void input() {
        Minecraft mc = Minecraft.getMinecraft();
        boolean down = SA.getIsKeyPressed();
        if (down == pressed) return;
        pressed = down;
        if (!validScreen(mc)) return;
        if (down && !active) {
            ItemStack held = mc.thePlayer.getHeldItem();
            CareerCore career = WeaponSkillCareer.required(held);
            if (career == null) return;
            if (!WeaponSkillCareer.matches(mc.thePlayer)) {
                mc.thePlayer.addChatMessage(new ChatComponentTranslation("skill.bh3rd.career_required",
                    new ChatComponentTranslation("career.enum.name." + career.name())));
                return;
            }
            if (held != null && held.getItem() instanceof KatanaCore) {
                ClientKatanaEnchantLoader.toggle();
                return;
            }
            if (held != null && held.getItem() instanceof DaggerCore) {
                ClientDaggerDashLoader.toggle();
                return;
            }
            if (held != null && held.getItem() instanceof BowCore) {
                ClientRangedSkillLoader.cast(RangedSkillNetwork.BOW);
                return;
            }
            if (held != null && held.getItem() instanceof SickleCore) {
                ClientRangedSkillLoader.cast(RangedSkillNetwork.SCYTHE);
                return;
            }
            byte kind = skill(held);
            if (kind < 0) return;
            if (cooldownUntil[kind] > ticks || !mc.thePlayer.onGround || mc.thePlayer.isUsingItem()
                || !MeleeAttackRules.canAttack(mc.thePlayer)) {
                noticeUntil = ticks + 35;
                return;
            }
            sequence++;
            selectedSkill = kind;
            slot = mc.thePlayer.inventory.currentItem;
            weapon = held;
            active = true;
            accepted = false;
            released = false;
            startedAt = ticks;
            lastResponse = ticks;
            GreatswordSlam.setClientBusy(mc.thePlayer, true);
            GreatswordSlamNetwork.control(GreatswordSlamNetwork.START, slot, sequence);
            suppress(mc.gameSettings.keyBindAttack);
            suppress(mc.gameSettings.keyBindUseItem);
        } else if (!down && active && !released) {
            released = true;
            lastResponse = ticks;
            GreatswordSlamNetwork.control(GreatswordSlamNetwork.RELEASE, slot, sequence);
        }
    }

    private void apply(Minecraft mc, GreatswordSlamNetwork.StateMessage message) {
        boolean local = message.entityId == mc.thePlayer.getEntityId();
        if (local && (message.sequence != sequence || message.skill != selectedSkill)) return;
        Entity entity = world.getEntityByID(message.entityId);
        EntityLivingBase actor = entity instanceof EntityLivingBase ? (EntityLivingBase) entity : null;
        if (local) {
            lastResponse = ticks;
            cooldownUntil[message.skill] = ticks + message.cooldown;
        }
        if (message.phase == GreatswordSlamNetwork.START) {
            if (local) {
                if (!active) {
                    GreatswordSlamNetwork.control(GreatswordSlamNetwork.CANCEL, slot, sequence);
                    return;
                }
                accepted = true;
                startedAt = ticks;
            }
            if (actor != null) animate(actor, message.skill, message.phase, message.yaw);
            if (actor instanceof net.minecraft.entity.player.EntityPlayer) {
                chargingActors.put(actor.getEntityId(), (net.minecraft.entity.player.EntityPlayer) actor);
            }
        } else if (message.phase == GreatswordSlamNetwork.RELEASE) {
            chargingActors.remove(message.entityId);
            if (local && (!active || !validScreen(mc) || mc.thePlayer.getHeldItem() != weapon)) {
                GreatswordSlamNetwork.control(GreatswordSlamNetwork.CANCEL, slot, sequence);
                active = false;
                if (actor != null) animate(actor, message.skill, GreatswordSlamNetwork.CANCEL, message.yaw);
                return;
            }
            if (local) { active = true; released = true; accepted = true; }
            if (actor != null) animate(actor, message.skill, message.phase, message.yaw);
            if (message.skill == GreatswordSlamNetwork.LANCE && actor instanceof net.minecraft.entity.player.EntityPlayer) {
                rushingActors.put(message.entityId, new RushView((net.minecraft.entity.player.EntityPlayer) actor, message.yaw, ticks));
            }
        } else if (message.phase == GreatswordSlamNetwork.IMPACT) {
            chargingActors.remove(message.entityId);
            if (actor != null && (!local || active)) animate(actor, message.skill, message.phase, message.yaw);
            if (message.skill == GreatswordSlamNetwork.LANCE) {
                if (message.hit) LanceRushEffects.hit(world, message.entityId, message.x, message.y, message.z, message.yaw);
            } else GreatswordSlamEffects.impact(world, message.entityId, message.x, message.y, message.z, message.yaw);
        } else {
            chargingActors.remove(message.entityId);
            if (actor != null) animate(actor, message.skill, message.phase, message.yaw);
            if (message.skill == GreatswordSlamNetwork.LANCE) stopRush(message.entityId);
            if (local) {
                if (message.phase == GreatswordSlamNetwork.CANCEL && active && !accepted) noticeUntil = ticks + 35;
                active = false;
                accepted = false;
                weapon = null;
            }
        }
    }

    private void stopRush(int entityId) {
        RushView rush = rushingActors.remove(entityId);
        if (rush != null && rush.actor == Minecraft.getMinecraft().thePlayer) {
            rush.actor.motionX = 0;
            rush.actor.motionZ = 0;
        }
        LanceRushEffects.finish(entityId);
    }

    private static byte skill(ItemStack stack) {
        if (stack == null) return -1;
        if (stack.getItem() instanceof SwordCore) return GreatswordSlamNetwork.SWORD;
        return stack.getItem() instanceof HammerCore ? GreatswordSlamNetwork.LANCE : (byte) -1;
    }

    private static void animate(EntityLivingBase entity, byte skill, byte phase, float yaw) {
        if (skill == GreatswordSlamNetwork.LANCE) {
            if (phase == GreatswordSlamNetwork.START) LanceRushAnimation.start(entity);
            else if (phase == GreatswordSlamNetwork.RELEASE) LanceRushAnimation.release(entity, yaw);
            else if (phase == GreatswordSlamNetwork.IMPACT) LanceRushAnimation.pulse(entity);
            else LanceRushAnimation.cancel(entity);
        } else {
            if (phase == GreatswordSlamNetwork.START) GreatswordSlamAnimation.start(entity);
            else if (phase == GreatswordSlamNetwork.RELEASE) GreatswordSlamAnimation.release(entity);
            else if (phase == GreatswordSlamNetwork.IMPACT) GreatswordSlamAnimation.impact(entity);
            else GreatswordSlamAnimation.cancel(entity);
        }
    }

    private static final class RushView {
        private final net.minecraft.entity.player.EntityPlayer actor;
        private final float yaw;
        private final int startedAt;
        private RushView(net.minecraft.entity.player.EntityPlayer actor, float yaw, int startedAt) {
            this.actor = actor; this.yaw = yaw; this.startedAt = startedAt;
        }
    }

    private static boolean validScreen(Minecraft mc) {
        return mc.thePlayer != null && mc.theWorld != null && mc.currentScreen == null
            && mc.inGameHasFocus && !mc.isGamePaused();
    }

    private static void suppress(KeyBinding binding) {
        // Clear both held state and queued clicks while this action owns input.
        KeyBinding.setKeyBindState(binding.getKeyCode(), false);
        while (binding.isPressed()) { /* consume clicks while the committed weapon action owns input */ }
    }

    private static void restorePhysical(KeyBinding binding) {
        int key = binding.getKeyCode();
        boolean down = key > 0 && key < Keyboard.getKeyCount() ? Keyboard.isKeyDown(key)
            : key < 0 && key + 100 >= 0 && key + 100 < Mouse.getButtonCount() && Mouse.isButtonDown(key + 100);
        KeyBinding.setKeyBindState(key, down);
    }

    @SubscribeEvent
    public void onHud(RenderGameOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || mc.thePlayer == null || mc.currentScreen != null
            || mc.gameSettings.hideGUI) return;
        ItemStack held = mc.thePlayer.getHeldItem();
        byte kind = skill(held);
        if (kind < 0 || !WeaponSkillCareer.matches(mc.thePlayer)) return;
        String prefix = kind == GreatswordSlamNetwork.LANCE ? "skill.bh3rd.lance." : "skill.bh3rd.slam.";
        int x = event.resolution.getScaledWidth() / 2;
        int y = event.resolution.getScaledHeight() / 2 + 35;
        String text;
        int color = 0xE6D2A4;
        if (active) {
            int chargeTicks = kind == GreatswordSlamNetwork.LANCE ? LanceRushSequence.CHARGE_TICKS : GreatswordSlamSequence.CHARGE_TICKS;
            float progress = accepted ? Math.min(1, (ticks - startedAt + event.partialTicks) / chargeTicks) : 0;
            text = I18n.format(prefix + (released ? "releasing" : progress >= 1 ? "ready" : "charging"));
            Gui.drawRect(x - 43, y + 11, x + 43, y + 16, 0xB0101018);
            Gui.drawRect(x - 42, y + 12, x - 42 + (int) (84 * progress), y + 15, progress >= 1 ? 0xFFFFEFBC : 0xFFE69C39);
            color = progress >= 1 ? 0xFFF1C6 : 0xEAB86F;
        } else if (cooldownUntil[kind] > ticks) {
            text = I18n.format(prefix + "cooldown", String.format(java.util.Locale.ROOT, "%.1f", (cooldownUntil[kind] - ticks) / 20.0));
        } else if (noticeUntil > ticks) {
            text = I18n.format(prefix + "unavailable");
            color = 0xDA9B86;
        } else {
            text = I18n.format(prefix + "hint", GameSettings.getKeyDisplayString(SA.getKeyCode()));
        }
        mc.fontRenderer.drawStringWithShadow(text, x - mc.fontRenderer.getStringWidth(text) / 2, y, color);
    }
}
