package indi.byhfdd.bh3rd.loader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.client.effect.RangedSkillEffects;
import indi.byhfdd.bh3rd.combat.BowBloom;
import indi.byhfdd.bh3rd.combat.SummonHunt;
import indi.byhfdd.bh3rd.combat.WeaponSkillCareer;
import indi.byhfdd.bh3rd.network.ClientPacket;
import indi.byhfdd.bh3rd.network.RangedSkillNetwork;
import indi.byhfdd.bh3rd.weapon.BowCore;
import indi.byhfdd.bh3rd.weapon.SickleCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class ClientRangedSkillLoader {

    private static final int FULL_DRAW_TICKS = BowBloom.DRAW_TICKS;
    private static boolean initialized;
    private final SkillView bow = new SkillView("skill.bh3rd.bow.", BowBloom.ACTIVE_TICKS, BowBloom.COOLDOWN_TICKS, 0xFFC6E8);
    private final SkillView scythe = new SkillView("skill.bh3rd.scythe.", SummonHunt.ACTIVE_TICKS,
        SummonHunt.COOLDOWN_TICKS, 0xDAC2FF);
    private World world;
    private EntityPlayer player;
    private int tick;

    private ClientRangedSkillLoader() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        ClientRangedSkillLoader loader = new ClientRangedSkillLoader();
        FMLCommonHandler.instance().bus().register(loader);
        MinecraftForge.EVENT_BUS.register(loader);
        RangedSkillEffects.init();
    }

    public static void cast(int skill) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.playerController == null) return;
        mc.playerController.updateController();
        RangedSkillNetwork.cast(skill, mc.thePlayer.inventory.currentItem);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (world != mc.theWorld || player != mc.thePlayer) {
            world = mc.theWorld;
            player = mc.thePlayer;
            bow.reset();
            scythe.reset();
            tick = 0;
            if (world == null) RangedSkillNetwork.clearReceipts();
        }
        if (world == null || player == null || mc.getNetHandler() == null) return;
        if (!mc.isGamePaused()) tick++;
        for (int count = 0; count < 256; count++) {
            ClientPacket<IMessage> receipt = RangedSkillNetwork.pollReceipt();
            if (receipt == null) return;
            if (receipt.connection != mc.getNetHandler()) continue;
            if (receipt.message instanceof RangedSkillNetwork.State) {
                RangedSkillNetwork.State state = (RangedSkillNetwork.State) receipt.message;
                if (state.dimension != player.dimension || state.entityId != player.getEntityId()) continue;
                SkillView view = state.skill == RangedSkillNetwork.BOW ? bow : scythe;
                view.slot = state.slot;
                view.activeUntil = tick + state.activeTicks;
                view.cooldownUntil = tick + state.cooldownTicks;
            } else if (receipt.message instanceof RangedSkillNetwork.Effect) {
                RangedSkillNetwork.Effect fx = (RangedSkillNetwork.Effect) receipt.message;
                if (fx.dimension == world.provider.dimensionId) {
                    RangedSkillEffects.spawn(world, fx.kind, fx.sx, fx.sy, fx.sz, fx.ex, fx.ey, fx.ez, fx.entityId);
                }
            }
        }
    }

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || mc.currentScreen != null
            || mc.gameSettings.hideGUI || mc.thePlayer == null || !mc.thePlayer.isEntityAlive()) return;
        ItemStack held = mc.thePlayer.getHeldItem();
        if (held == null) return;
        SkillView view;
        if (held.getItem() instanceof BowCore) view = bow;
        else if (held.getItem() instanceof SickleCore) view = scythe;
        else return;
        if (!WeaponSkillCareer.matches(mc.thePlayer)) return;

        int active = view.slot == mc.thePlayer.inventory.currentItem ? view.activeUntil - tick : 0;
        int cooldown = view.cooldownUntil - tick;
        int centerX = event.resolution.getScaledWidth() / 2;
        int centerY = event.resolution.getScaledHeight() / 2;
        float progress = 0;
        String label;
        if (active > 0) {
            String phase = "active";
            if (view == bow) {
                int draw = mc.thePlayer.getItemInUse() == held ? mc.thePlayer.getItemInUseDuration() : 0;
                if (draw > 0 && mc.gameSettings.thirdPersonView == 0) {
                    drawChargeRing(centerX, centerY, draw + event.partialTicks);
                }
                if (draw >= FULL_DRAW_TICKS) phase = "full";
            }
            label = I18n.format(view.key + phase, seconds(active));
            progress = active / (float) view.activeDuration;
        } else if (cooldown > 0) {
            label = I18n.format(view.key + "cooldown", seconds(cooldown));
            progress = 1 - cooldown / (float) view.cooldownDuration;
        } else {
            label = I18n.format(view.key + "hint", ClientGreatswordSlamLoader.skillKeyName());
        }
        int labelY = centerY + 35;
        mc.fontRenderer.drawStringWithShadow(label, centerX - mc.fontRenderer.getStringWidth(label) / 2,
            labelY, cooldown > 0 ? 0xBAB0C5 : view.color);
        if (active > 0 || cooldown > 0) {
            int width = (int) (84 * Math.max(0, Math.min(1, progress)));
            Gui.drawRect(centerX - 43, labelY + 12, centerX + 43, labelY + 17, 0xA01B1421);
            Gui.drawRect(centerX - 42, labelY + 13, centerX - 42 + width, labelY + 16, 0xFF000000 | view.color);
        }
    }

    private static void drawChargeRing(int x, int y, float draw) {
        boolean full = draw >= FULL_DRAW_TICKS;
        float charge = Math.min(1, draw / FULL_DRAW_TICKS);
        double radius = 15 - 4 * charge;
        Tessellator tessellator = Tessellator.instance;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LINE_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glLineWidth(1);
            tessellator.startDrawing(GL11.GL_LINES);
            for (int quadrant = 0; quadrant < 4; quadrant++) {
                double start = quadrant * Math.PI * .5 + .15;
                for (int segment = 0; segment < 6; segment++) {
                    if (segment < charge * 6) tessellator.setColorRGBA_I(full ? 0xFFF6FC : 0xFFC2EB, 220);
                    else tessellator.setColorRGBA_I(0xA76C9A, 92);
                    chargeVertex(tessellator, x, y, radius, start + .212 * segment);
                    chargeVertex(tessellator, x, y, radius, start + .212 * (segment + 1));
                }
                if (full) {
                    tessellator.setColorRGBA_I(0xFFC2EB, 235);
                    double angle = start + .636;
                    chargeVertex(tessellator, x, y, radius + 2, angle);
                    chargeVertex(tessellator, x, y, radius + 5, angle);
                }
            }
            tessellator.draw();
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void chargeVertex(Tessellator tessellator, int x, int y, double r, double angle) {
        tessellator.addVertex(x + Math.cos(angle) * r, y + Math.sin(angle) * r, 0);
    }

    private static String seconds(int ticks) {
        int tenths = (Math.max(0, ticks) + 1) / 2;
        return (tenths / 10) + "." + (tenths % 10);
    }

    private static final class SkillView {
        private final String key;
        private final int activeDuration;
        private final int cooldownDuration;
        private final int color;
        private int slot = -1;
        private int activeUntil;
        private int cooldownUntil;

        private SkillView(String key, int activeDuration, int cooldownDuration, int color) {
            this.key = key;
            this.activeDuration = activeDuration;
            this.cooldownDuration = cooldownDuration;
            this.color = color;
        }

        private void reset() {
            slot = -1;
            activeUntil = cooldownUntil = 0;
        }
    }
}
