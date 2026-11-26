package indi.byhfdd.bh3rd.client.effect;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.ReflectionHelper;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityCritFX;
import net.minecraft.client.particle.EntityDiggingFX;
import net.minecraft.client.particle.EntityEnchantmentTableParticleFX;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Confirmed slam visuals. Geometry, debris and camera impulses never modify blocks or player aim. */
@SideOnly(Side.CLIENT)
public final class GreatswordSlamEffects {

    private static final GreatswordSlamEffects INSTANCE = new GreatswordSlamEffects();
    private static final ResourceLocation MANA_RUNE =
        new ResourceLocation("manametalmod", "textures/magic/lightningRune.png");
    private static final int MAX_IMPACTS = 8;
    private static final int MAX_CHARGES = 16;
    private static final int LIFETIME = 20;
    private static final int CHARGE_TICKS = 16;
    private static final int PATH_POINTS = 13;
    private static boolean initialized;

    private final List<Impact> impacts = new ArrayList<>();
    private final Map<Integer, Charge> charges = new LinkedHashMap<>();
    private World currentWorld;
    private long particleBudgetTick = Long.MIN_VALUE;
    private int impactsThisTick;
    private Field[] cameraFields;
    private boolean cameraUnavailable;
    private EntityRenderer appliedRenderer;
    private double[] savedCamera;

