package love.shirokasoke.pmx.model;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.client.Minecraft;

import love.shirokasoke.pmx.PmxMod;
import love.shirokasoke.pmx.bridge.NativeBridge;
import love.shirokasoke.pmx.bridge.RenderBackendPort;
import love.shirokasoke.pmx.model.anim.AnimationLibrary;
import love.shirokasoke.pmx.model.anim.DefaultAnimBootstrap;
import love.shirokasoke.pmx.render.backend.OpenGlModelInstance;

/**
 * 模型仓库 - 统一管理模型实例的加载、缓存与生命周期。
 * 目录结构:
 * .minecraft/3d-skin/
 * ├── EntityPlayer/ ← 玩家可选模型
 * │ ├── miku/model.pmx
 * │ └── shiroha/model.pmx
 * ├── zombie/model.pmx ← 实体自动替换
 * ├── DefaultAnim/ ← 默认动画
 * └── CustomAnim/ ← 自定义动画
 */
public class ModelRepository {

    public static final String MODEL_ROOT_DIR = "3d-skin";
    public static final String PLAYER_MODEL_DIR = "EntityPlayer";

    private final RenderBackendPort backend;
    private final Map<String, OpenGlModelInstance> cache = new ConcurrentHashMap<>();
    private final Map<String, Boolean> pending = new ConcurrentHashMap<>();
    private final File skinDir;
    private final String defaultAnimDir;

    public ModelRepository(RenderBackendPort backend) {
        this.backend = backend;
        this.skinDir = ensureSkinDir();
        DefaultAnimBootstrap.ensureDirectories(skinDir);
        this.defaultAnimDir = DefaultAnimBootstrap.getDefaultAnimDir(skinDir);
        PmxMod.LOG.info("3d-skin directory: " + skinDir.getAbsolutePath());
    }

    private static File ensureSkinDir() {
        File dir = new File(Minecraft.getMinecraft().mcDataDir, MODEL_ROOT_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
            PmxMod.LOG.info("Created 3d-skin directory: " + dir.getAbsolutePath());
        }
        return dir;
    }

    public static File getSkinDir() {
        return new File(Minecraft.getMinecraft().mcDataDir, MODEL_ROOT_DIR);
    }

    /**
     * 扫描所有可用模型名称。
     * 会同时扫描顶级目录（实体名）和 EntityPlayer/ 二级目录（玩家模型）。
     * 
     * @return 形如 "zombie" 或 "EntityPlayer/miku" 的模型标识
     */
    public static List<String> scanAvailableModels() {
        List<String> names = new ArrayList<>();
        File dir = getSkinDir();
        if (!dir.exists() || !dir.isDirectory()) return names;

        // Scan top-level (entity-type) models
        scanDirForModels(dir, "", names);

        // Scan EntityPlayer/ subfolder
        File playerDir = new File(dir, PLAYER_MODEL_DIR);
        if (playerDir.isDirectory()) {
            scanDirForModels(playerDir, PLAYER_MODEL_DIR + "/", names);
        }

        return names;
    }

    private static void scanDirForModels(File baseDir, String prefix, List<String> out) {
        File[] subDirs = baseDir.listFiles(
            f -> f.isDirectory() && !f.getName()
                .startsWith(".")
                && !f.getName()
                    .equals(DefaultAnimBootstrap.DEFAULT_ANIM_DIR)
                && !f.getName()
                    .equals(DefaultAnimBootstrap.CUSTOM_ANIM_DIR));
        if (subDirs == null) return;

        for (File sub : subDirs) {
            if (hasModelFile(sub)) {
                out.add(prefix + sub.getName());
            }
        }
    }

    private static boolean hasModelFile(File dir) {
        String[] files = dir.list();
        if (files == null) return false;
        return Arrays.stream(files)
            .anyMatch(
                f -> f.toLowerCase()
                    .endsWith(".pmx")
                    || f.toLowerCase()
                        .endsWith(".pmd"));
    }

    /**
     * 获取或加载模型
     */
    public OpenGlModelInstance acquire(String modelName) {
        // Native engine not available → no model rendering
        if (!NativeBridge.isNativeAvailable()) return null;

        if (modelName == null || modelName.isEmpty() || "unknown".equals(modelName)) {
            return null;
        }

        String normalized = modelName.toLowerCase();

        OpenGlModelInstance existing = cache.get(normalized);
        if (existing != null) return existing;

        if (pending.putIfAbsent(normalized, true) != null) return null;

        try {
            OpenGlModelInstance instance = loadModel(modelName);
            if (instance != null) {
                cache.put(normalized, instance);
                PmxMod.LOG.info("Loaded MMD model: " + modelName);
            }
            return instance;
        } catch (Exception e) {
            PmxMod.LOG.error("Failed to load model: " + modelName, e);
            return null;
        } finally {
            pending.remove(normalized);
        }
    }

