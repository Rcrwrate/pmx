package love.shirokasoke.pmx.render.backend;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.Entity;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.util.vector.Quaternion;
import org.lwjgl.util.vector.Vector3f;

import love.shirokasoke.pmx.PmxMod;
import love.shirokasoke.pmx.bridge.RenderBackendPort;
import love.shirokasoke.pmx.model.ModelInstance;
import love.shirokasoke.pmx.model.anim.AnimationLibrary;
import love.shirokasoke.pmx.model.render.RenderScene;
import love.shirokasoke.pmx.render.ModelMaterial;
import love.shirokasoke.pmx.render.shader.ToonShaderCpu;
import love.shirokasoke.pmx.texture.TextureRepository;

/**
 * OpenGL 模型实例 - CPU蒙皮版本的 MMD 模型渲染数据。
 * 适配 Minecraft 1.7.10 的 OpenGL 环境。
 */
public class OpenGlModelInstance implements ModelInstance {

    private final RenderBackendPort backend;
    private final long modelHandle;
    private final String modelDir;
    private final String modelName;

    // OpenGL resources
    private int vao = 0;
    private int indexVbo = 0;
    private int posVbo = 0;
    private int normalVbo = 0;
    private int uv0Vbo = 0;
    private int uv1Vbo = 0;
    private int colorVbo = 0;

    // Data
    private int vertexCount;
    private int indexCount;
    private int indexElementSize;
    private int indexType;
    private ModelMaterial[] materials;
    private ModelMaterial lightMapMaterial;

    // Sub-mesh data
    private int subMeshCount;
    private ByteBuffer subMeshDataBuf;

    // Dynamic buffers
    private ByteBuffer posBuffer;
    private ByteBuffer norBuffer;
    private FloatBuffer modelViewMatBuf;
    private FloatBuffer projMatBuf;

    // Material morph
    private ByteBuffer matMorphBuf;
    private int matMorphCount;

    // UV morph support
    private boolean hasUvMorph;
    private ByteBuffer uv2Buffer;

    // Revision tracking
    private long lastPosRevision = -1;
    private long lastNorRevision = -1;

    // Light tracking
    private int lastBlockLight = -1;
    private int lastSkyLight = -1;

    // Working quaternion
    private final Quaternion workingQuat = new Quaternion();

    // Animation library
    private AnimationLibrary animationLibrary;

    // Animation layer count
    private static final long LAYER_COUNT = 3;

    public OpenGlModelInstance(RenderBackendPort backend, long modelHandle, String modelDir, String modelName) {
        this.backend = backend;
        this.modelHandle = modelHandle;
        this.modelDir = modelDir;
        this.modelName = modelName;
    }

    public static OpenGlModelInstance create(RenderBackendPort backend, String path, String dir, boolean isPmd) {
        long handle;
        if (isPmd) {
            handle = backend.loadPmdModel(path, dir, LAYER_COUNT);
        } else {
            handle = backend.loadPmxModel(path, dir, LAYER_COUNT);
        }
        if (handle == 0) return null;
        return createFromHandle(backend, handle, dir);
    }

    public static OpenGlModelInstance createFromHandle(RenderBackendPort backend, long handle, String dir) {
        try {
            OpenGlModelInstance inst = new OpenGlModelInstance(backend, handle, dir, extractName(dir));
            inst.setupGL();
            return inst;
        } catch (Exception e) {
            PmxMod.LOG.error("Failed to create OpenGL model instance", e);
            backend.deleteModel(handle);
            return null;
        }
    }

