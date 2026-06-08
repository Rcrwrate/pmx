package love.shirokasoke.pmx.mixin;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;

import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import love.shirokasoke.pmx.client.ClientBootstrap;
import love.shirokasoke.pmx.client.PlayerModelManager;
import love.shirokasoke.pmx.model.ModelRepository;
import love.shirokasoke.pmx.model.anim.AnimationLibrary;
import love.shirokasoke.pmx.model.anim.EntityAnimState;
import love.shirokasoke.pmx.model.render.MutableRenderPose;
import love.shirokasoke.pmx.model.render.RenderScene;
import love.shirokasoke.pmx.render.backend.OpenGlModelInstance;

/**
 * Mixin for RenderPlayer to inject MMD model rendering.
 * Supports both 3d-skin/<PlayerName>/ and 3d-skin/EntityPlayer/<ModelName>/
 * layouts.
 */
@Mixin(RenderPlayer.class)
public abstract class PlayerRendererMixin {

    private String lastAnimSlot = "";

    @Inject(method = "doRender", at = @At("HEAD"), cancellable = true, require = 0)
    public void pmx$doRender(AbstractClientPlayer player, double x, double y, double z, float entityYaw,
        float partialTicks, CallbackInfo ci) {

        ModelRepository repo = ClientBootstrap.getModelRepository();
        if (repo == null) return;

        // Look up model:
        // 1. PlayerModelManager (selected via Alt wheel)
        // 2. EntityPlayer/<playerName>
        // 3. Direct name match (legacy)
        String playerName = player.getCommandSenderName();
        String selectedModel = PlayerModelManager.getModel(player.getUniqueID());
        OpenGlModelInstance model = null;

        if (selectedModel != null) {
            model = repo.acquire("EntityPlayer/" + selectedModel);
        }
        if (model == null) {
            model = repo.acquire("EntityPlayer/" + playerName);
        }
        if (model == null) {
            model = repo.acquire(playerName);
        }
        if (model == null) return; // Let vanilla render

        // Resolve animation state and play
        String animSlot = EntityAnimState.resolveSlot(player);
        AnimationLibrary animLib = model.getAnimationLibrary();
        if (animLib != null && !animSlot.equals(lastAnimSlot)) {
            animLib.playSlot(animSlot);
            lastAnimSlot = animSlot;
        }

        // Resolve pose
        MutableRenderPose pose = new MutableRenderPose();
        resolvePlayerPose(player, partialTicks, pose);

        GL11.glPushMatrix();

        GL11.glTranslated(x, y, z);

        float yaw = player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks;
        GL11.glRotatef(-yaw, 0.0F, 1.0F, 0.0F);

        float height = player.height;
        if (player.isChild()) {
            GL11.glScalef(0.5f, 0.5f, 0.5f);
            GL11.glTranslatef(0.0f, 0.25f, 0.0f);
        }

        GL11.glTranslatef(0.0f, -height * 0.75f, 0.0f);

        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);

        int packedLight = 0xF000F0;
        try {
            int lx = (int) Math.floor(x);
            int ly = (int) Math.floor(y + height);
            int lz = (int) Math.floor(z);
            int sky = player.worldObj.getSkyBlockTypeBrightness(net.minecraft.world.EnumSkyBlock.Sky, lx, ly, lz);
            int block = player.worldObj.getSkyBlockTypeBrightness(net.minecraft.world.EnumSkyBlock.Block, lx, ly, lz);
            packedLight = (sky << 20) | (block << 4);
        } catch (Exception ignored) {}

        model.setPositionAndYaw(0, 0, 0, (float) Math.toRadians(-yaw));
        model.setHeadAngle((float) Math.toRadians(-player.rotationPitch), 0, 0, true);

        Vector3f trans = new Vector3f(0, 0, 0);
        model.render(player, pose.bodyYaw, pose.bodyPitch, trans, partialTicks, packedLight, RenderScene.WORLD);

        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glPopMatrix();
        ci.cancel();
    }

    private void resolvePlayerPose(AbstractClientPlayer player, float partialTicks, MutableRenderPose pose) {
        pose.reset();
        pose.bodyYaw = player.prevRenderYawOffset
            + (player.renderYawOffset - player.prevRenderYawOffset) * partialTicks;
    }
}