    public void reload(String modelName) {
        OpenGlModelInstance old = cache.remove(modelName.toLowerCase());
        if (old != null) old.dispose();
    }

    public void reloadAll() {
        for (OpenGlModelInstance inst : cache.values()) {
            inst.dispose();
        }
        cache.clear();
    }

    public void tick() {}

    public int loadedCount() {
        return cache.size();
    }

    private OpenGlModelInstance loadModel(String modelName) {
        String modelDir = resolveModelDir(modelName);
        if (modelDir == null) return null;

        File dir = new File(modelDir);
        if (!dir.exists() || !dir.isDirectory()) return null;

        File modelFile = findModelFile(dir);
        if (modelFile == null) {
            PmxMod.LOG.warn("No .pmx or .pmd file found in: " + modelDir);
            return null;
        }

        boolean isPmd = modelFile.getName()
            .toLowerCase()
            .endsWith(".pmd");

        long handle = isPmd ? backend.loadPmdModel(modelFile.getAbsolutePath(), modelDir, 3)
            : backend.loadPmxModel(modelFile.getAbsolutePath(), modelDir, 3);

        if (handle == 0) {
            PmxMod.LOG.warn("Native engine failed to load model: " + modelFile.getAbsolutePath());
            return null;
        }

        OpenGlModelInstance instance = OpenGlModelInstance.createFromHandle(backend, handle, modelDir);

        // Initialize animation library for this model
        if (instance != null) {
            AnimationLibrary animLib = new AnimationLibrary(backend, instance, modelDir, defaultAnimDir);
            animLib.scanAndLoad();
            instance.setAnimationLibrary(animLib);
        }

        return instance;
    }

    /**
     * 查找模型文件，优先选择 model.pmx
     */
    private static File findModelFile(File dir) {
        File[] files = dir.listFiles();
        if (files == null) return null;

        // Priority 1: model.pmx
        for (File f : files) {
            if (f.isFile() && f.getName()
                .equalsIgnoreCase("model.pmx")) {
                return f;
            }
        }

        // Priority 2: model.pmd
        for (File f : files) {
            if (f.isFile() && f.getName()
                .equalsIgnoreCase("model.pmd")) {
                return f;
            }
        }

        // Priority 3: any .pmx
        File firstPmd = null;
        for (File f : files) {
            String name = f.getName()
                .toLowerCase();
            if (f.isFile() && name.endsWith(".pmx")) return f;
            if (f.isFile() && name.endsWith(".pmd") && firstPmd == null) firstPmd = f;
        }

        return firstPmd;
    }

    /**
     * 解析模型目录路径。
     * 查找顺序:
     * 1. 3d-skin/<modelName>/ (顶级匹配，如 "zombie")
     * 2. 3d-skin/EntityPlayer/<modelName>/ (玩家模型)
     * 3. 大小写不敏感匹配
     */
    private String resolveModelDir(String modelName) {
        // Normalize the path (handle "EntityPlayer/miku" format)
        String normalizedPath = modelName.replace('\\', '/');
        File exactDir = new File(skinDir, normalizedPath);
        if (exactDir.isDirectory()) return exactDir.getAbsolutePath();

        // Try EntityPlayer/ prefix for player names
        File playerDir = new File(skinDir, PLAYER_MODEL_DIR + "/" + normalizedPath);
        if (playerDir.isDirectory()) return playerDir.getAbsolutePath();

        // Case-insensitive search in top-level
        File[] topDirs = skinDir.listFiles(
            f -> f.isDirectory() && !f.getName()
                .startsWith("."));
        if (topDirs != null) {
            for (File d : topDirs) {
                if (d.getName()
                    .equalsIgnoreCase(modelName)) {
                    return d.getAbsolutePath();
                }
            }
        }

        // Case-insensitive search within EntityPlayer/
        File epDir = new File(skinDir, PLAYER_MODEL_DIR);
        File[] epSubs = epDir.listFiles(
            f -> f.isDirectory() && !f.getName()
                .startsWith("."));
        if (epSubs != null) {
            for (File d : epSubs) {
                if (d.getName()
                    .equalsIgnoreCase(modelName)) {
                    return d.getAbsolutePath();
                }
            }
        }

        PmxMod.LOG.debug("Model not found: {}", modelName);
        return null;
    }
}
