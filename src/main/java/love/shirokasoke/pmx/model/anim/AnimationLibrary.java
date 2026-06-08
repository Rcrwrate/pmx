package love.shirokasoke.pmx.model.anim;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

import love.shirokasoke.pmx.PmxMod;
import love.shirokasoke.pmx.bridge.RenderBackendPort;
import love.shirokasoke.pmx.model.ModelInstance;

/**
 * 动画库 - 管理一个模型的 VMD 动画加载和槽位映射。
 * 动画槽位名称 (slotName) 对应实体状态，如 "idle", "walk", "sprint" 等。
 */
public class AnimationLibrary {

    private final RenderBackendPort backend;
    private final ModelInstance model;
    private final String modelDir;
    private final String defaultAnimDir;

    /** slotName -> animHandle (Rust native handle) */
    private final Map<String, Long> slotToAnim = new HashMap<>();

    /** slotName -> anim file path (for reload) */
    private final Map<String, String> slotToPath = new HashMap<>();

    /** Currently active animation slot */
    private String currentSlot = "idle";

    /** Currently active animation handle */
    private long currentAnimHandle = 0;

    public AnimationLibrary(RenderBackendPort backend, ModelInstance model, String modelDir, String defaultAnimDir) {
        this.backend = backend;
        this.model = model;
        this.modelDir = modelDir;
        this.defaultAnimDir = defaultAnimDir;
    }

    /**
     * 扫描并加载所有可用动画。
     * 优先级: 模型专属 anims/ > 模型根目录 VMD > DefaultAnim/
     */
    public void scanAndLoad() {
        // Slot names to search for
        String[] slots = { "idle", "walk", "sprint", "sneak", "air", "swim", "crawl", "sleep", "die", "ride", "driven",
            "onHorse", "elytraFly", "onClimbable", "onClimbableUp", "onClimbableDown", "lieDown", "swingRight",
            "swingLeft" };

        for (String slot : slots) {
            String vmdPath = findVmdForSlot(slot);
            if (vmdPath != null) {
                loadAnimation(slot, vmdPath);
            }
        }

        PmxMod.LOG.debug(
            "Animation library scanned for model '{}': {} animations loaded",
            model.getModelName(),
            slotToAnim.size());
    }

    /**
     * 查找槽位对应的 VMD 文件，按优先级:
     * 1. modelDir/anims/<slot>.vmd (模型专属)
     * 2. modelDir/<slot>.vmd (模型根目录)
     * 3. defaultAnimDir/<slot>.vmd (默认动画)
     */
    private String findVmdForSlot(String slot) {
        String vmdName = slot + ".vmd";

        // Priority 1: anims/ subfolder
        File animsDir = new File(modelDir, "anims");
        if (animsDir.isDirectory()) {
            File f = new File(animsDir, vmdName);
            if (f.isFile()) return f.getAbsolutePath();
        }

        // Priority 2: model root
        File f = new File(modelDir, vmdName);
        if (f.isFile()) return f.getAbsolutePath();

        // Priority 3: default anim dir
        if (defaultAnimDir != null) {
            File defF = new File(defaultAnimDir, vmdName);
            if (defF.isFile()) return defF.getAbsolutePath();
        }

        return null;
    }

    /**
     * 加载指定槽位的 VMD 动画
     */
    public void loadAnimation(String slot, String vmdPath) {
        long animHandle = backend.loadAnimation(model.getModelHandle(), vmdPath);
        if (animHandle != 0) {
            // Release old animation for this slot
            Long old = slotToAnim.put(slot, animHandle);
            if (old != null && old != 0) {
                backend.deleteAnimation(old);
            }
            slotToPath.put(slot, vmdPath);
            PmxMod.LOG.debug("Loaded animation '{}' for slot '{}'", vmdPath, slot);
        }
    }

    /**
     * 获取指定槽位的动画 handle
     */
    public long getAnimation(String slot) {
        Long anim = slotToAnim.get(slot);
        return anim != null ? anim : 0;
    }

    /**
     * 切换到指定动画槽位。
     * 仅在槽位实际变化时才切换，避免重复调用。
     */
    public void playSlot(String slot) {
        if (slot == null || slot.equals(currentSlot)) return;

        long anim = getAnimation(slot);
        if (anim == 0) {
            // Fallback to idle
            if (!"idle".equals(slot)) {
                anim = getAnimation("idle");
                if (anim == 0) return;
            } else {
                return;
            }
        }

        model.changeAnim(anim, 0);
        model.setLayerLoop(0, true);
        currentSlot = slot;
        currentAnimHandle = anim;
    }

    /**
     * 获取当前播放的动画槽位名
     */
    public String getCurrentSlot() {
        return currentSlot;
    }

    /**
     * 释放所有动画资源
     */
    public void dispose() {
        for (long handle : slotToAnim.values()) {
            if (handle != 0) {
                backend.deleteAnimation(handle);
            }
        }
        slotToAnim.clear();
        slotToPath.clear();
    }

    /**
     * 重载所有动画
     */
    public void reload() {
        dispose();
        scanAndLoad();
    }
}
