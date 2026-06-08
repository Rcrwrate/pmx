package love.shirokasoke.pmx.bridge;

import java.nio.ByteBuffer;

/**
 * 渲染后端 Port - 定义渲染运行时所需的全部 Native 能力。
 * 迁移并简化自 MC-MMD-rust 1.20.x 的多个 Port 接口。
 */
public interface RenderBackendPort {

    // ===== Model Loading =====
    long loadPmxModel(String path, String dir, long layerCount);

    long loadPmdModel(String path, String dir, long layerCount);

    // ===== Model Lifecycle =====
    void deleteModel(long handle);

    void updateModel(long handle, float deltaTime);

    void updateAnimationOnly(long handle, float deltaTime);

    // ===== Model Queries =====
    long getVertexCount(long handle);

    long getIndexCount(long handle);

    int getIndexElementSize(long handle);

    long getIndexDataAddress(long handle);

    long getPositionDataAddress(long handle);

    long getNormalDataAddress(long handle);

    long getUvDataAddress(long handle);

    int getMaterialCount(long handle);

    String getMaterialTexturePath(long handle, int index);

    String getMaterialName(long handle, int index);

    boolean isMaterialVisible(long handle, int index);

    void setMaterialVisible(long handle, int index, boolean visible);

    void setAllMaterialsVisible(long handle, boolean visible);

    int getSubMeshCount(long handle);

    int batchGetSubMeshData(long handle, ByteBuffer buffer);

    int getMaterialMorphResultCount(long handle);

    int copyMaterialMorphResultsToBuffer(long handle, ByteBuffer buffer);

    // ===== Animation =====
    long loadAnimation(long modelHandle, String filePath);

    void deleteAnimation(long animHandle);

    void changeModelAnim(long handle, long anim, long layer);

    void transitionLayerTo(long handle, long layer, long anim, float transitionTime);

    void setLayerLoop(long handle, long layer, boolean loop);

    boolean setLayerBoneMask(long handle, long layer, String rootBoneName);

    boolean setLayerBoneExclude(long handle, long layer, String rootBoneName);

    // ===== Physics =====
    void resetModelPhysics(long handle);

    void setPhysicsEnabled(long handle, boolean enabled);

    // ===== Scene / Pose =====
    void setHeadAngle(long handle, float x, float y, float z, boolean worldSpace);

    void setModelPositionAndYaw(long handle, float x, float y, float z, float yaw);

    void setAutoBlinkEnabled(long handle, boolean enabled);

    void setEyeTrackingEnabled(long handle, boolean enabled);

    void setEyeMaxAngle(long handle, float maxAngle);

    void setEyeAngle(long handle, float eyeX, float eyeY);

    // ===== Data Copy =====
    void copyNativeDataToBuffer(ByteBuffer target, long source, int size);

    int copyBonePositionsToBuffer(long handle, ByteBuffer buffer);

    int copyRealtimeUVsToBuffer(long handle, ByteBuffer buffer);

    int getUvMorphCount(long handle);

    // ===== First Person =====
    void setFirstPersonMode(long handle, boolean enabled);

    void getEyeBonePosition(long handle, float[] out);
}
