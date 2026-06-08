package love.shirokasoke.pmx.bridge;

import java.nio.ByteBuffer;

import love.shirokasoke.pmx.jni.NativeFunc;

/**
 * Native 桥接实现 - Java 调用 Rust JNI 的统一入口。
 * 迁移并简化自 MC-MMD-rust 1.20.x 的 NativeRuntimeBridge。
 */
public class NativeBridge implements RenderBackendPort {

    private static volatile NativeBridge instance;

    private NativeFunc func;

    private NativeBridge() {
        this.func = NativeFunc.getInst();
    }

    public static NativeBridge get() {
        if (instance == null) {
            synchronized (NativeBridge.class) {
                if (instance == null) {
                    instance = new NativeBridge();
                }
            }
        }
        return instance;
    }

    private NativeFunc f() {
        return func;
    }

    @Override
    public long loadPmxModel(String path, String dir, long layerCount) {
        return f().LoadModelPMX(path, dir, layerCount);
    }

    @Override
    public long loadPmdModel(String path, String dir, long layerCount) {
        return f().LoadModelPMD(path, dir, layerCount);
    }

    @Override
    public void deleteModel(long handle) {
        f().DeleteModel(handle);
    }

    @Override
    public void updateModel(long handle, float deltaTime) {
        f().UpdateModel(handle, deltaTime);
    }

    @Override
    public void updateAnimationOnly(long handle, float deltaTime) {
        f().UpdateAnimationOnly(handle, deltaTime);
    }

    @Override
    public long getVertexCount(long handle) {
        return f().GetVertexCount(handle);
    }

    @Override
    public long getIndexCount(long handle) {
        return f().GetIndexCount(handle);
    }

    @Override
    public int getIndexElementSize(long handle) {
        return (int) f().GetIndexElementSize(handle);
    }

    @Override
    public long getIndexDataAddress(long handle) {
        return f().GetIndices(handle);
    }

    @Override
    public long getPositionDataAddress(long handle) {
        return f().GetPoss(handle);
    }

    @Override
    public long getNormalDataAddress(long handle) {
        return f().GetNormals(handle);
    }

    @Override
    public long getUvDataAddress(long handle) {
        return f().GetUVs(handle);
    }

    @Override
    public int getMaterialCount(long handle) {
        return (int) f().GetMaterialCount(handle);
    }

    @Override
    public String getMaterialTexturePath(long handle, int index) {
        return f().GetMaterialTex(handle, index);
    }

    @Override
    public String getMaterialName(long handle, int index) {
        return f().GetMaterialName(handle, index);
    }

    @Override
    public boolean isMaterialVisible(long handle, int index) {
        return f().IsMaterialVisible(handle, index);
    }

    @Override
    public void setMaterialVisible(long handle, int index, boolean visible) {
        f().SetMaterialVisible(handle, index, visible);
    }

    @Override
    public void setAllMaterialsVisible(long handle, boolean visible) {
        f().SetAllMaterialsVisible(handle, visible);
    }

    @Override
    public int getSubMeshCount(long handle) {
        return (int) f().GetSubMeshCount(handle);
    }

    @Override
    public int batchGetSubMeshData(long handle, ByteBuffer buffer) {
        return f().BatchGetSubMeshData(handle, buffer);
    }

    @Override
    public int getMaterialMorphResultCount(long handle) {
        return f().GetMaterialMorphResultCount(handle);
    }

    @Override
    public int copyMaterialMorphResultsToBuffer(long handle, ByteBuffer buffer) {
        return f().CopyMaterialMorphResultsToBuffer(handle, buffer);
    }

    @Override
    public void changeModelAnim(long handle, long anim, long layer) {
        f().ChangeModelAnim(handle, anim, layer);
    }

    @Override
    public void transitionLayerTo(long handle, long layer, long anim, float transitionTime) {
        f().TransitionLayerTo(handle, layer, anim, transitionTime);
    }

    @Override
    public void setLayerLoop(long handle, long layer, boolean loop) {
        f().SetLayerLoop(handle, layer, loop);
    }

    @Override
    public boolean setLayerBoneMask(long handle, long layer, String rootBoneName) {
        return f().SetLayerBoneMask(handle, layer, rootBoneName);
    }

    @Override
    public boolean setLayerBoneExclude(long handle, long layer, String rootBoneName) {
        return f().SetLayerBoneExclude(handle, layer, rootBoneName);
    }

    @Override
    public void resetModelPhysics(long handle) {
        f().ResetModelPhysics(handle);
    }

    @Override
    public void setPhysicsEnabled(long handle, boolean enabled) {
        f().SetPhysicsEnabled(handle, enabled);
    }

    @Override
    public void setHeadAngle(long handle, float x, float y, float z, boolean worldSpace) {
        f().SetHeadAngle(handle, x, y, z, worldSpace);
    }

    @Override
    public void setModelPositionAndYaw(long handle, float x, float y, float z, float yaw) {
        f().SetModelPositionAndYaw(handle, x, y, z, yaw);
    }

    @Override
    public void setAutoBlinkEnabled(long handle, boolean enabled) {
        f().SetAutoBlinkEnabled(handle, enabled);
    }

    @Override
    public void setEyeTrackingEnabled(long handle, boolean enabled) {
        f().SetEyeTrackingEnabled(handle, enabled);
    }

    @Override
    public void setEyeMaxAngle(long handle, float maxAngle) {
        f().SetEyeMaxAngle(handle, maxAngle);
    }

    @Override
    public void setEyeAngle(long handle, float eyeX, float eyeY) {
        f().SetEyeAngle(handle, eyeX, eyeY);
    }

    @Override
    public void copyNativeDataToBuffer(ByteBuffer target, long source, int size) {
        f().CopyDataToByteBuffer(target, source, size);
    }

    @Override
    public int copyBonePositionsToBuffer(long handle, ByteBuffer buffer) {
        return f().CopyBonePositionsToBuffer(handle, buffer);
    }

    @Override
    public int copyRealtimeUVsToBuffer(long handle, ByteBuffer buffer) {
        return f().CopyRealtimeUVsToBuffer(handle, buffer);
    }

    @Override
    public int getUvMorphCount(long handle) {
        return f().GetUvMorphCount(handle);
    }

    @Override
    public void setFirstPersonMode(long handle, boolean enabled) {
        f().SetFirstPersonMode(handle, enabled);
    }

    @Override
    public void getEyeBonePosition(long handle, float[] out) {
        f().GetEyeBonePosition(handle, out);
    }
}
