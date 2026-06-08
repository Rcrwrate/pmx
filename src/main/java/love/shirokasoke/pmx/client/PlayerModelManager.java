package love.shirokasoke.pmx.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 玩家模型管理器 - 追踪每个玩家当前选用的 MMD 模型。
 * 用于 Alt 轮盘模型切换功能的持久化。
 */
public class PlayerModelManager {

    private static final Map<UUID, String> selections = new HashMap<>();
    private static final Map<UUID, Float> modelScales = new HashMap<>();
    private static final Map<UUID, Boolean> eyeTrackingFlags = new HashMap<>();

    private PlayerModelManager() {}

    /** 设置玩家的当前模型（null/空 表示使用原版皮肤） */
    public static void setModel(UUID playerId, String modelName) {
        if (modelName == null || modelName.isEmpty()) {
            selections.remove(playerId);
            modelScales.remove(playerId);
            eyeTrackingFlags.remove(playerId);
        } else {
            selections.put(playerId, modelName);
        }
    }

    /** 获取玩家当前模型名，null 表示使用原版 */
    public static String getModel(UUID playerId) {
        return selections.get(playerId);
    }

    /** 玩家的模型缩放 */
    public static float getModelScale(UUID playerId) {
        Float s = modelScales.get(playerId);
        return s != null ? s : 1.0f;
    }

    public static void setModelScale(UUID playerId, float scale) {
        modelScales.put(playerId, scale);
    }

    /** 玩家的眼球追踪开关 */
    public static boolean isEyeTracking(UUID playerId) {
        Boolean f = eyeTrackingFlags.get(playerId);
        return f != null ? f : true;
    }

    public static void setEyeTracking(UUID playerId, boolean enabled) {
        eyeTrackingFlags.put(playerId, enabled);
    }

    /** 清除所有记录 */
    public static void clear() {
        selections.clear();
        modelScales.clear();
        eyeTrackingFlags.clear();
    }
}
