package love.shirokasoke.pmx.model;

import love.shirokasoke.pmx.bridge.RenderBackendPort;
import love.shirokasoke.pmx.model.render.RenderScene;
import net.minecraft.entity.Entity;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector3f;

/**
 * 模型实例接口 - 定义加载的 MMD 模型的运行时能力。
 * 迁移自 MC-MMD-rust 1.20.x 的 ModelInstance 接口。
 */
public interface ModelInstance {

    /** 获取原生模型句柄 */
    long getModelHandle();

    /** 获取模型目录路径 */
    String getModelDir();

    /** 获取模型名称 */
    String getModelName();

    /** 渲染模型 */
    void render(Entity entity, float entityYaw, float entityPitch,
                Vector3f entityTranslation, float tickDelta,
                int packedLight, RenderScene scene);

    /** 更新模型（动画 + 蒙皮 + 物理） */
    void onUpdate(float deltaTime);

    /** 切换动画 */
    void changeAnim(long animHandle, long layer);

    /** 过渡动画 */
    void transitionAnim(long animHandle, long layer, float transitionTime);

    /** 设置动画循环 */
    void setLayerLoop(long layer, boolean loop);

    /** 重置物理 */
    void resetPhysics();

    /** 设置物理启用 */
    void setPhysicsEnabled(boolean enabled);

    /** 设置材质可见性 */
    void setMaterialVisible(int index, boolean visible);

    /** 设置头部角度 */
    void setHeadAngle(float x, float y, float z, boolean worldSpace);

    /** 设置模型位置和朝向 */
    void setPositionAndYaw(float x, float y, float z, float yaw);

    /** 释放所有资源 */
    void dispose();

    /** VRAM 使用量 */
    long getVramUsage();

    /** RAM 使用量 */
    long getRamUsage();

    /** 设置骨骼遮罩 */
    boolean setLayerBoneMask(int layer, String rootBoneName);

    /** 设置自动眨眼 */
    void setAutoBlink(boolean enabled);

    /** 设置眼球追踪 */
    void setEyeTracking(boolean enabled);
}
