package love.shirokasoke.pmx.render.entity;

import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector3f;

import love.shirokasoke.pmx.Config;
import love.shirokasoke.pmx.PmxMod;
import love.shirokasoke.pmx.client.ClientBootstrap;
import love.shirokasoke.pmx.model.ModelRepository;
import love.shirokasoke.pmx.model.anim.AnimationLibrary;
import love.shirokasoke.pmx.model.anim.EntityAnimState;
import love.shirokasoke.pmx.model.render.MutableRenderPose;
import love.shirokasoke.pmx.model.render.RenderScene;
import love.shirokasoke.pmx.render.backend.OpenGlModelInstance;

/**
 * MMD 实体渲染器 - 将 Minecraft 实体替换为 MMD 模型渲染。
 * 使用 EntityAnimState 状态机自动切换动画。
 */
public class MmdSkinRenderer extends Render {

    private static final ResourceLocation PLACEHOLDER = new ResourceLocation(
        PmxMod.MODID,
        "textures/entity/placeholder.png");

    private final String modelName;
    private String lastAnimSlot = "";

    public MmdSkinRenderer(String modelName) {
        this.modelName = modelName;
        this.shadowOpaque = 0.0f;
    }

    @Override
    public void doRender(Entity entity, double x, double y, double z, float entityYaw, float partialTicks) {

        ModelRepository repo = ClientBootstrap.getModelRepository();
        if (repo == null) return;

        // Try EntityPlayer/<name> first, then <name> directly
        OpenGlModelInstance model = repo.acquire(modelName);
        if (model == null) return;

        // Resolve animation state
        String animSlot = EntityAnimState.resolveSlot(entity);
        AnimationLibrary animLib = model.getAnimationLibrary();
        if (animLib != null && !animSlot.equals(lastAnimSlot)) {
            animLib.playSlot(animSlot);
            lastAnimSlot = animSlot;
        }

        // Calculate pose
        MutableRenderPose pose = new MutableRenderPose();
        resolvePose(entity, partialTicks, pose);

        GL11.glPushMatrix();

        GL11.glTranslated(x, y, z);

        float yaw = entity.prevRotationYaw + (entity.rotationYaw - entity.prevRotationYaw) * partialTicks;
        GL11.glRotatef(-yaw, 0.0F, 1.0F, 0.0F);

        if (entity instanceof EntityLivingBase && ((EntityLivingBase) entity).isChild()) {
            GL11.glScalef(0.5f, 0.5f, 0.5f);
        }

        GL11.glScalef(Config.modelScale, Config.modelScale, Config.modelScale);
        GL11.glTranslatef(0.0f, -1.5f, 0.0f);

        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);

        int packedLight = 0xF000F0;
        try {
            int lx = (int) Math.floor(x);
            int ly = (int) Math.floor(y + 1.0);
            int lz = (int) Math.floor(z);
            int sky = entity.worldObj.getSkyBlockTypeBrightness(net.minecraft.world.EnumSkyBlock.Sky, lx, ly, lz);
            int block = entity.worldObj.getSkyBlockTypeBrightness(net.minecraft.world.EnumSkyBlock.Block, lx, ly, lz);
            packedLight = (sky << 20) | (block << 4);
        } catch (Exception ignored) {}

        model.setPositionAndYaw(0, 0, 0, (float) Math.toRadians(-yaw));

        Vector3f trans = new Vector3f(0, 0, 0);
        model.render(entity, pose.bodyYaw, pose.bodyPitch, trans, partialTicks, packedLight, RenderScene.WORLD);

        GL11.glDisable(GL11.GL_LIGHTING);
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
            pose.bodyYaw = living.prevRenderYawOffset
                + (living.renderYawOffset - living.prevRenderYawOffset) * partialTicks;
        }
    }
}
