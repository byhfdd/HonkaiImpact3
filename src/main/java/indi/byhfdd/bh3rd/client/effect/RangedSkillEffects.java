package indi.byhfdd.bh3rd.client.effect;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.network.RangedSkillNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

import java.util.ArrayDeque;
import java.util.Deque;

/** Layered, untextured effects for the server-confirmed bow and summoner skills. */
@SideOnly(Side.CLIENT)
public final class RangedSkillEffects {
    private static final RangedSkillEffects INSTANCE = new RangedSkillEffects();
    private static final int EFFECT_LIMIT = 32;
    private static final double VIEW_DISTANCE_SQUARED = 56 * 56;
    private static final double TAU = Math.PI * 2;
    private static final int FROST = 0x4D9DFF;
    private static final int AQUA = 0x7CF3FF;
    private static final int ROSE = 0xFF98BE;
    private static final int PEARL = 0xFFF7ED;
    private static final int INDIGO = 0x5332F1;
    private static final int PLUM = 0xD85AEA;
    private static final int LILAC = 0xF3C1FF;
    private static final Point UP = new Point(0, 1, 0);
    private static final Point FORWARD = new Point(0, 0, 1);
    private static final Point RIGHT = new Point(1, 0, 0);

    private final Deque<Effect> effects = new ArrayDeque<>();
    private World world;
    private long tick;
    private static boolean initialized;

