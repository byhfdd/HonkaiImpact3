package indi.byhfdd.bh3rd.moon.client;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.IRenderHandler;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

/** A horizon-free nebula sphere, a fixed Earth, and a slow luminous seal drawn independently of the terrain. */
@SideOnly(Side.CLIENT)
public final class MoonSkyRenderer extends IRenderHandler {

    private static final ResourceLocation NEBULA =
        new ResourceLocation("bh3rd", "textures/environment/moon_nebula.png");
    private static final ResourceLocation EARTH =
        new ResourceLocation("bh3rd", "textures/environment/moon_earth.png");
    private static final int LONGITUDES = 64;
    private static final int LATITUDES = 32;
    private static final double SKY_RADIUS = 40;
    private static final double PLANET_DISTANCE = 32;
    private static final double PLANET_HALF_SIZE = 14;

    @Override
    public void render(float partialTicks, WorldClient world, Minecraft minecraft) {
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glColor4f(.72f, .78f, .96f, 1);
            minecraft.getTextureManager().bindTexture(NEBULA);
            drawNebula();
            drawEarth(minecraft, world.getTotalWorldTime() + partialTicks);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
            OpenGlHelper.setActiveTexture(activeTexture);
        }
    }

    private static void drawNebula() {
        Tessellator mesh = Tessellator.instance;
        // Cross-fade the panorama's wrap seam over an offset copy. The offset copy's own seam
        // lies under the opaque middle of the main panorama, so neither join forms a hard line.
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 1) {
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            }
            mesh.startDrawingQuads();
            for (int latitude = 0; latitude < LATITUDES; latitude++) {
                double v0 = latitude / (double) LATITUDES;
                double v1 = (latitude + 1) / (double) LATITUDES;
                for (int longitude = 0; longitude < LONGITUDES; longitude++) {
                    double u0 = longitude / (double) LONGITUDES;
                    double u1 = (longitude + 1) / (double) LONGITUDES;
                    double shift = pass == 0 ? (longitude < LONGITUDES / 2 ? .5 : -.5) : 0;
                    sphereVertex(mesh, u0, v0, u0 + shift, seamAlpha(u0, pass));
                    sphereVertex(mesh, u1, v0, u1 + shift, seamAlpha(u1, pass));
                    sphereVertex(mesh, u1, v1, u1 + shift, seamAlpha(u1, pass));
                    sphereVertex(mesh, u0, v1, u0 + shift, seamAlpha(u0, pass));
                }
            }
            mesh.draw();
        }
    }

    private static float seamAlpha(double u, int pass) {
        if (pass == 0) return 1;
        double fraction = Math.min(1, Math.min(u, 1 - u) / .08);
        return (float) (fraction * fraction * (3 - 2 * fraction));
    }

    private static void sphereVertex(Tessellator mesh, double u, double v, double textureU, float alpha) {
        double latitude = Math.PI * (.5 - v);
        double longitude = Math.PI * 2 * u;
        double horizontal = Math.cos(latitude) * SKY_RADIUS;
        mesh.setColorRGBA_F(.72f, .78f, .96f, alpha);
        mesh.addVertexWithUV(Math.sin(longitude) * horizontal, Math.sin(latitude) * SKY_RADIUS,
            Math.cos(longitude) * horizontal, textureU, v);
    }

    private static void drawEarth(Minecraft minecraft, double ticks) {
        GL11.glPushMatrix();
        try {
            // Tidally locked scenery: one fixed direction instead of a second rotating vanilla moon.
            // Minecraft yaw -38 faces (+X,+Z); the GL billboard initially points down -Z.
            GL11.glRotatef(-142, 0, 1, 0);
            GL11.glRotatef(32, 1, 0, 0);
            GL11.glTranslated(0, 0, -PLANET_DISTANCE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glAlphaFunc(GL11.GL_GREATER, .003f);
            GL11.glColor4f(.78f, .87f, 1, 1);
            minecraft.getTextureManager().bindTexture(EARTH);
            Tessellator mesh = Tessellator.instance;
            mesh.startDrawingQuads();
            mesh.addVertexWithUV(-PLANET_HALF_SIZE, -PLANET_HALF_SIZE, 0, 0, 1);
            mesh.addVertexWithUV(PLANET_HALF_SIZE, -PLANET_HALF_SIZE, 0, 1, 1);
            mesh.addVertexWithUV(PLANET_HALF_SIZE, PLANET_HALF_SIZE, 0, 1, 0);
            mesh.addVertexWithUV(-PLANET_HALF_SIZE, PLANET_HALF_SIZE, 0, 0, 0);
            mesh.draw();
            drawSeal(ticks);
        } finally {
            GL11.glPopMatrix();
        }
    }

    private static void drawSeal(double ticks) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GL11.glTranslated(2.1, -.4, .02);
        GL11.glRotatef(-22, 0, 0, 1);
        GL11.glScaled(.70, 1, 1);
        GL11.glRotatef((float) ((ticks % 72000) / 200), 0, 0, 1);
        float pulse = .85f + .15f * (float) Math.sin(ticks / 110);
        // A broad soft pass under the crisp geometry avoids relying on a large rune image.
        for (int pass = 0; pass < 2; pass++) {
            GL11.glLineWidth(pass == 0 ? 3 : 1);
            GL11.glColor4f(.66f, .70f, 1, (pass == 0 ? .12f : .48f) * pulse);
            circle(6.5);
            circle(7.35);
            runeMarks();
            star();
        }
    }

    private static void circle(double radius) {
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i < 128; i++) {
            double angle = Math.PI * 2 * i / 128;
            GL11.glVertex3d(Math.cos(angle) * radius, Math.sin(angle) * radius, 0);
        }
        GL11.glEnd();
    }

    private static void runeMarks() {
        for (int i = 0; i < 32; i++) {
            GL11.glPushMatrix();
            GL11.glRotated(i * 360.0 / 32, 0, 0, 1);
            GL11.glBegin(GL11.GL_LINES);
            line(0, 6.75, 0, 7.10);
            line(-.13, 6.88, .13, 7.03);
            if ((i & 1) == 0) line(-.13, 7.03, .13, 6.88);
            if (i % 3 == 0) line(.13, 6.88, .13, 6.73);
            GL11.glEnd();
            GL11.glPopMatrix();
        }
    }

    private static void star() {
        GL11.glBegin(GL11.GL_LINES);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8;
            double b = Math.PI * 2 * ((i + 3) % 8) / 8;
            line(Math.cos(a) * 3.5, Math.sin(a) * 3.5, Math.cos(b) * 3.5, Math.sin(b) * 3.5);
            line(Math.cos(a) * .7, Math.sin(a) * .7, Math.cos(a) * 5.1, Math.sin(a) * 5.1);
        }
        GL11.glEnd();
    }

    private static void line(double x0, double y0, double x1, double y1) {
        GL11.glVertex3d(x0, y0, .01);
        GL11.glVertex3d(x1, y1, .01);
    }
}
