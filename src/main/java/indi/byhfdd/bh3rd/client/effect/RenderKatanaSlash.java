package indi.byhfdd.bh3rd.client.effect;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.combat.EntityKatanaSlash;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

/** A travelling crescent with a white-hot edge, cyan/violet corona and a shallow three-dimensional wake. */
@SideOnly(Side.CLIENT)
public final class RenderKatanaSlash extends Render {

    private static final ResourceLocation GLINT = new ResourceLocation("textures/misc/enchanted_item_glint.png");
    private static final int SAMPLES = 32;

    public RenderKatanaSlash() { shadowSize = 0; }

    @Override
    public void doRender(Entity entity, double x, double y, double z, float entityYaw, float partialTicks) {
        if (!(entity instanceof EntityKatanaSlash)) return;
        EntityKatanaSlash slash = (EntityKatanaSlash) entity;
        KatanaSlashGeometry.Frame frame = KatanaSlashGeometry.frame(slash.motionX, slash.motionY, slash.motionZ,
            slash.rotationYaw, slash.rotationPitch, slash.getStyle());
        if (frame == null) return;
        double age = slash.ticksExisted + partialTicks;
        double distanceSquared = renderManager.livingPlayer == null ? 16
            : renderManager.livingPlayer.getDistanceSqToEntity(slash);
        float opacity = KatanaSlashGeometry.opacity(age, distanceSquared);
        if (opacity <= 0) return;
        float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(x, y, z);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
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
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);

            // The bright front edge is at the tracked projectile. Every wing and wake extends aft.
            crescent(frame, .20, -.90, .87, opacity * .08f, .45f, .12f, 1);
            crescent(frame, .24, -.48, .95, opacity * .16f, .22f, .28f, 1);
            crescent(frame, .36, -.08, 1.03, opacity * .27f, .34f, .12f, 1);
            crescent(frame, .18, 0, 1, opacity * .72f, .12f, .73f, 1);
            crescent(frame, .045, 0, 1, opacity, .85f, 1, 1);
            keel(frame, opacity * .58f);
            splinters(frame, age, opacity);
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
            OpenGlHelper.setActiveTexture(activeTexture);
        }
    }

    private static void crescent(KatanaSlashGeometry.Frame frame, double width, double behind, double scale,
        float opacity, float red, float green, float blue) {
        // Twin thin faces retain a readable blade from the firing player's edge-on view.
        // Band width goes backwards along flight, so the entire crescent points towards its motion.
        for (int side = -1; side <= 1; side += 2) {
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int index = 0; index <= SAMPLES; index++) {
                double t = index / (double) SAMPLES;
                KatanaSlashGeometry.EdgePoint edge = KatanaSlashGeometry.edge(t, scale, behind);
                double thickness = side * (.018 + edge.taper * .028);
                GL11.glColor4f(red, green, blue, opacity * (float) edge.taper);
                vertex(frame, edge.across, thickness, edge.forward);
                GL11.glColor4f(red, green, blue, 0);
                vertex(frame, edge.across * .985, thickness * .25, edge.forward - width * edge.taper);
            }
            GL11.glEnd();
        }
    }

    private static void keel(KatanaSlashGeometry.Frame frame, float opacity) {
        // A fine luminous ridge supplies thickness, without turning horizontal slashes upright.
        for (int side = -1; side <= 1; side += 2) {
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int index = 0; index <= SAMPLES; index++) {
                KatanaSlashGeometry.EdgePoint edge = KatanaSlashGeometry.edge(index / (double) SAMPLES, 1, 0);
                GL11.glColor4f(.7f, .97f, 1, opacity * (float) edge.taper);
                vertex(frame, edge.across, side * .06 * edge.taper, edge.forward);
                GL11.glColor4f(.23f, .3f, 1, 0);
                vertex(frame, edge.across, side * .10 * edge.taper, edge.forward - .38 * edge.taper);
            }
            GL11.glEnd();
        }
    }

    private static void splinters(KatanaSlashGeometry.Frame frame, double age, float opacity) {
        for (int index = 0; index < 4; index++) {
            double t = ((age * .055 + index * .23) % .85) + .075;
            KatanaSlashGeometry.EdgePoint edge = KatanaSlashGeometry.edge(t, 1, -.16 - (index % 2) * .22);
            double x = edge.across;
            double y = 0;
            double z = edge.forward;
            double width = .022 * Math.sin(Math.PI * t);
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            GL11.glColor4f(.8f, 1, 1, opacity * .65f);
            vertex(frame, x, y, z);
            GL11.glColor4f(.18f, .5f, 1, 0);
            vertex(frame, x - width, y, z);
            vertex(frame, x, y + width, z);
            vertex(frame, x, y, z - .28);
            vertex(frame, x, y - width, z);
            vertex(frame, x + width, y, z);
            vertex(frame, x - width, y, z);
            GL11.glEnd();
        }
    }

    private static void vertex(KatanaSlashGeometry.Frame frame, double x, double y, double z) {
        GL11.glVertex3d(frame.x(x, y, z), frame.y(x, y, z), frame.z(x, y, z));
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) { return GLINT; }
}