    private void setupGL() {
        // Create VAO (if supported)
        try {
            vao = GL30Compat.glGenVertexArrays();
            GL30Compat.glBindVertexArray(vao);
        } catch (Exception e) {
            // VAO not supported, fallback
        }

        // Generate buffers
        indexVbo = GL15.glGenBuffers();
        posVbo = GL15.glGenBuffers();
        normalVbo = GL15.glGenBuffers();
        uv0Vbo = GL15.glGenBuffers();
        uv1Vbo = GL15.glGenBuffers();
        colorVbo = GL15.glGenBuffers();

        vertexCount = (int) backend.getVertexCount(modelHandle);
        indexCount = (int) backend.getIndexCount(modelHandle);
        indexElementSize = backend.getIndexElementSize(modelHandle);

        // Upload index data
        int indexSize = indexCount * indexElementSize;
        long indexData = backend.getIndexDataAddress(modelHandle);
        ByteBuffer indexBuf = ByteBuffer.allocateDirect(indexSize);
        backend.copyNativeDataToBuffer(indexBuf, indexData, indexSize);
        indexBuf.position(0);

        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indexVbo);
        GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, indexBuf, GL15.GL_STATIC_DRAW);

        // Determine index type
        indexType = indexElementSize == 1 ? GL11.GL_UNSIGNED_BYTE
            : indexElementSize == 2 ? GL11.GL_UNSIGNED_SHORT : GL11.GL_UNSIGNED_INT;

        // Load materials
        int matCount = backend.getMaterialCount(modelHandle);
        materials = new ModelMaterial[matCount];
        List<String> texKeys = new ArrayList<>();
        for (int i = 0; i < matCount; i++) {
            materials[i] = new ModelMaterial();
            materials[i].name = backend.getMaterialName(modelHandle, i);
            String texPath = backend.getMaterialTexturePath(modelHandle, i);
            materials[i].texturePath = texPath != null ? texPath : "";

            if (texPath != null && !texPath.isEmpty()) {
                TextureRepository.TextureEntry mgrTex = TextureRepository.getTexture(texPath);
                if (mgrTex != null) {
                    materials[i].tex = mgrTex.texId;
                    materials[i].hasAlpha = mgrTex.hasAlpha;
                    TextureRepository.addRef(texPath);
                    texKeys.add(texPath);
                }
            }
        }

        // Light map
        lightMapMaterial = new ModelMaterial();
        TextureRepository.TextureEntry lmTex = TextureRepository.getTexture(modelDir + "/lightMap.png");
        if (lmTex != null) {
            lightMapMaterial.tex = lmTex.texId;
            TextureRepository.addRef(modelDir + "/lightMap.png");
            texKeys.add(modelDir + "/lightMap.png");
        }

        // Allocate dynamic buffers
        posBuffer = ByteBuffer.allocateDirect(vertexCount * 12);
        norBuffer = ByteBuffer.allocateDirect(vertexCount * 12);

        // Color buffer (all white)
        ByteBuffer colorBuf = ByteBuffer.allocateDirect(vertexCount * 16);
        colorBuf.order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < vertexCount; i++) {
            colorBuf.putFloat(1.0f);
            colorBuf.putFloat(1.0f);
            colorBuf.putFloat(1.0f);
            colorBuf.putFloat(1.0f);
        }
        colorBuf.flip();

        // UV1 (lightmap) buffer
        ByteBuffer uv1Buf = ByteBuffer.allocateDirect(vertexCount * 8);
        uv1Buf.order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < vertexCount; i++) {
            uv1Buf.putInt(15);
            uv1Buf.putInt(15);
        }
        uv1Buf.flip();

        // Upload static UV0
        int uv0Size = vertexCount * 8;
        long uv0Data = backend.getUvDataAddress(modelHandle);
        ByteBuffer uv0Buf = ByteBuffer.allocateDirect(uv0Size);
        backend.copyNativeDataToBuffer(uv0Buf, uv0Data, uv0Size);
        uv0Buf.position(0);

        // Upload buffers
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, posVbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vertexCount * 12, GL15.GL_DYNAMIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, normalVbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vertexCount * 12, GL15.GL_DYNAMIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, uv0Vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, uv0Buf, GL15.GL_STATIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, uv1Vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, uv1Buf, GL15.GL_STATIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, colorVbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, colorBuf, GL15.GL_STATIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);

        // Matrix buffers
        modelViewMatBuf = ByteBuffer.allocateDirect(16 * 4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .asFloatBuffer();
        projMatBuf = ByteBuffer.allocateDirect(16 * 4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .asFloatBuffer();

        // Sub-mesh data
        subMeshCount = backend.getSubMeshCount(modelHandle);
        subMeshDataBuf = ByteBuffer.allocateDirect(subMeshCount * 20);
        subMeshDataBuf.order(ByteOrder.LITTLE_ENDIAN);

        // Material morph
        matMorphCount = backend.getMaterialMorphResultCount(modelHandle);
        if (matMorphCount > 0) {
            matMorphBuf = ByteBuffer.allocateDirect(matMorphCount * 56 * 4);
            matMorphBuf.order(ByteOrder.LITTLE_ENDIAN);
        }

        // UV morph
        hasUvMorph = backend.getUvMorphCount(modelHandle) > 0;
        if (hasUvMorph) {
            uv2Buffer = ByteBuffer.allocateDirect(vertexCount * 8);
        }

        // Setup initial state
        backend.setAutoBlinkEnabled(modelHandle, true);
        backend.setEyeTrackingEnabled(modelHandle, true);
        backend.setPhysicsEnabled(modelHandle, true);
    }

    @Override
    public void render(Entity entity, float entityYaw, float entityPitch, Vector3f entityTranslation, float tickDelta,
        int packedLight, RenderScene scene) {
        if (modelHandle == 0) return;

        // Decode light
        int blockLight = packedLight & 0xFFFF;
        int skyLight = (packedLight >> 16) & 0xFFFF;

        // Update model
        onUpdate(tickDelta);

        // Load sub-mesh data (reset buffer position before native write)
        subMeshDataBuf.clear();
        backend.batchGetSubMeshData(modelHandle, subMeshDataBuf);

        // Load material morph results
        if (matMorphCount > 0) {
            matMorphBuf.clear();
            backend.copyMaterialMorphResultsToBuffer(modelHandle, matMorphBuf);
        }

        // Check shader capability
        ToonShaderCpu shader = ToonShaderCpu.getInstance();
        boolean useToonShader = shader.isInitialized();

        if (useToonShader) {
            renderToon(shader, blockLight, skyLight);
        } else {
            renderStandard(blockLight, skyLight);
        }
    }

    private void renderStandard(int blockLight, int skyLight) {
        // Upload dynamic vertex data
        uploadDynamicBuffers();

        // Upload lightmap
        if (blockLight != lastBlockLight || skyLight != lastSkyLight) {
            uploadLightmap(blockLight, skyLight);
            lastBlockLight = blockLight;
            lastSkyLight = skyLight;
        }

        // Enable client states before specifying vertex arrays
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY);
        GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, posVbo);
        GL11.glVertexPointer(3, GL11.GL_FLOAT, 0, 0);

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, normalVbo);
        GL11.glNormalPointer(GL11.GL_FLOAT, 0, 0);

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, uv0Vbo);
        GL11.glTexCoordPointer(2, GL11.GL_FLOAT, 0, 0);

        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indexVbo);

        // Draw each sub-mesh with its material
        subMeshDataBuf.position(0);
        for (int i = 0; i < subMeshCount; i++) {
            int materialId = subMeshDataBuf.getInt();
            int beginIndex = subMeshDataBuf.getInt();
            int vertCount = subMeshDataBuf.getInt();
            subMeshDataBuf.getInt(); // padding
            subMeshDataBuf.getInt(); // padding

            ModelMaterial mat = materialId >= 0 && materialId < materials.length ? materials[materialId] : null;

            if (mat != null && mat.tex > 0) {
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, mat.tex);
                if (mat.hasAlpha) {
                    GL11.glEnable(GL11.GL_BLEND);
                    GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                } else {
                    GL11.glDisable(GL11.GL_BLEND);
                }
            }

            int indexOffset = beginIndex * indexElementSize;
            GL11.glDrawElements(GL11.GL_TRIANGLES, vertCount, indexType, indexOffset);
        }

        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);

        // Disable client states BEFORE unbinding vertex buffer — prevents
        // dangling pointer references on buggy software renderers (swrast).
        GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glDisableClientState(GL11.GL_NORMAL_ARRAY);
        GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);

        // Restore texture and blend to clean defaults
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        GL11.glDisable(GL11.GL_BLEND);
    }

    private void renderToon(ToonShaderCpu shader, int blockLight, int skyLight) {
        float lightIntensity = Math.max(blockLight, skyLight) / 240.0f;
        float lightDirX = 0.5f, lightDirY = -1.0f, lightDirZ = 0.3f;

        // ===== Main Pass =====
        shader.useMainPass();
        uploadDynamicBuffers();

        // Bind attributes
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, posVbo);
        GL20.glVertexAttribPointer(shader.getPositionLoc(), 3, GL11.GL_FLOAT, false, 0, 0);
        GL20.glEnableVertexAttribArray(shader.getPositionLoc());

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, normalVbo);
        GL20.glVertexAttribPointer(shader.getNormalLoc(), 3, GL11.GL_FLOAT, false, 0, 0);
        GL20.glEnableVertexAttribArray(shader.getNormalLoc());

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, uv0Vbo);
        GL20.glVertexAttribPointer(shader.getUv0Loc(), 2, GL11.GL_FLOAT, false, 0, 0);
        GL20.glEnableVertexAttribArray(shader.getUv0Loc());

        shader.setMainUniforms(lightIntensity, lightDirX, lightDirY, lightDirZ);

        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indexVbo);
        drawSubMeshes();
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);

        disableAttributes(shader);

        // ===== Outline Pass =====
        shader.useOutlinePass();

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, posVbo);
        GL20.glVertexAttribPointer(shader.getPositionLoc(), 3, GL11.GL_FLOAT, false, 0, 0);
        GL20.glEnableVertexAttribArray(shader.getPositionLoc());

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, normalVbo);
        GL20.glVertexAttribPointer(shader.getNormalLoc(), 3, GL11.GL_FLOAT, false, 0, 0);
        GL20.glEnableVertexAttribArray(shader.getNormalLoc());

        shader.setOutlineUniforms(0.002f, 0.0f, 0.0f, 0.0f);

        GL11.glCullFace(GL11.GL_FRONT);
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indexVbo);
        drawSubMeshesOutline();
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
        GL11.glCullFace(GL11.GL_BACK);

        disableAttributes(shader);
        shader.unbind();

        // Reset vertex attrib pointers to avoid dangling references on swrast
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);

        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        GL11.glDisable(GL11.GL_BLEND);
    }

    private void drawSubMeshes() {
        subMeshDataBuf.position(0);
        for (int i = 0; i < subMeshCount; i++) {
            int materialId = subMeshDataBuf.getInt();
            int beginIndex = subMeshDataBuf.getInt();
            int vertCount = subMeshDataBuf.getInt();
            subMeshDataBuf.getInt();
            subMeshDataBuf.getInt();

            ModelMaterial mat = materialId >= 0 && materialId < materials.length ? materials[materialId] : null;

            if (mat != null && mat.tex > 0) {
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, mat.tex);
                if (mat.hasAlpha) {
                    GL11.glEnable(GL11.GL_BLEND);
                    GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                } else {
                    GL11.glDisable(GL11.GL_BLEND);
                }
            }
            GL11.glDrawElements(GL11.GL_TRIANGLES, vertCount, indexType, beginIndex * indexElementSize);
        }
    }

    private void drawSubMeshesOutline() {
        subMeshDataBuf.position(0);
        for (int i = 0; i < subMeshCount; i++) {
            int materialId = subMeshDataBuf.getInt();
            int beginIndex = subMeshDataBuf.getInt();
            int vertCount = subMeshDataBuf.getInt();
            subMeshDataBuf.getInt();
            subMeshDataBuf.getInt();

            ModelMaterial mat = materialId >= 0 && materialId < materials.length ? materials[materialId] : null;

            // Skip facial features for outline
            if (mat != null && mat.isFacialFeature()) continue;

            GL11.glDrawElements(GL11.GL_TRIANGLES, vertCount, indexType, beginIndex * indexElementSize);
        }
    }

    private void disableAttributes(ToonShaderCpu shader) {
        GL20.glDisableVertexAttribArray(shader.getPositionLoc());
        GL20.glDisableVertexAttribArray(shader.getNormalLoc());
        GL20.glDisableVertexAttribArray(shader.getUv0Loc());
    }

    private void uploadDynamicBuffers() {
        // Upload updated positions from native engine
        long posData = backend.getPositionDataAddress(modelHandle);
        posBuffer.clear();
        backend.copyNativeDataToBuffer(posBuffer, posData, vertexCount * 12);
        posBuffer.flip();

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, posVbo);
        GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0, posBuffer);

        // Upload updated normals from native engine
        long norData = backend.getNormalDataAddress(modelHandle);
        norBuffer.clear();
        backend.copyNativeDataToBuffer(norBuffer, norData, vertexCount * 12);
        norBuffer.flip();

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, normalVbo);
        GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0, norBuffer);

        // Upload UV morph if present
        if (hasUvMorph) {
            backend.copyRealtimeUVsToBuffer(modelHandle, uv2Buffer);
        }

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
    }

    private void uploadLightmap(int blockLight, int skyLight) {
        ByteBuffer lmBuf = ByteBuffer.allocateDirect(vertexCount * 8);
        lmBuf.order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < vertexCount; i++) {
            lmBuf.putShort((short) (blockLight & 0xFFFF));
            lmBuf.putShort((short) (skyLight & 0xFFFF));
        }
        lmBuf.flip();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, uv1Vbo);
        GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0, lmBuf);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
    }

    @Override
    public void onUpdate(float deltaTime) {
        backend.updateModel(modelHandle, deltaTime);
    }

    @Override
    public void changeAnim(long animHandle, long layer) {
        backend.changeModelAnim(modelHandle, animHandle, layer);
    }

    @Override
    public void transitionAnim(long animHandle, long layer, float transitionTime) {
        backend.transitionLayerTo(modelHandle, layer, animHandle, transitionTime);
    }

    @Override
    public void setLayerLoop(long layer, boolean loop) {
        backend.setLayerLoop(modelHandle, layer, loop);
    }

    @Override
    public void resetPhysics() {
        backend.resetModelPhysics(modelHandle);
    }

    @Override
    public void setPhysicsEnabled(boolean enabled) {
        backend.setPhysicsEnabled(modelHandle, enabled);
    }

    @Override
    public void setMaterialVisible(int index, boolean visible) {
        backend.setMaterialVisible(modelHandle, index, visible);
    }

    @Override
    public void setHeadAngle(float x, float y, float z, boolean worldSpace) {
        backend.setHeadAngle(modelHandle, x, y, z, worldSpace);
    }

    @Override
    public void setPositionAndYaw(float x, float y, float z, float yaw) {
        backend.setModelPositionAndYaw(modelHandle, x, y, z, yaw);
    }

    @Override
    public void setAutoBlink(boolean enabled) {
        backend.setAutoBlinkEnabled(modelHandle, enabled);
    }

    @Override
    public void setEyeTracking(boolean enabled) {
        backend.setEyeTrackingEnabled(modelHandle, enabled);
    }

    @Override
    public boolean setLayerBoneMask(int layer, String rootBoneName) {
        return backend.setLayerBoneMask(modelHandle, layer, rootBoneName);
    }

    @Override
    public void dispose() {
        if (vao > 0) GL30Compat.glDeleteVertexArrays(vao);
        if (indexVbo > 0) GL15.glDeleteBuffers(indexVbo);
        if (posVbo > 0) GL15.glDeleteBuffers(posVbo);
        if (normalVbo > 0) GL15.glDeleteBuffers(normalVbo);
        if (uv0Vbo > 0) GL15.glDeleteBuffers(uv0Vbo);
        if (uv1Vbo > 0) GL15.glDeleteBuffers(uv1Vbo);
        if (colorVbo > 0) GL15.glDeleteBuffers(colorVbo);

        if (modelHandle != 0) {
            backend.deleteModel(modelHandle);
        }
    }

    @Override
    public long getVramUsage() {
        long size = 0;
        size += (long) vertexCount * 12 * 2; // pos + normal
        size += (long) vertexCount * 8 * 4; // uv0 + uv1 + color + index
        return size;
    }

    @Override
    public long getRamUsage() {
        return backend.getVertexCount(modelHandle) * 32;
    }

    @Override
    public long getModelHandle() {
        return modelHandle;
    }

    @Override
    public String getModelDir() {
        return modelDir;
    }

    @Override
    public String getModelName() {
        return modelName;
    }

    public AnimationLibrary getAnimationLibrary() {
        return animationLibrary;
    }

    public void setAnimationLibrary(AnimationLibrary lib) {
        this.animationLibrary = lib;
    }

    private static String extractName(String dir) {
        if (dir == null) return "unknown";
        String name = dir.replace('\\', '/');
        int idx = name.lastIndexOf('/');
        return idx >= 0 ? name.substring(idx + 1) : name;
    }

    /**
     * 兼容层 - 为可能不支持 VAO 的 OpenGL 环境提供回退。
     */
    private static class GL30Compat {

        static int glGenVertexArrays() {
            try {
                return org.lwjgl.opengl.GL30.glGenVertexArrays();
            } catch (Exception e) {
                return 0;
            }
        }

        static void glBindVertexArray(int vao) {
            try {
                org.lwjgl.opengl.GL30.glBindVertexArray(vao);
            } catch (Exception ignored) {}
        }

        static void glDeleteVertexArrays(int vao) {
            try {
                org.lwjgl.opengl.GL30.glDeleteVertexArrays(vao);
            } catch (Exception ignored) {}
        }
    }
}
