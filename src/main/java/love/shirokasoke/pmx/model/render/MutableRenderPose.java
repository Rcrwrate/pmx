package love.shirokasoke.pmx.model.render;

import org.lwjgl.util.vector.Vector3f;

/**
 * 可变渲染姿态 - 承载一次渲染计算的姿态参数。
 * 迁移自 MC-MMD-rust 1.20.x 的 MutableRenderPose。
 */
public class MutableRenderPose {

    public float bodyYaw;
    public float bodyPitch;
    public final Vector3f translation = new Vector3f();

    public void reset() {
        bodyYaw = 0;
        bodyPitch = 0;
        translation.set(0, 0, 0);
    }
}
