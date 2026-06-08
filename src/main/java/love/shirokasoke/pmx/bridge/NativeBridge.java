package love.shirokasoke.pmx.bridge;

import java.nio.ByteBuffer;

import love.shirokasoke.pmx.PmxMod;
import love.shirokasoke.pmx.jni.NativeFunc;

/**
 * Native 桥接实现 - Java 调用 Rust JNI 的统一入口。
 * 当原生库加载失败时自动降级，所有方法安全返回零值/无操作。
 */
public class NativeBridge implements RenderBackendPort {

    private static volatile NativeBridge instance;
    private static volatile boolean nativeAvailable = false;
    private static volatile boolean initialized = false;

    private final NativeFunc func;

    private NativeBridge() {
        this.func = tryInitNative();
    }

    private static NativeFunc tryInitNative() {
        if (initialized) return null;
        initialized = true;
        try {
            NativeFunc nf = NativeFunc.getInst();
            nf.GetVersion(); // Test if native methods are actually callable
            nativeAvailable = true;
            PmxMod.LOG.info("Native MMD engine loaded successfully");
            return nf;
        } catch (UnsatisfiedLinkError | Exception e) {
            nativeAvailable = false;
            PmxMod.LOG.warn(
                "Native MMD engine not available - model rendering disabled. "
                    + "Ensure libmmd_engine.so is present at natives/linux-x64/ in the jar.");
            return null;
        }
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

    /** Whether the native Rust engine is loaded and callable */
    public static boolean isNativeAvailable() {
        get(); // Trigger init if not yet done
        return nativeAvailable;
    }

    private NativeFunc f() {
        return func;
    }

    // ===== All JNI methods guarded by nativeAvailable check =====

    @Override
    public long loadPmxModel(String path, String dir, long layerCount) {
        if (!nativeAvailable) return 0;
        return f().LoadModelPMX(path, dir, layerCount);
    }

    @Override
    public long loadPmdModel(String path, String dir, long layerCount) {
        if (!nativeAvailable) return 0;
        return f().LoadModelPMD(path, dir, layerCount);
    }

    @Override
    public void deleteModel(long handle) {
        if (nativeAvailable && handle != 0) f().DeleteModel(handle);
    }

    @Override
    public void updateModel(long handle, float deltaTime) {
        if (nativeAvailable && handle != 0) f().UpdateModel(handle, deltaTime);
    }

    @Override
    public void updateAnimationOnly(long handle, float deltaTime) {
        if (nativeAvailable && handle != 0) f().UpdateAnimationOnly(handle, deltaTime);
    }

    @Override
    public long getVertexCount(long handle) {
        if (!nativeAvailable || handle == 0) return 0;
        return f().GetVertexCount(handle);
    }

    @Override
    public long getIndexCount(long handle) {
        if (!nativeAvailable || handle == 0) return 0;
        return f().GetIndexCount(handle);
    }

    @Override
    public int getIndexElementSize(long handle) {
        if (!nativeAvailable || handle == 0) return 0;
        return (int) f().GetIndexElementSize(handle);
    }

    @Override
    public long getIndexDataAddress(long handle) {
        if (!nativeAvailable || handle == 0) return 0;
        return f().GetIndices(handle);
    }

    @Override
    public long getPositionDataAddress(long handle) {
        if (!nativeAvailable || handle == 0) return 0;
        return f().GetPoss(handle);
    }

    @Override
    public long getNormalDataAddress(long handle) {
        if (!nativeAvailable || handle == 0) return 0;
        return f().GetNormals(handle);
    }

    @Override
    public long getUvDataAddress(long handle) {
        if (!nativeAvailable || handle == 0) return 0;
        return f().GetUVs(handle);
    }

    @Override
    public int getMaterialCount(long handle) {
        if (!nativeAvailable || handle == 0) return 0;
        return (int) f().GetMaterialCount(handle);
    }

    @Override
    public String getMaterialTexturePath(long handle, int index) {
        if (!nativeAvailable || handle == 0) return "";
        return f().GetMaterialTex(handle, index);
    }

    @Override
    public String getMaterialName(long handle, int index) {
        if (!nativeAvailable || handle == 0) return "";
        return f().GetMaterialName(handle, index);
    }

    @Override
    public boolean isMaterialVisible(long handle, int index) {
        if (!nativeAvailable || handle == 0) return true;
        return f().IsMaterialVisible(handle, index);
    }

    @Override
    public void setMaterialVisible(long handle, int index, boolean visible) {
        if (nativeAvailable && handle != 0) f().SetMaterialVisible(handle, index, visible);
    }

    @Override
    public void setAllMaterialsVisible(long handle, boolean visible) {
        if (nativeAvailable && handle != 0) f().SetAllMaterialsVisible(handle, visible);
    }

    @Override
    public int getSubMeshCount(long handle) {
        if (!nativeAvailable || handle == 0) return 0;
        return (int) f().GetSubMeshCount(handle);
    }

    @Override
    public int batchGetSubMeshData(long handle, ByteBuffer buffer) {
        if (!nativeAvailable || handle == 0) return 0;
        return f().BatchGetSubMeshData(handle, buffer);
    }

    @Override
    public int getMaterialMorphResultCount(long handle) {
        if (!nativeAvailable || handle == 0) return 0;
        return f().GetMaterialMorphResultCount(handle);
    }

    @Override
    public int copyMaterialMorphResultsToBuffer(long handle, ByteBuffer buffer) {
        if (!nativeAvailable || handle == 0) return 0;
        return f().CopyMaterialMorphResultsToBuffer(handle, buffer);
    }

    @Override
    public long loadAnimation(long modelHandle, String filePath) {
        if (!nativeAvailable || modelHandle == 0) return 0;
        return f().LoadAnimation(modelHandle, filePath);
    }

    @Override
    public void deleteAnimation(long animHandle) {
        if (nativeAvailable && animHandle != 0) f().DeleteAnimation(animHandle);
    }

    @Override
    public void changeModelAnim(long handle, long anim, long layer) {
        if (nativeAvailable && handle != 0) f().ChangeModelAnim(handle, anim, layer);
    }

    @Override
    public void transitionLayerTo(long handle, long layer, long anim, float transitionTime) {
        if (nativeAvailable && handle != 0) f().TransitionLayerTo(handle, layer, anim, transitionTime);
    }

    @Override
    public void setLayerLoop(long handle, long layer, boolean loop) {
        if (nativeAvailable && handle != 0) f().SetLayerLoop(handle, layer, loop);
    }

    @Override
    public boolean setLayerBoneMask(long handle, long layer, String rootBoneName) {
        if (!nativeAvailable || handle == 0) return false;
        return f().SetLayerBoneMask(handle, layer, rootBoneName);
    }

    @Override
    public boolean setLayerBoneExclude(long handle, long layer, String rootBoneName) {
        if (!nativeAvailable || handle == 0) return false;
        return f().SetLayerBoneExclude(handle, layer, rootBoneName);
    }

    @Override
    public void resetModelPhysics(long handle) {
        if (nativeAvailable && handle != 0) f().ResetModelPhysics(handle);
    }

    @Override
    public void setPhysicsEnabled(long handle, boolean enabled) {
        if (nativeAvailable && handle != 0) f().SetPhysicsEnabled(handle, enabled);
    }

    @Override
    public void setHeadAngle(long handle, float x, float y, float z, boolean worldSpace) {
        if (nativeAvailable && handle != 0) f().SetHeadAngle(handle, x, y, z, worldSpace);
    }

    @Override
    public void setModelPositionAndYaw(long handle, float x, float y, float z, float yaw) {
        if (nativeAvailable && handle != 0) f().SetModelPositionAndYaw(handle, x, y, z, yaw);
    }

    @Override
    public void setAutoBlinkEnabled(long handle, boolean enabled) {
        if (nativeAvailable && handle != 0) f().SetAutoBlinkEnabled(handle, enabled);
    }

    @Override
    public void setEyeTrackingEnabled(long handle, boolean enabled) {
        if (nativeAvailable && handle != 0) f().SetEyeTrackingEnabled(handle, enabled);
    }

    @Override
    public void setEyeMaxAngle(long handle, float maxAngle) {
        if (nativeAvailable && handle != 0) f().SetEyeMaxAngle(handle, maxAngle);
    }

    @Override
    public void setEyeAngle(long handle, float eyeX, float eyeY) {
        if (nativeAvailable && handle != 0) f().SetEyeAngle(handle, eyeX, eyeY);
    }

    @Override
    public void copyNativeDataToBuffer(ByteBuffer target, long source, int size) {
        if (!nativeAvailable) return;
        f().CopyDataToByteBuffer(target, source, size);
    }

    @Override
    public int copyBonePositionsToBuffer(long handle, ByteBuffer buffer) {
        if (!nativeAvailable || handle == 0) return 0;
        return f().CopyBonePositionsToBuffer(handle, buffer);
    }

    @Override
    public int copyRealtimeUVsToBuffer(long handle, ByteBuffer buffer) {
        if (!nativeAvailable || handle == 0) return 0;
        return f().CopyRealtimeUVsToBuffer(handle, buffer);
    }

    @Override
    public int getUvMorphCount(long handle) {
        if (!nativeAvailable || handle == 0) return 0;
        return f().GetUvMorphCount(handle);
    }

    @Override
    public void setFirstPersonMode(long handle, boolean enabled) {
        if (nativeAvailable && handle != 0) f().SetFirstPersonMode(handle, enabled);
    }

    @Override
    public void getEyeBonePosition(long handle, float[] out) {
        if (nativeAvailable && handle != 0) f().GetEyeBonePosition(handle, out);
    }
}
