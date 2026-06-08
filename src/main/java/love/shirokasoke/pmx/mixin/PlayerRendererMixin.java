package love.shirokasoke.pmx.mixin;

import love.shirokasoke.pmx.PmxMod;
import love.shirokasoke.pmx.client.ClientBootstrap;
import love.shirokasoke.pmx.model.ModelRepository;
import love.shirokasoke.pmx.model.render.MutableRenderPose;
import love.shirokasoke.pmx.model.render.RenderScene;
import love.shirokasoke.pmx.render.backend.OpenGlModelInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin for RenderPlayer to inject MMD model rendering.
 * Replaces vanilla player rendering with MMD models.
 */
@Mixin(RenderPlayer.class)
public abstract class PlayerRendererMixin {

    @Shadow
    protected abstract void renderSpecials(AbstractClientPlayer player, float partialTicks);

    /**
     * Replace the doRender method to use MMD model rendering.
     */
    @Inject(method = "doRender",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    public void pmx$doRender(EntityLivingBase entity, double x, double y, double z,
                             float entityYaw, float partialTicks, CallbackInfo ci) {
        if (!(entity instanceof AbstractClientPlayer)) return;
        AbstractClientPlayer player = (AbstractClientPlayer) entity;

        ModelRepository repo = ClientBootstrap.getModelRepository();
        if (repo == null) return;

        // Check if this player has a custom model
        String playerName = player.getCommandSenderName();
        OpenGlModelInstance model = repo.acquire(playerName);
        if (model == null) return; // Let vanilla render

        // Resolve pose
        MutableRenderPose pose = new MutableRenderPose();
        resolvePlayerPose(player, partialTicks, pose);

        GL11.glPushMatrix();

        // Position
        GL11.glTranslated(x, y, z);

        // Rotation
        float yaw = player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks;
        GL11.glRotatef(-yaw, 0.0F, 1.0F, 0.0F);

        // Y offset for model center
        float height = entity.height;
        float scale = 1.0f;
        if (entity.isChild()) {
            scale = 0.5f;
            GL11.glScalef(scale, scale, scale);
            GL11.glTranslatef(0.0f, 0.25f, 0.0f);
        }

        // Model scale
        GL11.glScalef(1.0f, 1.0f, 1.0f);
        GL11.glTranslatef(0.0f, -height * 0.75f, 0.0f);

        // Enable states
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);

        // Light
        int packedLight = 0xF000F0;
        try {
            int lx = (int) Math.floor(x);
            int ly = (int) Math.floor(y + height);
            int lz = (int) Math.floor(z);
            int sky = entity.worldObj.getSkyBlockTypeBrightness(
                    net.minecraft.world.EnumSkyBlock.Sky, lx, ly, lz);
            int block = entity.worldObj.getSkyBlockTypeBrightness(
                    net.minecraft.world.EnumSkyBlock.Block, lx, ly, lz);
            packedLight = (sky << 20) | (block << 4);
        } catch (Exception ignored) {}

        // Update model position in native engine
        model.setPositionAndYaw(0, 0, 0, (float) Math.toRadians(-yaw));
        model.setHeadAngle(
                (float) Math.toRadians(-player.rotationPitch),
                0, 0, true);

        // Render MMD model
        Vector3f trans = new Vector3f(0, 0, 0);
        model.render(entity, pose.bodyYaw, pose.bodyPitch, trans,
                partialTicks, packedLight, RenderScene.WORLD);

        // Render armor/held items on top of MMD model
        renderSpecials(player, partialTicks);

        GL11.glPopMatrix();

        // Cancel vanilla render
        ci.cancel();
    }

    private void resolvePlayerPose(AbstractClientPlayer player, float partialTicks, MutableRenderPose pose) {
        pose.reset();
        float yaw = player.prevRenderYawOffset
                + (player.renderYawOffset - player.prevRenderYawOffset) * partialTicks;
        pose.bodyYaw = yaw;
    }
}