    private GreatswordSlamEffects() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        FMLCommonHandler.instance().bus().register(INSTANCE);
        MinecraftForge.EVENT_BUS.register(INSTANCE);
    }

    /** Call once each game tick while the server-approved charge remains active. */
    public static void charge(EntityPlayer player) {
        Minecraft mc = Minecraft.getMinecraft();
        if (player == null || player.worldObj != mc.theWorld || !player.worldObj.isRemote || player.isDead
            || mc.effectRenderer == null || mc.renderViewEntity == null
            || mc.renderViewEntity.getDistanceSqToEntity(player) > 32 * 32) return;
        INSTANCE.checkWorld(player.worldObj);
        long tick = player.worldObj.getTotalWorldTime();
        Charge charge = INSTANCE.charges.get(player.getEntityId());
        if (charge == null) {
            if (INSTANCE.charges.size() >= MAX_CHARGES) return;
            charge = new Charge(player, tick);
            INSTANCE.charges.put(player.getEntityId(), charge);
        }
        if (charge.lastParticleTick == tick) return;
        charge.lastSeen = tick;
        charge.lastParticleTick = tick;
        int age = (int) Math.max(0, tick - charge.started);
        if (!charge.ready && age >= CHARGE_TICKS) {
            charge.ready = true;
            if (player == mc.thePlayer) player.worldObj.playSound(player.posX, player.posY + 1, player.posZ,
                "random.orb", .38F, 1.55F, false);
        }
        int quality = mc.gameSettings.particleSetting;
        if (quality >= 2 || (quality == 1 && (tick & 1) != 0)) return;
        double yaw = Math.toRadians(player.rotationYaw);
        double focusX = player.posX - Math.sin(yaw) * .75;
        double focusY = player.boundingBox.minY + 1.8;
        double focusZ = player.posZ + Math.cos(yaw) * .75;
        double angle = age * .7 + player.getEntityId() * .8;
        for (int particle = 0; particle < (quality == 0 ? 2 : 1); particle++) {
            double spin = angle + particle * Math.PI;
            EntityEnchantmentTableParticleFX spark = new EntityEnchantmentTableParticleFX(player.worldObj,
                focusX, focusY, focusZ, Math.cos(spin) * .75, Math.sin(spin * .7) * .35 + .15, Math.sin(spin) * .75);
            spark.setRBGColorF(1, .63F, .16F);
            mc.effectRenderer.addEffect(spark);
        }
    }

    /** x/y/z are the attacker's foot position, not the forward impact point. Call on the client thread. */
    public static void impact(World world, int attackerId, double x, double y, double z, float yaw) {
        Minecraft mc = Minecraft.getMinecraft();
        if (world == null || !world.isRemote || world != mc.theWorld || mc.renderViewEntity == null
            || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Float.isFinite(yaw)
            || mc.renderViewEntity.getDistanceSq(x, y, z) > 40 * 40) return;
        INSTANCE.checkWorld(world);
        INSTANCE.charges.remove(attackerId);
        if (INSTANCE.impacts.size() >= MAX_IMPACTS) INSTANCE.impacts.remove(0);
        Impact impact = new Impact(world, attackerId, x, y, z, yaw);
        INSTANCE.impacts.add(impact);
        if (INSTANCE.particleBudgetTick != world.getTotalWorldTime()) {
            INSTANCE.particleBudgetTick = world.getTotalWorldTime();
            INSTANCE.impactsThisTick = 0;
        }
        if (INSTANCE.impactsThisTick++ < 3) impact.spawnParticles(mc);
    }

    private void checkWorld(World world) {
        if (currentWorld == world) return;
        restoreCamera();
        currentWorld = world;
        impacts.clear();
        charges.clear();
        particleBudgetTick = Long.MIN_VALUE;
        impactsThisTick = 0;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        checkWorld(mc.theWorld);
        if (currentWorld == null) return;
        long tick = currentWorld.getTotalWorldTime();
        impacts.removeIf(impact -> tick - impact.started > LIFETIME || tick < impact.started);
        charges.values().removeIf(charge -> charge.player.isDead || charge.player.worldObj != currentWorld
            || tick - charge.lastSeen > 2 || tick < charge.lastSeen);
    }

    @SubscribeEvent
    public void onRenderWorld(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld != currentWorld || currentWorld == null || mc.renderViewEntity == null
            || (impacts.isEmpty() && charges.isEmpty())) return;
        Entity viewer = mc.renderViewEntity;
        double cameraX = viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * event.partialTicks;
        double cameraY = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * event.partialTicks;
        double cameraZ = viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * event.partialTicks;
        double now = currentWorld.getTotalWorldTime() + event.partialTicks;
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        float oldLightX = OpenGlHelper.lastBrightnessX;
        float oldLightY = OpenGlHelper.lastBrightnessY;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(-cameraX, -cameraY, -cameraZ);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            GL14.glBlendEquation(GL14.GL_FUNC_ADD);
            GL11.glShadeModel(GL11.GL_SMOOTH);
            OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            for (Charge charge : charges.values()) renderCharge(mc, charge, now, event.partialTicks);
            for (Impact impact : impacts) {
                double age = now - impact.started;
                if (age >= 0 && age <= LIFETIME) renderImpact(mc, impact, age);
            }
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, oldLightX, oldLightY);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
            OpenGlHelper.setActiveTexture(activeTexture);
        }
    }

    private static void renderCharge(Minecraft mc, Charge charge, double now, float partialTicks) {
        EntityPlayer player = charge.player;
        if (now - charge.lastSeen > 2.5 || player.isDead) return;
        double x = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks;
        double y = player.boundingBox.minY + .035;
        double z = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks;
        float progress = (float) Math.min(1, Math.max(0, now - charge.started) / CHARGE_TICKS);
        float pulse = .8F + .2F * (float) Math.sin(now * .65);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(x, y, z);
            GL11.glRotatef((float) (now * 2), 0, 1, 0);
            rune(mc, .65 + progress * .28, (.09F + progress * .12F) * pulse);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            ring(.72 + progress * .3, .045, .028, .4F * progress * pulse, false);
            for (int i = 0; i < 3; i++) {
                double angle = now * .12 + i * Math.PI * 2 / 3;
                double radius = .65 + .12 * Math.sin(now * .15);
                double px = Math.cos(angle) * radius;
                double pz = Math.sin(angle) * radius;
                diamond(px, .15 + progress * .35, pz, .035 + progress * .03, .28, .65F * progress);
            }
        } finally {
            GL11.glPopMatrix();
        }
    }

    private static void renderImpact(Minecraft mc, Impact impact, double age) {
        float fade = SlamEffectMath.envelope(age, LIFETIME);
        float flash = SlamEffectMath.envelope(age, 7);
        double expansion = 1 - Math.pow(1 - Math.min(1, age / 13), 3);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(impact.x, impact.groundY, impact.z);
            GL11.glRotatef(-impact.yaw, 0, 1, 0);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            // Two crossed ribbons give the sagittal slash thickness when viewed along the attack direction.
            arc(.34 * (1 + age * .015), flash * .33F, 1, .24F, .025F, false);
            arc(.15, flash * .7F, 1, .68F, .15F, false);
            arc(.034, flash, 1, .97F, .78F, false);
            arc(.09, flash * .65F, 1, .78F, .3F, true);
            GL11.glTranslated(0, .035, 1.6);
            rune(mc, 1.2 + expansion * 1.3, fade * .22F);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            for (int i = 0; i < 2; i++) {
                double ringAge = age - i * 2.2;
                if (ringAge < 0) continue;
                float opacity = SlamEffectMath.envelope(ringAge, 13) * (i == 0 ? .65F : .33F);
                double radius = .2 + (1 - Math.pow(1 - Math.min(1, ringAge / 13), 2)) * 3.2;
                ring(radius, .10 + .12 * (1 - ringAge / 13), .04 + i * .055, opacity, true);
            }
            diamond(0, .3, 0, .22 * flash, 2.8 * flash, flash * .6F);
        } finally {
            GL11.glPopMatrix();
        }
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        double grown = Math.min(1, (age + 1) / 4.0);
        for (int branch = 0; branch < impact.paths.length; branch++) {
            groundStroke(impact.paths[branch], grown, .16, fade * .45F, 1, .24F, .02F);
            groundStroke(impact.paths[branch], grown, .055, fade * .8F, 1, .7F, .12F);
            groundStroke(impact.paths[branch], grown, .014, flash, 1, .98F, .8F);
        }
    }

    private static void rune(Minecraft mc, double radius, float alpha) {
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        mc.getTextureManager().bindTexture(MANA_RUNE);
        GL11.glColor4f(1, .65F, .12F, alpha);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0); GL11.glVertex3d(-radius, 0, -radius);
        GL11.glTexCoord2f(0, 1); GL11.glVertex3d(-radius, 0, radius);
        GL11.glTexCoord2f(1, 1); GL11.glVertex3d(radius, 0, radius);
        GL11.glTexCoord2f(1, 0); GL11.glVertex3d(radius, 0, -radius);
        GL11.glEnd();
    }

    private static void ring(double radius, double width, double height, float alpha, boolean elliptical) {
        GL11.glBegin(GL11.GL_QUAD_STRIP);
        for (int i = 0; i <= 64; i++) {
            double angle = i * Math.PI * 2 / 64;
            double stretch = elliptical ? 1.12 : 1;
            GL11.glColor4f(1, .63F, .1F, alpha * .1F);
            GL11.glVertex3d(Math.cos(angle) * (radius + width), height, Math.sin(angle) * (radius + width) * stretch);
            GL11.glColor4f(1, .88F, .46F, alpha);
            GL11.glVertex3d(Math.cos(angle) * radius, height, Math.sin(angle) * radius * stretch);
        }
        GL11.glEnd();
        GL11.glBegin(GL11.GL_QUAD_STRIP);
        for (int i = 0; i <= 64; i++) {
            double angle = i * Math.PI * 2 / 64;
            double stretch = elliptical ? 1.12 : 1;
            GL11.glColor4f(1, .88F, .46F, alpha);
            GL11.glVertex3d(Math.cos(angle) * radius, height, Math.sin(angle) * radius * stretch);
            GL11.glColor4f(1, .24F, .015F, 0);
            GL11.glVertex3d(Math.cos(angle) * (radius - width), height, Math.sin(angle) * (radius - width) * stretch);
        }
        GL11.glEnd();
    }

    private static void arc(double width, float alpha, float red, float green, float blue, boolean radial) {
        if (alpha <= 0) return;
        GL11.glBegin(GL11.GL_QUAD_STRIP);
        for (int sample = 0; sample <= 28; sample++) {
            double t = sample / 28.0;
            double theta = -.25 + t * 2.25;
            double taper = Math.pow(Math.sin(Math.PI * t), .6);
            double y = 1 + Math.cos(theta) * 2.7;
            double z = .8 + Math.sin(theta) * 2.7;
            GL11.glColor4f(red, green, blue, alpha * (float) taper);
            double w = width * taper;
            if (radial) {
                GL11.glVertex3d(0, y + Math.cos(theta) * w, z + Math.sin(theta) * w);
                GL11.glVertex3d(0, y - Math.cos(theta) * w, z - Math.sin(theta) * w);
            } else {
                GL11.glVertex3d(-w, y, z);
                GL11.glVertex3d(w, y, z);
            }
        }
        GL11.glEnd();
    }

    private static void groundStroke(double[][] path, double grown, double width, float alpha,
        float red, float green, float blue) {
        int count = Math.min(path.length, 2 + (int) ((path.length - 2) * grown));
        GL11.glBegin(GL11.GL_QUAD_STRIP);
        for (int i = 0; i < count; i++) {
            double[] point = path[i];
            double[] next = path[Math.min(path.length - 1, i + 1)];
            double dx = next[0] - point[0];
            double dz = next[2] - point[2];
            double length = Math.sqrt(dx * dx + dz * dz);
            double sideX = length > .0001 ? dz / length * width : width;
            double sideZ = length > .0001 ? -dx / length * width : 0;
            float taper = (float) Math.sin(Math.PI * (i + .5) / path.length);
            GL11.glColor4f(red, green, blue, alpha * taper);
            GL11.glVertex3d(point[0] - sideX * taper, point[1], point[2] - sideZ * taper);
            GL11.glVertex3d(point[0] + sideX * taper, point[1], point[2] + sideZ * taper);
        }
        GL11.glEnd();
    }

    private static void diamond(double x, double y, double z, double width, double height, float alpha) {
        for (int plane = 0; plane < 2; plane++) {
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            GL11.glColor4f(1, .96F, .68F, alpha);
            GL11.glVertex3d(x, y, z);
            GL11.glColor4f(1, .52F, .05F, 0);
            GL11.glVertex3d(x, y + height, z);
            GL11.glVertex3d(x + (plane == 0 ? width : 0), y, z + (plane == 1 ? width : 0));
            GL11.glVertex3d(x, y - height * .35, z);
            GL11.glVertex3d(x - (plane == 0 ? width : 0), y, z - (plane == 1 ? width : 0));
            GL11.glVertex3d(x, y + height, z);
            GL11.glEnd();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRenderStart(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        restoreCamera();
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld != currentWorld || currentWorld == null || mc.renderViewEntity == null
            || mc.currentScreen != null || !mc.inGameHasFocus || mc.isGamePaused() || cameraUnavailable) return;
        double now = currentWorld.getTotalWorldTime() + event.renderTickTime;
        float roll = 0;
        double shiftX = 0;
        double shiftY = 0;
        for (Impact impact : impacts) {
            double age = now - impact.started;
            float strength = impact.attackerId == mc.renderViewEntity.getEntityId() ? .9F
                : SlamEffectMath.distanceStrength(mc.renderViewEntity.getDistanceSq(impact.x, impact.groundY, impact.z), 12);
            roll += SlamEffectMath.shake(age, strength, 2.8, .8) * 1.15F;
            shiftX += SlamEffectMath.shake(age, strength, 3.7, 1.3) * .004;
            shiftY += SlamEffectMath.shake(age, strength, 3.1, .7) * .008;
        }
        if (Math.abs(roll) + Math.abs(shiftX) + Math.abs(shiftY) < .00001) return;
        try {
            resolveCameraFields();
            savedCamera = new double[cameraFields.length];
            for (int i = 0; i < cameraFields.length; i++) savedCamera[i] = ((Number) cameraFields[i].get(mc.entityRenderer)).doubleValue();
            appliedRenderer = mc.entityRenderer;
            cameraFields[0].setFloat(appliedRenderer, (float) savedCamera[0] + MathHelper.clamp_float(roll, -1.7F, 1.7F));
            cameraFields[1].setFloat(appliedRenderer, (float) savedCamera[1] + MathHelper.clamp_float(roll, -1.7F, 1.7F));
            // Projection offsets are read only when zoom != 1; this difference has no visible magnification.
            cameraFields[2].setDouble(appliedRenderer, savedCamera[2] == 1 ? 1.000001 : savedCamera[2]);
            cameraFields[3].setDouble(appliedRenderer, savedCamera[3] + Math.max(-.008, Math.min(.008, shiftX)));
            cameraFields[4].setDouble(appliedRenderer, savedCamera[4] + Math.max(-.012, Math.min(.012, shiftY)));
        } catch (ReflectiveOperationException | RuntimeException failure) {
            restoreCamera();
            cameraUnavailable = true;
            LogManager.getLogger("bh3rd").warn("Unable to apply optional greatsword camera impulse", failure);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRenderEnd(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END) restoreCamera();
    }

    private void resolveCameraFields() {
        if (cameraFields != null) return;
        cameraFields = new Field[] {
            ReflectionHelper.findField(EntityRenderer.class, "camRoll", "field_78495_O"),
            ReflectionHelper.findField(EntityRenderer.class, "prevCamRoll", "field_78505_P"),
            ReflectionHelper.findField(EntityRenderer.class, "cameraZoom", "field_78503_V"),
            ReflectionHelper.findField(EntityRenderer.class, "cameraYaw", "field_78502_W"),
            ReflectionHelper.findField(EntityRenderer.class, "cameraPitch", "field_78509_X")
        };
    }

    private void restoreCamera() {
        if (appliedRenderer == null || savedCamera == null) return;
        try {
            cameraFields[0].setFloat(appliedRenderer, (float) savedCamera[0]);
            cameraFields[1].setFloat(appliedRenderer, (float) savedCamera[1]);
            for (int i = 2; i < cameraFields.length; i++) cameraFields[i].setDouble(appliedRenderer, savedCamera[i]);
        } catch (ReflectiveOperationException failure) {
            cameraUnavailable = true;
        } finally {
            appliedRenderer = null;
            savedCamera = null;
        }
    }

    private static double ground(World world, double x, double y, double z) {
        int bx = MathHelper.floor_double(x);
        int bz = MathHelper.floor_double(z);
        if (!world.blockExists(bx, MathHelper.floor_double(y), bz)) return y + .04;
        MovingObjectPosition surface = world.func_147447_a(Vec3.createVectorHelper(x, y + 1.4, z),
            Vec3.createVectorHelper(x, y - 2.5, z), false, true, false);
        return surface == null || surface.hitVec == null ? y + .04 : surface.hitVec.yCoord + .04;
    }

    private static final class Charge {
        private final EntityPlayer player;
        private final long started;
        private long lastSeen;
        private long lastParticleTick = Long.MIN_VALUE;
        private boolean ready;

        private Charge(EntityPlayer player, long tick) {
            this.player = player;
            started = tick;
            lastSeen = tick;
        }
    }

    private static final class Impact {
        private final int attackerId;
        private final double x;
        private final double z;
        private final double groundY;
        private final float yaw;
        private final long started;
        private final double[][][] paths = new double[3][PATH_POINTS][3];
        private final World world;

        private Impact(World world, int attackerId, double x, double y, double z, float yaw) {
            this.world = world;
            this.attackerId = attackerId;
            this.x = x;
            this.z = z;
            this.yaw = yaw;
            started = world.getTotalWorldTime();
            double radians = Math.toRadians(yaw);
            double forwardX = -Math.sin(radians);
            double forwardZ = Math.cos(radians);
            groundY = ground(world, x + forwardX * 1.6, y, z + forwardZ * 1.6);
            Random random = new Random(started * 31 + attackerId * 15485863L);
            for (int branch = 0; branch < paths.length; branch++) {
                for (int point = 0; point < PATH_POINTS; point++) {
                    double ahead = .55 + point * 5.45 / (PATH_POINTS - 1);
                    double side = (branch - 1) * Math.max(0, ahead - 1) * .23 + (random.nextDouble() - .5) * .23;
                    double px = x + forwardX * ahead + Math.cos(radians) * side;
                    double pz = z + forwardZ * ahead + Math.sin(radians) * side;
                    paths[branch][point][0] = px;
                    paths[branch][point][1] = ground(world, px, y, pz);
                    paths[branch][point][2] = pz;
                }
            }
        }

        private void spawnParticles(Minecraft mc) {
            if (mc.effectRenderer == null || mc.gameSettings.particleSetting >= 2) return;
            Random random = new Random(started * 73 + attackerId * 15485863L);
            int count = mc.gameSettings.particleSetting == 0 ? 24 : 12;
            for (int i = 0; i < count; i++) {
                double[] point = paths[i % paths.length][1 + random.nextInt(PATH_POINTS - 2)];
                double outwardX = (point[0] - x) * .025;
                double outwardZ = (point[2] - z) * .025;
                SlamSpark spark = new SlamSpark(world, point[0], point[1] + .12, point[2],
                    outwardX + (random.nextDouble() - .5) * .15, .06 + random.nextDouble() * .25,
                    outwardZ + (random.nextDouble() - .5) * .15, 7 + random.nextInt(7));
                mc.effectRenderer.addEffect(spark);
                if ((i & 1) != 0) continue;
                int bx = MathHelper.floor_double(point[0]);
                int by = MathHelper.floor_double(point[1] - .09);
                int bz = MathHelper.floor_double(point[2]);
                if (!world.blockExists(bx, by, bz)) continue;
                Block floor = world.getBlock(bx, by, bz);
                if (!floor.getMaterial().isSolid() || floor.getRenderType() == -1) continue;
                mc.effectRenderer.addEffect(new EntityDiggingFX(world, point[0], point[1], point[2],
                    outwardX, .10 + random.nextDouble() * .17, outwardZ, floor, world.getBlockMetadata(bx, by, bz), 1)
                    .applyColourMultiplier(bx, by, bz));
            }
        }
    }

    private static final class SlamSpark extends EntityCritFX {

        private SlamSpark(World world, double x, double y, double z, double vx, double vy, double vz, int lifetime) {
            super(world, x, y, z, vx, vy, vz, .8F);
            motionX = vx;
            motionY = vy;
            motionZ = vz;
            particleAge = 0;
            particleMaxAge = lifetime;
            setRBGColorF(1, .66F, .14F);
            nextTextureIndexX();
        }

        @Override
        public int getBrightnessForRender(float partialTicks) { return 0xF000F0; }
    }
}
