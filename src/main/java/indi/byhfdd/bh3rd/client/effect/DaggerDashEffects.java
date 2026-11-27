package indi.byhfdd.bh3rd.client.effect;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

import java.util.ArrayDeque;
import java.util.Deque;

/** Short, world-space ribbons and impact cuts for server-confirmed dagger dashes. */
@SideOnly(Side.CLIENT)
public final class DaggerDashEffects {

    private static final DaggerDashEffects INSTANCE = new DaggerDashEffects();
    private static final int CAPACITY = 18;
    private static final int TRAIL_TICKS = 7;
    private static final int IMPACT_TICKS = 9;
    private static final double VIEW_DISTANCE_SQUARED = 42 * 42;
    private static final int VIOLET = 0x6A28FF;
    private static final int MAGENTA = 0xF33AC7;
    private static final int PINK = 0xFFB9F0;
    private static final int CORE = 0xFFF3FC;

    private final Deque<Dash> dashes = new ArrayDeque<>();
    private World world;
    private long tick;
    private static boolean initialized;

    private DaggerDashEffects() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        FMLCommonHandler.instance().bus().register(INSTANCE);
        MinecraftForge.EVENT_BUS.register(INSTANCE);
    }

    /** Called on the client thread with the actual start and end positions, at foot height. */
    public static void spawn(World world, double startX, double startY, double startZ,
        double endX, double endY, double endZ, float yaw, boolean hit) {
        Minecraft minecraft = Minecraft.getMinecraft();
        Entity camera = minecraft.renderViewEntity;
        if (world == null || world != minecraft.theWorld || !world.isRemote || camera == null
            || !Double.isFinite(startX) || !Double.isFinite(startY) || !Double.isFinite(startZ)
            || !Double.isFinite(endX) || !Double.isFinite(endY) || !Double.isFinite(endZ)
            || !Float.isFinite(yaw)) return;
        double dx = endX - startX;
        double dy = endY - startY;
        double dz = endZ - startZ;
        if (dx * dx + dy * dy + dz * dz > 64
            || Math.min(camera.getDistanceSq(startX, startY, startZ), camera.getDistanceSq(endX, endY, endZ))
                > VIEW_DISTANCE_SQUARED) return;

        INSTANCE.useWorld(world);
        if (INSTANCE.dashes.size() >= CAPACITY) INSTANCE.dashes.removeFirst();
        INSTANCE.dashes.addLast(new Dash(INSTANCE.tick, startX, startY, startZ, dx, dy, dz, yaw, hit));
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        useWorld(minecraft.theWorld);
        if (world == null || minecraft.isGamePaused()) return;
        tick++;
        while (!dashes.isEmpty() && tick - dashes.peekFirst().started >= IMPACT_TICKS) {
            dashes.removeFirst();
        }
    }

    private void useWorld(World current) {
        if (world == current) return;
        world = current;
        dashes.clear();
        tick = 0;
    }

    @SubscribeEvent
    public void render(RenderWorldLastEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        Entity camera = minecraft.renderViewEntity;
        if (dashes.isEmpty() || world != minecraft.theWorld || camera == null) return;

        double partial = event.partialTicks;
        double cameraX = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partial;
        double cameraY = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partial;
        double cameraZ = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partial;
        int detail = minecraft.gameSettings.particleSetting;
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
            | GL11.GL_LIGHTING_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_CURRENT_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(-cameraX, -cameraY, -cameraZ);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            GL14.glBlendEquation(GL14.GL_FUNC_ADD);
            GL11.glShadeModel(GL11.GL_SMOOTH);
            OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);

            GL11.glBegin(GL11.GL_TRIANGLES);
            try {
                for (Dash dash : dashes) {
                    double age = tick - dash.started + partial;
                    if (age < 0 || age >= IMPACT_TICKS) continue;
                    renderWake(dash, age, detail);
                    if (dash.hit) {
                        renderImpact(dash, age, detail);
                    } else if (dash.length >= .10 && age < 5) {
                        renderExit(dash, age);
                    }
                }
            } finally {
                GL11.glEnd();
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
            OpenGlHelper.setActiveTexture(activeTexture);
        }
    }

    private static void renderWake(Dash dash, double age, int detail) {
        if (age >= TRAIL_TICKS || dash.length < .10) return;
        float fade = fade(age, TRAIL_TICKS);
        // Keep the fast white cores narrow and taper both ends to the real travelled distance.
        trail(dash, -.37, .71, .24, .83, .15, VIOLET, fade * .42f);
        trail(dash, -.37, .71, .24, .83, .04, PINK, fade * .76f);
        trail(dash, .44, 1.13, -.21, .93, .11, MAGENTA, fade * .55f);
        trail(dash, .44, 1.13, -.21, .93, .028, CORE, fade * .78f);
        trail(dash, -.22, .13, -.06, .12, .038, VIOLET, fade * .53f);
        if (detail < 2) {
            for (int echo = 0; echo < 3; echo++) {
                double along = dash.length * (.16 + echo * .25);
                double lean = (echo - 1) * .11;
                float opacity = fade * (.22f + echo * .055f);
                // An angular fork at each waypoint reads as a separate blade afterimage.
                cut(dash, along, lean - .49, .48, lean + .26, 1.39, .14, VIOLET, opacity);
                cut(dash, along, lean - .49, .48, lean + .26, 1.39, .025, PINK, opacity * 1.35f);
                cut(dash, along - .09, lean + .38, .62, lean + .03, 1.10, .056, MAGENTA, opacity);
            }
        }
    }

    private static void renderExit(Dash dash, double age) {
        // The wake falls behind the rushing player. An exit flicker stays in their forward view.
        float strength = fade(age, 5);
        double along = dash.length + .88 + age * .060;
        for (int sign = -1; sign <= 1; sign += 2) {
            double side = sign * age * .045;
            cut(dash, along, side - sign * .33, 1.27, side + sign * .26, 1.61,
                .093, VIOLET, strength * .39f);
            cut(dash, along + .012, side - sign * .33, 1.27, side + sign * .26, 1.61,
                .026, PINK, strength * .57f);
        }
    }

    private static void renderImpact(Dash dash, double age, int detail) {
        double center = dash.length + .65;
        float fade = fade(age, IMPACT_TICKS);
        double spread = .36 + Math.min(1, age / 3.2) * .22;
        double height = .55 + Math.min(1, age / 3.2) * .22;

        for (int sign = -1; sign <= 1; sign += 2) {
            double low = 1.24 - height;
            double high = 1.24 + height;
            cut(dash, center, -sign * spread, low, sign * spread, high, .20, VIOLET, fade * .55f);
            cut(dash, center, -sign * spread, low, sign * spread, high, .085, MAGENTA, fade * .92f);
            cut(dash, center + .013, -sign * spread, low, sign * spread, high, .022, CORE, fade);
        }

        double arcRadius = .22 + age * .12;
        int segments = detail >= 2 ? 12 : 20;
        for (int segment = 0; segment < segments; segment++) {
            if (segment % 5 == 4) continue;
            double angle = segment * Math.PI * 2 / segments + age * .17;
            double next = (segment + 1) * Math.PI * 2 / segments + age * .17;
            arcSegment(dash, center - age * .022, 1.24, arcRadius, angle, next, fade * .62f);
        }
        if (detail < 2) sparks(dash, center, age, fade, detail == 0 ? 14 : 7);
    }

    private static void sparks(Dash dash, double center, double age, float fade, int count) {
        for (int spark = 0; spark < count; spark++) {
            double angle = spark * 2.3999632297;
            double speed = .09 + spark % 4 * .039;
            double radius = .12 + age * speed;
            double x = Math.cos(angle) * radius;
            double y = 1.24 + Math.sin(angle) * radius - age * age * .004;
            double travel = center + age * ((spark % 3) - 1) * .063;
            int color = spark % 3 == 0 ? MAGENTA : PINK;
            dash.vertex(x, y, travel, color, fade * .89f);
            dash.vertex(x - Math.cos(angle + .5) * .13, y - Math.sin(angle + .5) * .13,
                travel - .17, color, 0);
            dash.vertex(x - Math.cos(angle - .5) * .13, y - Math.sin(angle - .5) * .13,
                travel - .17, color, 0);
        }
    }

    private static void trail(Dash dash, double x0, double y0, double x1, double y1,
        double width, int color, float alpha) {
        double middle = dash.length * .72;
        double x = x0 + (x1 - x0) * .72;
        double y = y0 + (y1 - y0) * .72;
        for (int sign = -1; sign <= 1; sign += 2) {
            dash.vertex(x0, y0, 0, color, 0);
            dash.vertex(x, y, middle, color, alpha);
            dash.vertex(x + sign * width * .25, y + sign * width, middle, color, 0);
            dash.vertex(x, y, middle, color, alpha);
            dash.vertex(x1, y1, dash.length, color, 0);
            dash.vertex(x + sign * width * .25, y + sign * width, middle, color, 0);
        }
    }

    /** A tapered slash with a bright ridge and transparent edges. */
    private static void cut(Dash dash, double along, double x0, double y0, double x1, double y1,
        double width, int color, float alpha) {
        double x = (x0 + x1) * .50;
        double y = (y0 + y1) * .50;
        double length = Math.hypot(x1 - x0, y1 - y0);
        double perpendicularX = (y1 - y0) * width / length;
        double perpendicularY = (x0 - x1) * width / length;
        for (int sign = -1; sign <= 1; sign += 2) {
            dash.vertex(x0, y0, along - .14, color, alpha * .05f);
            dash.vertex(x, y, along, color, alpha);
            dash.vertex(x + sign * perpendicularX, y + sign * perpendicularY, along - .10, color, 0);
            dash.vertex(x, y, along, color, alpha);
            dash.vertex(x1, y1, along - .14, color, alpha * .05f);
            dash.vertex(x + sign * perpendicularX, y + sign * perpendicularY, along - .10, color, 0);
        }
    }

    private static void arcSegment(Dash dash, double along, double y, double radius,
        double angle, double next, float alpha) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double nextCos = Math.cos(next);
        double nextSin = Math.sin(next);
        double outer = radius + .10;
        dash.vertex(cos * radius, y + sin * radius * .81, along, PINK, alpha);
        dash.vertex(nextCos * radius, y + nextSin * radius * .81, along, PINK, alpha);
        dash.vertex(cos * outer, y + sin * outer * .81, along - .13, VIOLET, 0);
        dash.vertex(nextCos * radius, y + nextSin * radius * .81, along, PINK, alpha);
        dash.vertex(nextCos * outer, y + nextSin * outer * .81, along - .13, VIOLET, 0);
        dash.vertex(cos * outer, y + sin * outer * .81, along - .13, VIOLET, 0);
    }

    private static float fade(double age, int duration) {
        double left = Math.max(0, 1 - age / duration);
        return (float) (left * left);
    }

    private static final class Dash {
        private final long started;
        private final double startX, startY, startZ;
        private final double heightChange, length, forwardX, forwardZ;
        private final boolean hit;

        private Dash(long started, double startX, double startY, double startZ,
            double dx, double dy, double dz, float yaw, boolean hit) {
            this.started = started;
            this.startX = startX;
            this.startY = startY;
            this.startZ = startZ;
            heightChange = dy;
            length = Math.hypot(dx, dz);
            double heading = Math.toRadians(yaw);
            forwardX = length > 1.0E-4 ? dx / length : -Math.sin(heading);
            forwardZ = length > 1.0E-4 ? dz / length : Math.cos(heading);
            this.hit = hit;
        }

        private void vertex(double side, double height, double along, int color, float alpha) {
            double progress = length > 1.0E-4 ? Math.max(0, Math.min(1, along / length)) : 1;
            GL11.glColor4f(((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F,
                (color & 255) / 255F, alpha);
            GL11.glVertex3d(startX + forwardX * along + forwardZ * side,
                startY + heightChange * progress + height, startZ + forwardZ * along - forwardX * side);
        }
    }
}
