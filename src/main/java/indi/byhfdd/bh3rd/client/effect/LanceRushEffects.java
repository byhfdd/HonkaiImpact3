package indi.byhfdd.bh3rd.client.effect;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.combat.LanceRushSequence;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityCritFX;
import net.minecraft.client.particle.EntityEnchantmentTableParticleFX;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A narrow lance-tip helix and longitudinal airflow; no explosions, camera impulses or movement. */
@SideOnly(Side.CLIENT)
public final class LanceRushEffects {

    private static final LanceRushEffects INSTANCE = new LanceRushEffects();
    private static final int MAX_ACTORS = 16;
    private static final int MAX_HITS = 24;
    private static boolean initialized;
    private final Map<Integer, Actor> actors = new LinkedHashMap<>();
    private final List<Hit> hits = new ArrayList<>();
    private World world;

    private LanceRushEffects() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        FMLCommonHandler.instance().bus().register(INSTANCE);
        MinecraftForge.EVENT_BUS.register(INSTANCE);
    }

    public static void charge(EntityPlayer player) { update(player, player == null ? 0 : player.rotationYaw, false); }

    public static void rush(EntityPlayer player, float yaw) { update(player, yaw, true); }

    public static void finish(int entityId) { INSTANCE.actors.remove(entityId); }

    public static void stop(EntityLivingBase entity) { if (entity != null) finish(entity.getEntityId()); }

    private static void update(EntityPlayer player, float yaw, boolean rushing) {
        Minecraft mc = Minecraft.getMinecraft();
        if (player == null || player.worldObj == null || !player.worldObj.isRemote || player.worldObj != mc.theWorld
            || player.isDead || !Float.isFinite(yaw) || mc.renderViewEntity == null
            || mc.renderViewEntity.getDistanceSqToEntity(player) > 32 * 32) return;
        INSTANCE.checkWorld(player.worldObj);
        long tick = player.worldObj.getTotalWorldTime();
        Actor actor = INSTANCE.actors.get(player.getEntityId());
        if (actor == null || actor.player != player) {
            if (INSTANCE.actors.size() >= MAX_ACTORS) return;
            actor = new Actor(player, tick);
            INSTANCE.actors.put(player.getEntityId(), actor);
        }
        if (actor.rushing != rushing) { actor.rushing = rushing; actor.started = tick; }
        actor.yaw = yaw;
        actor.seen = tick;
        if (actor.particleTick == tick || mc.effectRenderer == null) return;
        actor.particleTick = tick;
        double age = Math.max(0, tick - actor.started);
        if (!rushing && !actor.ready && age >= LanceRushSequence.CHARGE_TICKS) {
            actor.ready = true;
            if (player == mc.thePlayer) player.worldObj.playSound(player.posX, player.posY + 1, player.posZ,
                "random.orb", .28f, 1.85f, false);
        }
        int quality = mc.gameSettings.particleSetting;
        if (quality >= 2 || (tick & (quality == 0 ? 1 : 3)) != 0) return;
        double angle = Math.toRadians(yaw);
        double fx = -Math.sin(angle), fz = Math.cos(angle);
        if (rushing) {
            EntityCritFX dust = new EntityCritFX(player.worldObj,
                player.posX - fx * .3, player.boundingBox.minY + .18, player.posZ - fz * .3,
                -fx * .18, .025, -fz * .18);
            dust.setRBGColorF(.35f, .75f, 1);
            mc.effectRenderer.addEffect(dust);
        } else {
            double orbit = tick * .55;
            EntityEnchantmentTableParticleFX spark = new EntityEnchantmentTableParticleFX(player.worldObj,
                player.posX + fx * 1.4, player.boundingBox.minY + 1.1, player.posZ + fz * 1.4,
                Math.cos(orbit) * .32, Math.sin(orbit) * .22, Math.sin(orbit) * .32);
            spark.setRBGColorF(.3f, .78f, 1);
            mc.effectRenderer.addEffect(spark);
        }
    }

    /** Position is the attacking player's feet; the flash sits at the forward contact zone. */
    public static void hit(World world, int attackerId, double x, double y, double z, float yaw) {
        Minecraft mc = Minecraft.getMinecraft();
        if (world == null || world != mc.theWorld || !world.isRemote || mc.renderViewEntity == null
            || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Float.isFinite(yaw)
            || mc.renderViewEntity.getDistanceSq(x, y, z) > 36 * 36) return;
        INSTANCE.checkWorld(world);
        if (INSTANCE.hits.size() >= MAX_HITS) INSTANCE.hits.remove(0);
        Hit hit = new Hit(world.getTotalWorldTime(), x, y, z, yaw);
        INSTANCE.hits.add(hit);
        if (mc.effectRenderer == null || mc.gameSettings.particleSetting >= 2) return;
        int count = mc.gameSettings.particleSetting == 0 ? 5 : 2;
        double radians = Math.toRadians(yaw);
        double fx = -Math.sin(radians), fz = Math.cos(radians);
        for (int i = 0; i < count; i++) {
            double angle = i * Math.PI * 2 / count + attackerId;
            EntityCritFX spark = new EntityCritFX(world, x + fx * 2.1, y + 1.1, z + fz * 2.1,
                fx * .1 + Math.cos(angle) * .07, Math.sin(angle) * .07, fz * .1 + Math.sin(angle) * .07);
            spark.setRBGColorF(.55f, .9f, 1);
            mc.effectRenderer.addEffect(spark);
        }
    }

    private void checkWorld(World current) {
        if (world == current) return;
        world = current;
        actors.clear();
        hits.clear();
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        checkWorld(Minecraft.getMinecraft().theWorld);
        if (world == null) return;
        long now = world.getTotalWorldTime();
        actors.values().removeIf(actor -> actor.player.isDead || actor.player.worldObj != world
            || now < actor.seen || now - actor.seen > 2);
        hits.removeIf(hit -> now < hit.time || now - hit.time >= 6);
    }

    @SubscribeEvent
    public void render(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (world == null || world != mc.theWorld || mc.renderViewEntity == null || (actors.isEmpty() && hits.isEmpty())) return;
        Entity camera = mc.renderViewEntity;
        double cameraX = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * event.partialTicks;
        double cameraY = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * event.partialTicks;
        double cameraZ = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * event.partialTicks;
        double now = world.getTotalWorldTime() + event.partialTicks;
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(-cameraX, -cameraY, -cameraZ);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            GL14.glBlendEquation(GL14.GL_FUNC_ADD);
            GL11.glShadeModel(GL11.GL_SMOOTH);
            GL11.glLineWidth(1.2f);
            OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            for (Actor actor : actors.values()) {
                if (now - actor.seen > 2.5) continue;
                EntityPlayer player = actor.player;
                GL11.glPushMatrix();
                try {
                    GL11.glTranslated(player.lastTickPosX + (player.posX - player.lastTickPosX) * event.partialTicks,
                        player.boundingBox.minY + 1.1,
                        player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * event.partialTicks);
                    GL11.glRotatef(-actor.yaw, 0, 1, 0);
                    if (actor.rushing) renderRush(now - actor.started);
                    else renderCharge(now - actor.started);
                } finally { GL11.glPopMatrix(); }
            }
            for (Hit hit : hits) {
                double age = now - hit.time;
                if (age < 0 || age >= 6) continue;
                GL11.glPushMatrix();
                try {
                    GL11.glTranslated(hit.x, hit.y + 1.1, hit.z);
                    GL11.glRotatef(-hit.yaw, 0, 1, 0);
                    GL11.glTranslated(0, 0, 2.1);
                    float opacity = (float) Math.pow(1 - age / 6, 2);
                    shaft(.025, -.2, .55, opacity, true);
                    hoop(.1 + age * .065, 0, age * .035, opacity * .7f);
                } finally { GL11.glPopMatrix(); }
            }
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
            OpenGlHelper.setActiveTexture(activeTexture);
        }
    }

    private static void renderCharge(double age) {
        float progress = (float) Math.min(1, Math.max(0, age / LanceRushSequence.CHARGE_TICKS));
        hoop(.12 + progress * .08, age * .2, 1.5, .30f * progress);
        shaft(.012, 1.3, 1.8 + progress * .12, .25f * progress, false);
    }

    private static void renderRush(double age) {
        float strength = (float) Math.min(1, Math.max(0, age / 2));
        shaft(.055, .8, 2.65, strength * .18f, false);
        shaft(.014, 1.25, 2.7, strength * .62f, true);
        for (int strand = 0; strand < 2; strand++) {
            GL11.glBegin(GL11.GL_LINE_STRIP);
            for (int point = 0; point <= 28; point++) {
                double t = point / 28.0;
                double angle = t * Math.PI * 3 - age * .9 + strand * Math.PI;
                double radius = (.2 - t * .09) * Math.sin(t * Math.PI);
                GL11.glColor4f(.2f, .75f, 1, strength * (float) Math.sin(t * Math.PI) * .6f);
                GL11.glVertex3d(Math.cos(angle) * radius, Math.sin(angle) * radius, .8 + t * 1.9);
            }
            GL11.glEnd();
        }
        for (int lane = 0; lane < 6; lane++) {
            double angle = lane * Math.PI * 2 / 6;
            double offset = (age * .19 + lane * .31) % 1;
            double z = 1.9 - offset * 3.4;
            double radius = .34 + offset * .18;
            float opacity = strength * (float) Math.sin(offset * Math.PI) * .3f;
            double x = Math.cos(angle) * radius, y = Math.sin(angle) * radius;
            GL11.glBegin(GL11.GL_LINES);
            GL11.glColor4f(.18f, .6f, 1, 0);
            GL11.glVertex3d(x, y, z - .65);
            GL11.glColor4f(.75f, .96f, 1, opacity);
            GL11.glVertex3d(x, y, z);
            GL11.glEnd();
        }
    }

    private static void shaft(double width, double start, double end, float alpha, boolean core) {
        for (int plane = 0; plane < 2; plane++) {
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glColor4f(core ? .85f : .12f, core ? .98f : .65f, 1, 0);
            GL11.glVertex3d(plane == 0 ? -width : 0, plane == 1 ? -width : 0, start);
            GL11.glVertex3d(plane == 0 ? width : 0, plane == 1 ? width : 0, start);
            GL11.glColor4f(core ? .85f : .12f, core ? .98f : .65f, 1, alpha);
            GL11.glVertex3d(plane == 0 ? width * .2 : 0, plane == 1 ? width * .2 : 0, end);
            GL11.glVertex3d(plane == 0 ? -width * .2 : 0, plane == 1 ? -width * .2 : 0, end);
            GL11.glEnd();
        }
    }

    private static void hoop(double radius, double angle, double z, float alpha) {
        GL11.glBegin(GL11.GL_LINE_STRIP);
        for (int i = 0; i <= 32; i++) {
            double theta = angle + i * Math.PI * 2 / 32;
            GL11.glColor4f(.3f, .82f, 1, alpha);
            GL11.glVertex3d(Math.cos(theta) * radius, Math.sin(theta) * radius, z);
        }
        GL11.glEnd();
    }

    private static final class Actor {
        private final EntityPlayer player;
        private long started;
        private long seen;
        private long particleTick = Long.MIN_VALUE;
        private boolean rushing;
        private boolean ready;
        private float yaw;
        private Actor(EntityPlayer player, long tick) { this.player = player; started = tick; seen = tick; }
    }

    private static final class Hit {
        private final long time;
        private final double x, y, z;
        private final float yaw;
        private Hit(long time, double x, double y, double z, float yaw) {
            this.time = time; this.x = x; this.y = y; this.z = z; this.yaw = yaw;
        }
    }
}
