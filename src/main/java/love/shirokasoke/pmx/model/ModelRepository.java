package love.shirokasoke.pmx.model;

import java.io.File;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import love.shirokasoke.pmx.Config;
import love.shirokasoke.pmx.PmxMod;
import love.shirokasoke.pmx.bridge.RenderBackendPort;
import love.shirokasoke.pmx.render.backend.OpenGlModelInstance;

/**
 * 模型仓库 - 统一管理模型实例的加载、缓存与生命周期。
 * 迁移并简化自 MC-MMD-rust 1.20.x 的 ModelRepository。
 */
public class ModelRepository {

    private final RenderBackendPort backend;
    private final Map<String, OpenGlModelInstance> cache = new ConcurrentHashMap<>();
    private final Map<String, Boolean> pending = new ConcurrentHashMap<>();

    public ModelRepository(RenderBackendPort backend) {
        this.backend = backend;
    }

    /**
     * 获取或加载模型
     */
    public OpenGlModelInstance acquire(String modelName) {
        if (modelName == null || modelName.isEmpty() || "unknown".equals(modelName)) {
            return null;
        }

        // Check cache
        OpenGlModelInstance existing = cache.get(modelName);
        if (existing != null) return existing;

        // Prevent duplicate loading
        if (pending.putIfAbsent(modelName, true) != null) return null;

        try {
            OpenGlModelInstance instance = loadModel(modelName);
            if (instance != null) {
                cache.put(modelName, instance);
                PmxMod.LOG.info("Loaded MMD model: " + modelName);
            }
            return instance;
        } catch (Exception e) {
            PmxMod.LOG.error("Failed to load model: " + modelName, e);
            return null;
        } finally {
            pending.remove(modelName);
        }
    }

    /**
     * 重载指定模型
     */
    public void reload(String modelName) {
        OpenGlModelInstance old = cache.remove(modelName);
        if (old != null) {
            old.dispose();
        }
    }

    /**
     * 重载所有模型
     */
    public void reloadAll() {
        for (OpenGlModelInstance inst : cache.values()) {
            inst.dispose();
        }
        cache.clear();
    }

    /**
     * 每帧更新（清理未使用的模型）
     */
    public void tick() {
        // In the simplified version, models are kept until explicitly reloaded
        // In the full version, we'd use reference counting and auto-eviction
    }

    /**
     * 获取缓存的模型数量
     */
    public int loadedCount() {
        return cache.size();
    }

    private OpenGlModelInstance loadModel(String modelName) {
        // Resolve model path
        String modelDir = resolveModelDir(modelName);
        if (modelDir == null) return null;

        // Look for .pmx or .pmd files
        File dir = new File(modelDir);
        if (!dir.exists() || !dir.isDirectory()) return null;

        File pmxFile = null;
        File pmdFile = null;

        for (File file : dir.listFiles()) {
            String name = file.getName().toLowerCase();
            if (name.endsWith(".pmx") && pmxFile == null) {
                pmxFile = file;
            } else if (name.endsWith(".pmd") && pmdFile == null) {
                pmdFile = file;
            }
        }

        File modelFile = pmxFile != null ? pmxFile : pmdFile;
        if (modelFile == null) {
            PmxMod.LOG.warn("No .pmx or .pmd file found in: " + modelDir);
            return null;
        }

        boolean isPmd = pmdFile != null && pmxFile == null;
        String filePath = modelFile.getAbsolutePath();

        // Load native model
        long handle;
        if (isPmd) {
            handle = backend.loadPmdModel(filePath, modelDir, 3);
        } else {
            handle = backend.loadPmxModel(filePath, modelDir, 3);
        }

        if (handle == 0) {
            PmxMod.LOG.warn("Native engine failed to load model: " + filePath);
            return null;
        }

        // Create OpenGL instance
        return OpenGlModelInstance.createFromHandle(backend, handle, modelDir);
    }

    private String resolveModelDir(String modelName) {
        // Look in the standard model directory
        File mcDir = net.minecraft.client.Minecraft.getMinecraft().mcDataDir;
        File modelsDir = new File(mcDir, "mmd-models/" + modelName);

        if (modelsDir.exists() && modelsDir.isDirectory()) {
            return modelsDir.getAbsolutePath();
        }

        // Look in resource pack
        File resourcePackDir = new File(mcDir, "resourcepacks");
        // ... could search resource packs

        PmxMod.LOG.info("Model directory not found for: " + modelName);
        PmxMod.LOG.info("Expected at: " + modelsDir.getAbsolutePath());
        PmxMod.LOG.info("Place your .pmx model and textures in that directory.");

        return null;
    }
}
