package indi.byhfdd.bh3rd.moon.robot;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.moon.machine.EntityMarkTwo;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Small floating exploration robot with an original box model and the base's black/green panel palette. */
@SideOnly(Side.CLIENT)
public final class RenderMarkTwo extends RenderLiving {

    private static final ResourceLocation TEXTURE = new ResourceLocation("bh3rd", "textures/blocks/moon_machine_workshop.png");

    public RenderMarkTwo() {
        super(new ModelMarkTwo(), 0.25F);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return TEXTURE;
    }

    @Override
    protected void preRenderCallback(EntityLivingBase entity, float partialTicks) {
        float bob = (float) Math.sin((entity.ticksExisted + partialTicks) * 0.13F) * 0.07F;
        GL11.glTranslatef(0.0F, bob + 0.15F, 0.0F);
        GL11.glScalef(1.25F, 1.25F, 1.25F);
    }

    private static final class ModelMarkTwo extends ModelBase {

        private final ModelRenderer body;
        private final ModelRenderer leftEar;
        private final ModelRenderer rightEar;
        private final ModelRenderer thruster;

        private ModelMarkTwo() {
            textureWidth = textureHeight = 32;
            body = new ModelRenderer(this, 0, 0);
            body.addBox(-4, -5, -3, 8, 7, 6);
            body.setRotationPoint(0, 15, 0);
            leftEar = new ModelRenderer(this, 0, 0);
            leftEar.addBox(-1, -8, -1, 2, 7, 2);
            leftEar.setRotationPoint(-3, 11, 0);
            rightEar = new ModelRenderer(this, 0, 0);
            rightEar.addBox(-1, -8, -1, 2, 7, 2);
            rightEar.setRotationPoint(3, 11, 0);
            thruster = new ModelRenderer(this, 0, 0);
            thruster.addBox(-2, -1, -2, 4, 3, 4);
            thruster.setRotationPoint(0, 18, 0);
        }

        @Override
        public void render(Entity entity, float limbSwing, float amount, float age, float yaw, float pitch, float scale) {
            body.rotateAngleY = yaw / 57.29578F;
            body.rotateAngleX = pitch / 57.29578F * 0.25F;
            boolean scanning = entity instanceof EntityMarkTwo && ((EntityMarkTwo) entity).isScanning();
            leftEar.rotateAngleZ = -0.12F - (scanning ? 0.12F : 0.02F) * (float) Math.sin(age * .2F);
            rightEar.rotateAngleZ = -leftEar.rotateAngleZ;
            body.render(scale);
            leftEar.render(scale);
            rightEar.render(scale);
            thruster.render(scale);
        }
    }
}
