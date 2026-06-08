package love.shirokasoke.pmx.render.entity;

import love.shirokasoke.pmx.Config;
import love.shirokasoke.pmx.PmxMod;
import love.shirokasoke.pmx.client.ClientBootstrap;
import love.shirokasoke.pmx.model.ModelRepository;
import love.shirokasoke.pmx.model.render.MutableRenderPose;
import love.shirokasoke.pmx.model.render.RenderScene;
import love.shirokasoke.pmx.render.backend.OpenGlModelInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector3f;

/**
 * MMD 实体渲染器 - 将 Minecraft 实体替换为 MMD 模型渲染。
 * 适配 Minecraft 1.7.10 的 Render 体系。
 */
public class MmdSkinRenderer extends Render {

    private static final ResourceLocation PLACEHOLDER = new ResourceLocation(PmxMod.MODID, "textures/entity/placeholder.png");

    private final String modelName;

    public MmdSkinRenderer(String modelName) {
        this.modelName = modelName;
        this.shadowOpaque = 0.0f;
    }

    @Override
    public void doRender(Entity entity, double x, double y, double z,
                         float entityYaw, float partialTicks) {

        ModelRepository repo = ClientBootstrap.getModelRepository();
        if (repo == null) return;

        OpenGlModelInstance model = repo.acquire(modelName);
        if (model == null) return;

        // Calculate pose
        MutableRenderPose pose = new MutableRenderPose();
        resolvePose(entity, partialTicks, pose);

        GL11.glPushMatrix();

        // Apply position
        GL11.glTranslated(x, y, z);

        // Apply entity rotation
        float yaw = entity.prevRotationYaw + (entity.rotationYaw - entity.prevRotationYaw) * partialTicks;
        GL11.glRotatef(-yaw, 0.0F, 1.0F, 0.0F);

        // Baby scaling
        if (entity instanceof EntityLivingBase && ((EntityLivingBase) entity).isChild()) {
            GL11.glScalef(0.5f, 0.5f, 0.5f);
        }

        // Apply model scale
        GL11.glScalef(Config.modelScale, Config.modelScale, Config.modelScale);

        // Adjust for model center offset
        GL11.glTranslatef(0.0f, -1.5f, 0.0f);

        // Enable rendering states
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);

        // Calculate packed light
        int packedLight = 0xF000F0; // Full brightness fallback
        try {
            int lightX = (int) Math.floor(x);
            int lightY = (int) Math.floor(y + 1.0);
            int lightZ = (int) Math.floor(z);
            int brightness = entity.worldObj.getBlockLightValue(lightX, lightY, lightZ);
            int sky = entity.worldObj.getSkyBlockTypeBrightness(
                    net.minecraft.world.EnumSkyBlock.Sky, lightX, lightY, lightZ);
            int block = entity.worldObj.getSkyBlockTypeBrightness(
                    net.minecraft.world.EnumSkyBlock.Block, lightX, lightY, lightZ);
            packedLight = (sky << 20) | (block << 4);
        } catch (Exception ignored) {}

        // Set model position in native engine
        model.setPositionAndYaw(0, 0, 0, (float) Math.toRadians(-yaw));

        // Render
        Vector3f trans = new Vector3f(0, 0, 0);
        model.render(entity, pose.bodyYaw, pose.bodyPitch, trans, partialTicks, packedLight, RenderScene.WORLD);

        GL11.glDisable(GL11.GL_BLEND);
        GL11.glPopMatrix();
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return PLACEHOLDER;
    }

    private void resolvePose(Entity entity, float partialTicks, MutableRenderPose pose) {
        pose.reset();

        if (entity instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase) entity;
            float yaw = living.prevRenderYawOffset + (living.renderYawOffset - living.prevRenderYawOffset) * partialTicks;
            pose.bodyYaw = yaw;
        }
    }
}
