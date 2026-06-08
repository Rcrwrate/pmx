package love.shirokasoke.pmx.jni;

import java.nio.ByteBuffer;

/**
 * JNI 声明层 - 声明所有 Java 调用 Rust 引擎的 native 方法。
 * 迁移自 MC-MMD-rust 1.20.x 的 NativeFunc。
 */
public class NativeFunc {
    private static volatile NativeFunc inst;
    private static final Object lock = new Object();

    public static boolean isAndroid() {
        return NativeLibraryLoader.isAndroid();
    }

    public static NativeFunc getInst() {
        if (inst == null) {
            synchronized (lock) {
                if (inst == null) {
                    NativeFunc newInst = new NativeFunc();
                    NativeLibraryLoader.loadAndVerify(newInst);
                    inst = newInst;
                }
            }
        }
        return inst;
    }

    // ===== Version =====
    public native String GetVersion();

    // ===== Data Copy =====
    public native void CopyDataToByteBuffer(ByteBuffer buffer, long data, long pos);

    // ===== Model Loading =====
    public native long LoadModelPMX(String filename, String dir, long layerCount);

    public native long LoadModelPMD(String filename, String dir, long layerCount);

    // ===== Model Lifecycle =====
    public native void DeleteModel(long model);

    public native void UpdateModel(long model, float deltaTime);

    public native void UpdateAnimationOnly(long model, float deltaTime);

    // ===== Model Queries =====
    public native long GetVertexCount(long model);

    public native long GetIndexCount(long model);

    public native long GetIndexElementSize(long model);

    public native long GetIndices(long model);

    public native long GetPoss(long model);

    public native long GetNormals(long model);

    public native long GetUVs(long model);

    public native long GetMaterialCount(long model);

    public native String GetMaterialTex(long model, long pos);

    public native String GetMaterialName(long model, int index);

    public native long GetSubMeshCount(long model);

    public native int GetSubMeshMaterialID(long model, long pos);

    public native int GetSubMeshBeginIndex(long model, long pos);

    public native int GetSubMeshVertexCount(long model, long pos);

    public native int BatchGetSubMeshData(long model, ByteBuffer buffer);

    public native int GetBoneCount(long model);

    public native String GetBoneNames(long model);

    public native long GetModelMemoryUsage(long model);

    // ===== Animation =====
    public native long LoadAnimation(long model, String filename);

    public native void DeleteAnimation(long anim);

    public native void ChangeModelAnim(long model, long anim, long layer);

    public native void TransitionLayerTo(long model, long layer, long anim, float transitionTime);

    public native void SetLayerLoop(long model, long layer, boolean loop);

    public native void SeekLayer(long model, long layer, float frame);

    public native boolean SetLayerBoneMask(long model, long layer, String rootBoneName);

    public native boolean SetLayerBoneExclude(long model, long layer, String rootBoneName);

    // ===== Physics =====
    public native void ResetModelPhysics(long model);

    public native void SetPhysicsEnabled(long model, boolean enabled);

    public native boolean HasPhysics(long model);

    public native void SetPhysicsConfig(
            boolean enabled, float gravityY, float physicsFps,
            int maxSubstepCount, float inertiaStrength,
            float maxLinearVelocity, float maxAngularVelocity,
            boolean jointsEnabled, boolean kinematicFilter, boolean debugLog);

    // ===== Morphs =====
    public native long GetMorphCount(long model);

    public native String GetMorphName(long model, int index);

    public native void SetMorphWeight(long model, int index, float weight);

    public native void ResetAllMorphs(long model);

    // ===== Material =====
    public native boolean IsMaterialVisible(long model, int index);

    public native void SetMaterialVisible(long model, int index, boolean visible);

    public native void SetAllMaterialsVisible(long model, boolean visible);

    public native int GetMaterialMorphResultCount(long model);

    public native int CopyMaterialMorphResultsToBuffer(long model, ByteBuffer buffer);

    // ===== Texture =====
    public native long LoadTexture(String filename);

    public native void DeleteTexture(long tex);

    public native int GetTextureX(long tex);

    public native int GetTextureY(long tex);

    public native long GetTextureData(long tex);

    public native boolean TextureHasAlpha(long tex);

    // ===== Matrix =====
    public native long CreateMat();

    public native void DeleteMat(long mat);

    public native boolean CopyMatToBuffer(long mat, ByteBuffer buffer);

    public native void GetRightHandMat(long model, long mat);

    public native void GetLeftHandMat(long model, long mat);

    // ===== Scene / Pose =====
    public native void SetHeadAngle(long model, float x, float y, float z, boolean worldSpace);

    public native void SetModelPositionAndYaw(long model, float x, float y, float z, float yaw);

    public native void SetEyeAngle(long model, float eyeX, float eyeY);

    public native void SetEyeMaxAngle(long model, float maxAngle);

    public native void SetEyeTrackingEnabled(long model, boolean enabled);

    public native void SetAutoBlinkEnabled(long model, boolean enabled);

    public native void GetEyeBonePosition(long model, float[] out);

    // ===== Bone Override =====
    public native boolean SetBoneOverride(long model, int boneIndex,
                                          float tx, float ty, float tz,
                                          float qx, float qy, float qz, float qw);

    public native boolean SetBoneOverrideByName(long model, String boneName,
                                                float tx, float ty, float tz,
                                                float qx, float qy, float qz, float qw);

    public native void ClearBoneOverrides(long model);

    // ===== Skinning Data (CPU skinning buffer access) =====
    public native long GetSkinningMatrices(long model);

    public native int CopySkinningMatricesToBuffer(long model, ByteBuffer buffer);

    public native int CopyBoneIndicesToBuffer(long model, ByteBuffer buffer, int vertexCount);

    public native int CopyBoneWeightsToBuffer(long model, ByteBuffer buffer, int vertexCount);

    public native int CopyOriginalPositionsToBuffer(long model, ByteBuffer buffer, int vertexCount);

    public native int CopyOriginalNormalsToBuffer(long model, ByteBuffer buffer, int vertexCount);

    public native int CopyBonePositionsToBuffer(long model, ByteBuffer buffer);

    public native int CopyRealtimeUVsToBuffer(long model, ByteBuffer buffer);

    // ===== GPU Skinning (for advanced usage) =====
    public native void InitGpuSkinningData(long model);

    public native int GetVertexMorphCount(long model);

    public native int GetUvMorphCount(long model);

    public native long GetGpuMorphOffsetsSize(long model);

    public native long CopyGpuMorphOffsetsToBuffer(long model, ByteBuffer buffer);

    public native int CopyGpuMorphWeightsToBuffer(long model, ByteBuffer buffer);

    public native long GetGpuUvMorphOffsetsSize(long model);

    public native long CopyGpuUvMorphOffsetsToBuffer(long model, ByteBuffer buffer);

    public native int CopyGpuUvMorphWeightsToBuffer(long model, ByteBuffer buffer);

    public native void InitGpuMorphData(long model);

    public native void InitGpuUvMorphData(long model);

    public native void SyncGpuMorphWeights(long model);

    // ===== First Person / VR =====
    public native void SetFirstPersonMode(long model, boolean enabled);

    public native void SetVREnabled(long model, boolean enabled);

    public native void ApplyVRTrackingInput(long model, float[] trackingData);
}