    private RangedSkillEffects() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        FMLCommonHandler.instance().bus().register(INSTANCE);
        MinecraftForge.EVENT_BUS.register(INSTANCE);
    }

    public static void spawn(World world, int kind, double sx, double sy, double sz,
        double ex, double ey, double ez, int entityId) {
        Minecraft minecraft = Minecraft.getMinecraft();
        Entity camera = minecraft.renderViewEntity;
        if (world == null || world != minecraft.theWorld || !world.isRemote || camera == null
            || kind < RangedSkillNetwork.BOW_LAUNCH || kind > RangedSkillNetwork.BOW_RICOCHET) return;
        Point start = new Point(sx, sy, sz);
        Point end = new Point(ex, ey, ez);
        if (!start.finite() || !end.finite() || start.distanceSquared(end) > 64 * 64
            || Math.min(camera.getDistanceSq(sx, sy, sz), camera.getDistanceSq(ex, ey, ez)) > VIEW_DISTANCE_SQUARED) return;

        INSTANCE.useWorld(world);
        if (INSTANCE.effects.size() >= EFFECT_LIMIT) INSTANCE.effects.removeFirst();
        INSTANCE.effects.addLast(new Effect(kind, INSTANCE.tick, start, end, entityId));
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        useWorld(minecraft.theWorld);
        if (world == null || minecraft.isGamePaused()) return;
        tick++;
        for (Effect effect : effects) {
            if (effect.arrow != null) effect.arrow.update(world, tick);
        }
        effects.removeIf(effect -> !effect.alive(tick - effect.started, tick));
    }

    private void useWorld(World current) {
        if (world == current) return;
        world = current;
        effects.clear();
        tick = 0;
    }

    @SubscribeEvent
    public void onRenderWorld(RenderWorldLastEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        Entity viewer = minecraft.renderViewEntity;
        if (effects.isEmpty() || world != minecraft.theWorld || viewer == null) return;
        double partial = event.partialTicks;
        Point camera = interpolated(viewer, partial);
        int detail = minecraft.gameSettings.particleSetting;
        int previousTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
            | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_TEXTURE_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(-camera.x, -camera.y, -camera.z);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_FOG);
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
                for (Effect effect : effects) {
                    if (effect.near(camera)) render(effect, camera, detail, partial);
                }
            } finally {
                GL11.glEnd();
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
            OpenGlHelper.setActiveTexture(previousTexture);
        }
    }

    private void render(Effect effect, Point camera, int detail, double partial) {
        double age = tick - effect.started + partial;
        if (age < 0) return;
        switch (effect.kind) {
            case RangedSkillNetwork.BOW_LAUNCH:
            case RangedSkillNetwork.BOW_RICOCHET:
                drawArrow(effect, camera, age, partial, detail);
                break;
            case RangedSkillNetwork.BOW_BLOOM:
                drawFlower(effect, age, detail, 0);
                break;
            case RangedSkillNetwork.BOW_SHATTER:
                drawFlower(effect, age, detail, 1);
                break;
            case RangedSkillNetwork.BOW_BURST:
                drawFlower(effect, age, detail, 2);
                break;
            case RangedSkillNetwork.SCYTHE_SIGIL:
                drawSigil(effect, age, detail);
                break;
            case RangedSkillNetwork.SCYTHE_POUNCE:
                drawPounce(effect, age, camera, detail);
                break;
            case RangedSkillNetwork.SCYTHE_FINISH:
                drawClaws(effect, age, camera, detail, true);
                break;
            case RangedSkillNetwork.SCYTHE_CUT:
                drawClaws(effect, age, camera, detail, false);
                break;
            default:
                break;
        }
    }

    private void drawArrow(Effect effect, Point camera, double age, double partial, int detail) {
        ArrowTrail trail = effect.arrow;
        boolean ricochet = effect.kind == RangedSkillNetwork.BOW_RICOCHET;
        Point direction = effect.end.minus(effect.start).unit(FORWARD);
        if (!ricochet && age < 4) {
            float fade = fade(age, 4);
            Point pivot = effect.start.plus(direction.scaled(1.15 + age * .20));
            Point right = horizontalSide(direction);
            Point up = direction.cross(right).unit(UP);
            for (int index = 0; index < 4; index++) {
                double angle = index * TAU / 4 + .42 + age * .15;
                Point ray = right.scaled(Math.cos(angle)).plus(up.scaled(Math.sin(angle)));
                Point tip = pivot.plus(ray.scaled(.17 + age * .035));
                Point root = tip.minus(direction.scaled(.58 + age * .08));
                ribbon(root, tip, camera, .095, FROST, fade * .63F, 0);
                ribbon(root, tip, camera, .021, PEARL, fade, 0);
            }
        }
        float life = trail.disappeared < 0 ? 1 : fade(tick - trail.disappeared + partial, 5);
        if (life <= 0 || trail.count == 0) return;
        Entity arrow = world.getEntityByID(trail.entityId);
        boolean tracking = arrow != null && trail.disappeared < 0;
        Point head = tracking ? interpolated(arrow, partial) : trail.points[trail.count - 1];
        int segments = Math.max(1, trail.count - 1);
        Point old = trail.points[0];
        for (int index = 1; index <= segments; index++) {
            Point next = index == segments ? head : trail.points[index];
            double step = old.distanceSquared(next);
            if (step < .00005 || step > 144) {
                old = next;
                continue;
            }
            float opacity = life * index / segments;
            if (ricochet) {
                ribbon(old, next, camera, .07, ROSE, opacity * .75F, opacity * .3F);
                ribbon(old, next, camera, .018, PEARL, opacity, opacity * .55F);
                old = next;
                continue;
            }
            ribbon(old, next, camera, .025 + .045 * opacity, FROST, opacity * .69F, opacity * .45F);
            ribbon(old, next, camera, .01 + .014 * opacity, AQUA, opacity * .86F, opacity * .68F);
            ribbon(old, next, camera, .007, PEARL, opacity, opacity * .85F);
            if (detail < 2) {
                Point lateral = horizontalSide(next.minus(old).unit(direction));
                double spiral = (tick * .33 + index * .9);
                Point offset = UP.scaled(Math.sin(spiral) * .145).plus(lateral.scaled(Math.cos(spiral) * .145));
                Point inset = UP.scaled(Math.sin(spiral - .9) * .145)
                    .plus(lateral.scaled(Math.cos(spiral - .9) * .145));
                ribbon(old.plus(inset), next.plus(offset), camera, .028, ROSE, opacity * .43F, opacity * .22F);
                ribbon(old.minus(inset), next.minus(offset), camera, .023, AQUA, opacity * .57F, opacity * .28F);
            }
            old = next;
        }
    }

    private static void drawFlower(Effect effect, double age, int detail, int form) {
        boolean charging = form == 0;
        boolean cosmetic = form == 1;
        double duration = charging ? 7 : cosmetic ? 9 : 14;
        if (age >= duration) return;
        double phase = age / duration;
        Point center = effect.end.plus(UP.scaled(cosmetic ? .08 : .15));
        Point normal = cosmetic ? effect.start.minus(effect.end).unit(UP) : UP;
        Point axis = normal.cross(Math.abs(normal.y) > .85 ? FORWARD : UP).unit(FORWARD);
        Point other = normal.cross(axis).unit(UP);
        float opacity = charging ? (.43F + .49F * (float) phase) * fade(Math.max(0, age - 5.7), 1.3)
            : fade(age, duration);
        double radius = charging ? .45 + 1.0 * Math.pow(1 - phase, 2) : cosmetic ? .22 + phase * .58 : .53 + Math.sqrt(phase) * 2.45;
        ring(center, axis, other, radius, cosmetic ? .055 : .085, cosmetic ? ROSE : AQUA, opacity * .74F,
            detail >= 2 ? 16 : 24, age * (charging ? -.19 : .07), charging ? 4 : 6);
        if (!charging && !cosmetic) {
            ring(center.plus(UP.scaled(.10 + phase * .34)), axis, other, radius * .68, .065, ROSE, opacity * .56F,
                16, -.18 * age, 4);
        }
        double length = charging ? .19 + .36 * phase : cosmetic ? .26 + phase * .34 : .70 + Math.sqrt(phase) * 1.65;
        for (int petal = 0; petal < 5; petal++) {
            double angle = petal * TAU / 5 + effect.seed + age * (charging ? -.16 : .055);
            Point heading = axis.scaled(Math.cos(angle)).plus(other.scaled(Math.sin(angle)));
            Point tangent = other.scaled(Math.cos(angle)).minus(axis.scaled(Math.sin(angle)));
            Point root = center.plus(heading.scaled(length * .11));
            Point spine = center.plus(heading.scaled(length * .59)).plus(normal.scaled(length * .24));
            Point tip = center.plus(heading.scaled(length)).plus(normal.scaled(length * .47));
            Point left = center.plus(heading.scaled(length * .47)).plus(tangent.scaled(length * .29))
                .plus(normal.scaled(length * .085));
            Point right = left.minus(tangent.scaled(length * .58));
            facet(root, right, spine, ROSE, opacity * .73F);
            facet(root, left, spine, AQUA, opacity * .78F);
            facet(tip, right, spine, FROST, opacity * .83F);
            facet(tip, left, spine, PEARL, opacity);
            if (detail < 2) {
                Point mote = center.plus(heading.scaled(radius + .20)).plus(normal.scaled(.31 + phase * .29));
                facet(mote.minus(tangent.scaled(.084)), mote.plus(heading.scaled(.23)),
                    mote.plus(tangent.scaled(.06)), petal % 2 == 0 ? PEARL : ROSE, opacity * .69F);
            }
        }
    }

    private static void drawSigil(Effect effect, double age, int detail) {
        if (age >= 14) return;
        Point center = effect.end.plus(UP.scaled(.036));
        float alpha = fade(age, 14);
        double radius = .48 + .26 * Math.min(1, age / 4);
        ring(center, RIGHT, FORWARD, radius, .10, INDIGO, alpha * .76F, 24, effect.seed + age * .067, 4);
        ring(center.plus(UP.scaled(.016)), RIGHT, FORWARD, radius * .68, .036, PLUM, alpha * .90F, 16,
            effect.seed - .10 * age, 4);
        int runes = detail >= 2 ? 4 : 8;
        for (int rune = 0; rune < runes; rune++) {
            double angle = rune * TAU / runes + effect.seed - age * .05;
            Point direction = new Point(Math.cos(angle), 0, Math.sin(angle));
            Point side = horizontalSide(direction);
            Point glyph = center.plus(direction.scaled(radius * 1.04)).plus(UP.scaled(.028 * age));
            facet(glyph.minus(direction.scaled(.16)), glyph.plus(side.scaled(.078)),
                glyph.plus(direction.scaled(.11)), PLUM, alpha * .72F);
            facet(glyph.minus(direction.scaled(.09)), glyph.minus(side.scaled(.05)),
                glyph.plus(direction.scaled(.11)), LILAC, alpha * .86F);
        }
    }

    private void drawPounce(Effect effect, double age, Point camera, int detail) {
        if (age >= 9) return;
        double progress = Math.min(1, age / 3.4);
        float opacity = fade(Math.max(0, age - 2), 7);
        if (age <= 3.4) {
            Entity target = world.getEntityByID(effect.entityId);
            if (target instanceof EntityLivingBase && target.isEntityAlive()) {
                Point candidate = new Point(target.posX, target.boundingBox.minY + target.height * .45, target.posZ);
                if (candidate.distanceSquared(effect.end) < 9) effect.aim = candidate;
            }
        }
        Point direction = effect.aim.minus(effect.start).unit(FORWARD);
        Point side = horizontalSide(direction);
        double tail = Math.max(0, progress - .70);
        double rise = .33 + Math.min(.78, Math.sqrt(effect.start.distanceSquared(effect.aim)) * .11);
        Point previous = leapPoint(effect, tail, rise);
        for (int section = 1; section <= 6; section++) {
            double part = tail + (progress - tail) * section / 6;
            Point next = leapPoint(effect, part, rise);
            float glow = opacity * section / 6;
            ribbon(previous, next, camera, .12 + .09 * section / 6, INDIGO, glow * .60F, glow * .24F);
            ribbon(previous.plus(side.scaled(.15)), next.plus(side.scaled(.15)), camera, .06, PLUM, glow * .84F, glow * .37F);
            if (detail < 2) {
                ribbon(previous.minus(side.scaled(.12)), next.minus(side.scaled(.12)), camera, .041, LILAC, glow * .74F, glow * .32F);
            }
            previous = next;
        }
        if (age < 4.6) {
            Point head = leapPoint(effect, progress, rise);
            drawSpirit(head, new Point(direction.x, 0, direction.z).unit(FORWARD), side, opacity * fade(Math.max(0, age - 3.0), 1.6));
        }
    }

    private static Point leapPoint(Effect effect, double progress, double rise) {
        return effect.start.mix(effect.aim, progress).plus(UP.scaled(Math.sin(progress * Math.PI) * rise));
    }

    private static void drawSpirit(Point head, Point forward, Point side, float alpha) {
        Point nose = head.plus(forward.scaled(.32));
        Point brow = head.plus(UP.scaled(.18));
        Point spine = head.minus(forward.scaled(.54)).plus(UP.scaled(.12));
        Point tail = head.minus(forward.scaled(.95)).plus(UP.scaled(.27));
        for (int sign = -1; sign <= 1; sign += 2) {
            Point cheek = head.plus(side.scaled(sign * .23)).minus(UP.scaled(.065));
            Point shoulder = spine.plus(side.scaled(sign * .28));
            Point ear = head.minus(forward.scaled(.23)).plus(side.scaled(sign * .26)).plus(UP.scaled(.46));
            Point forepaw = cheek.plus(forward.scaled(.18)).minus(UP.scaled(.36));
            Point hindpaw = shoulder.minus(forward.scaled(.25)).minus(UP.scaled(.39));
            facet(nose, cheek, brow, PLUM, alpha * .92F);
            facet(cheek, brow, ear, LILAC, alpha * .77F);
            facet(ear, shoulder, brow, INDIGO, alpha * .87F);
            facet(cheek, forepaw, shoulder, PLUM, alpha * .65F);
            facet(shoulder, hindpaw, tail, INDIGO, alpha * .82F);
            Point eye = head.plus(side.scaled(sign * .147)).plus(forward.scaled(.093)).plus(UP.scaled(.093));
            facet(eye.minus(side.scaled(sign * .069)), eye.plus(UP.scaled(.046)),
                eye.plus(side.scaled(sign * .070)).minus(forward.scaled(.055)), PEARL, alpha);
        }
    }

    private static void drawClaws(Effect effect, double age, Point camera, int detail, boolean finale) {
        double duration = finale ? 13 : 7;
        if (age >= duration) return;
        float alpha = fade(age, duration);
        Point fromCamera = effect.end.minus(camera);
        Point direction = new Point(fromCamera.x, 0, fromCamera.z).unit(FORWARD);
        Point side = horizontalSide(direction);
        Point center = effect.start.plus(UP.scaled(.13));
        int strikes = finale ? 4 : 2;
        double scale = finale ? 1.27 + age * .04 : .84 + age * .025;
        int cutDirection = Math.sin(effect.seed) > 0 ? -1 : 1;
        for (int index = 0; index < strikes; index++) {
            int sign = finale ? 1 - 2 * (index % 2) : cutDirection;
            double offset = finale ? (index < 2 ? -.15 : .23) : (index - .5) * .23;
            Point high = center.plus(side.scaled(sign * scale * .76 + offset)).plus(UP.scaled(scale * .70))
                .minus(direction.scaled(.32));
            Point middle = center.plus(side.scaled(offset + sign * .14)).plus(UP.scaled(scale * .15))
                .plus(direction.scaled(.11));
            Point low = center.minus(side.scaled(sign * scale * .71 - offset)).minus(UP.scaled(scale * .62))
                .minus(direction.scaled(.40));
            ribbon(high, middle, camera, scale * .22, INDIGO, alpha * .59F, 0);
            ribbon(middle, low, camera, scale * .25, INDIGO, 0, alpha * .63F);
            ribbon(high, middle, camera, scale * .097, PLUM, alpha * .85F, 0);
            ribbon(middle, low, camera, scale * .099, PLUM, 0, alpha * .92F);
            ribbon(high, middle, camera, scale * .028, LILAC, alpha, alpha * .11F);
            ribbon(middle, low, camera, scale * .023, PEARL, alpha * .06F, alpha);
        }
        if (finale) {
            double radius = .4 + 1.94 * Math.sqrt(age / duration);
            ring(effect.end.plus(UP.scaled(.047)), side, direction, radius, .11,
                PLUM, alpha * .80F, detail >= 2 ? 16 : 24, age * .095, 4);
            int count = detail >= 2 ? 5 : 12;
            for (int index = 0; index < count; index++) {
                double angle = index * TAU / count + effect.seed;
                Point vector = new Point(Math.cos(angle), 0, Math.sin(angle));
                Point shard = center.plus(vector.scaled(radius * (.61 + index % 3 * .18)))
                    .plus(UP.scaled(age * (.055 + (index % 3) * .032)));
                facet(shard.minus(vector.scaled(.19)), shard.plus(UP.scaled(.19)),
                    shard.plus(vector.scaled(.16)), index % 3 == 0 ? PEARL : LILAC, alpha * .68F);
            }
        }
    }

    private static void ring(Point center, Point axis, Point other, double radius, double width, int color,
        float alpha, int segments, double rotation, int gapEvery) {
        for (int index = 0; index < segments; index++) {
            if ((index + 1) % gapEvery == 0) continue;
            double angle = index * TAU / segments + rotation;
            double nextAngle = (index + 1) * TAU / segments + rotation;
            Point ray = axis.scaled(Math.cos(angle)).plus(other.scaled(Math.sin(angle)));
            Point nextRay = axis.scaled(Math.cos(nextAngle)).plus(other.scaled(Math.sin(nextAngle)));
            Point a = center.plus(ray.scaled(radius));
            Point b = center.plus(nextRay.scaled(radius));
            Point c = center.plus(ray.scaled(radius + width));
            Point d = center.plus(nextRay.scaled(radius + width));
            vertex(a, color, alpha);
            vertex(b, color, alpha);
            vertex(c, color, 0);
            vertex(c, color, 0);
            vertex(b, color, alpha);
            vertex(d, color, 0);
        }
    }

    private static void ribbon(Point start, Point end, Point camera, double width, int color, float head, float tail) {
        Point length = end.minus(start);
        if (length.lengthSquared() < .000001) return;
        Point side = length.cross(camera.minus(start.mix(end, .5))).unit(horizontalSide(length)).scaled(width);
        for (int sign = -1; sign <= 1; sign += 2) {
            Point left = start.plus(side.scaled(sign));
            Point right = end.plus(side.scaled(sign));
            vertex(start, color, tail);
            vertex(end, color, head);
            vertex(left, color, 0);
            vertex(end, color, head);
            vertex(right, color, 0);
            vertex(left, color, 0);
        }
    }

    private static void facet(Point tip, Point rim, Point ridge, int color, float alpha) {
        vertex(tip, color, alpha * .24F);
        vertex(rim, color, alpha * .48F);
        vertex(ridge, color, alpha);
    }

    private static void vertex(Point point, int color, float alpha) {
        GL11.glColor4f(((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F,
            (color & 255) / 255F, Math.max(0, Math.min(1, alpha)));
        GL11.glVertex3d(point.x, point.y, point.z);
    }

    private static Point interpolated(Entity entity, double partial) {
        return new Point(entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partial,
            entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partial,
            entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partial);
    }

    private static Point horizontalSide(Point direction) {
        return new Point(direction.z, 0, -direction.x).unit(RIGHT);
    }

    private static float fade(double age, double duration) {
        double remaining = Math.max(0, Math.min(1, 1 - age / duration));
        return (float) (remaining * remaining);
    }

    private static final class Effect {
        private final int kind;
        private final int entityId;
        private final long started;
        private final Point start, end;
        private final double seed;
        private final ArrowTrail arrow;
        private Point aim;

        private Effect(int kind, long started, Point start, Point end, int entityId) {
            this.kind = kind;
            this.entityId = entityId;
            this.started = started;
            this.start = start;
            this.end = end;
            aim = end;
            seed = (started * .71 + start.x * .23 + end.z * .36) % TAU;
            arrow = kind == RangedSkillNetwork.BOW_LAUNCH || kind == RangedSkillNetwork.BOW_RICOCHET
                ? new ArrowTrail(start, entityId, started) : null;
        }

        private boolean near(Point point) {
            return point.distanceSquared(start) <= VIEW_DISTANCE_SQUARED
                || point.distanceSquared(end) <= VIEW_DISTANCE_SQUARED
                || arrow != null && point.distanceSquared(arrow.points[arrow.count - 1]) <= VIEW_DISTANCE_SQUARED;
        }

        private boolean alive(long age, long now) {
            return arrow != null ? age < 65 && (arrow.disappeared < 0 || now - arrow.disappeared < 5)
                : age < 14;
        }
    }

    private static final class ArrowTrail {
        private final Point[] points = new Point[7];
        private final int entityId;
        private final long started;
        private int count = 1;
        private int idle;
        private boolean seen;
        private long disappeared = -1;

        private ArrowTrail(Point origin, int entityId, long started) {
            points[0] = origin;
            this.entityId = entityId;
            this.started = started;
        }

        private void update(World world, long tick) {
            if (disappeared >= 0) return;
            Entity arrow = world.getEntityByID(entityId);
            if (arrow == null || arrow.isDead) {
                if (seen || tick - started > 6) disappeared = tick;
                return;
            }
            seen = true;
            Point sampled = new Point(arrow.posX, arrow.posY, arrow.posZ);
            if (!sampled.finite()) {
                disappeared = tick;
                return;
            }
            double distance = sampled.distanceSquared(points[count - 1]);
            if (distance < .0004) {
                if (++idle >= 3) disappeared = tick;
                return;
            }
            idle = 0;
            if (distance > 144) count = 0;
            if (count == points.length) {
                System.arraycopy(points, 1, points, 0, count - 1);
                count--;
            }
            points[count++] = sampled;
        }
    }

    private static final class Point {
        private final double x, y, z;

        private Point(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        private Point plus(Point other) { return new Point(x + other.x, y + other.y, z + other.z); }
        private Point minus(Point other) { return new Point(x - other.x, y - other.y, z - other.z); }
        private Point scaled(double amount) { return new Point(x * amount, y * amount, z * amount); }
        private Point cross(Point other) { return new Point(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x); }
        private Point mix(Point other, double amount) { return plus(other.minus(this).scaled(amount)); }
        private double lengthSquared() { return x * x + y * y + z * z; }
        private double distanceSquared(Point other) { return minus(other).lengthSquared(); }
        private boolean finite() { return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z); }

        private Point unit(Point fallback) {
            double square = lengthSquared();
            return square > .0000001 ? scaled(1 / Math.sqrt(square)) : fallback;
        }
    }
}
