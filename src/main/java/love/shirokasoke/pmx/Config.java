package love.shirokasoke.pmx;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

public class Config {

    public static boolean gpuSkinningEnabled = false;
    public static boolean mmdShaderEnabled = true;
    public static boolean autoBlinkEnabled = true;
    public static boolean eyeTrackingEnabled = true;
    public static boolean physicsEnabled = true;
    public static float physicsGravityY = -9.8f;
    public static float physicsFps = 60.0f;
    public static int maxSubstepCount = 5;
    public static float modelScale = 1.0f;
    public static float inventoryScale = 1.0f;
    public static boolean outlineEnabled = true;
    public static float outlineWidth = 0.002f;
    public static int shaderPipelineMode = 1;

    public static void synchronizeConfiguration(File configFile) {
        Configuration cfg = new Configuration(configFile);

        try {
            cfg.load();

            cfg.addCustomCategoryComment("general", "General MMD rendering settings");
            modelScale = cfg.getFloat("modelScale", "general", modelScale, 0.1f, 10.0f, "Default model scale in world");
            inventoryScale = cfg
                .getFloat("inventoryScale", "general", inventoryScale, 0.1f, 10.0f, "Default model scale in inventory");

            cfg.addCustomCategoryComment("rendering", "Rendering backend settings");
            gpuSkinningEnabled = cfg.getBoolean(
                "gpuSkinningEnabled",
                "rendering",
                gpuSkinningEnabled,
                "Enable GPU skinning (requires OpenGL 4.3+)");
            mmdShaderEnabled = cfg
                .getBoolean("mmdShaderEnabled", "rendering", mmdShaderEnabled, "Enable custom MMD toon shader");
            shaderPipelineMode = cfg.getInt(
                "shaderPipelineMode",
                "rendering",
                shaderPipelineMode,
                0,
                1,
                "Shader mode: 0=MC default, 1=MMD toon shader");
            outlineEnabled = cfg
                .getBoolean("outlineEnabled", "rendering", outlineEnabled, "Enable toon outline rendering");
            outlineWidth = cfg.getFloat("outlineWidth", "rendering", outlineWidth, 0.0001f, 0.1f, "Outline line width");

            cfg.addCustomCategoryComment("animation", "Animation and physics settings");
            autoBlinkEnabled = cfg
                .getBoolean("autoBlinkEnabled", "animation", autoBlinkEnabled, "Enable auto blinking");
            eyeTrackingEnabled = cfg.getBoolean(
                "eyeTrackingEnabled",
                "animation",
                eyeTrackingEnabled,
                "Enable eye tracking towards camera");
            physicsEnabled = cfg
                .getBoolean("physicsEnabled", "animation", physicsEnabled, "Enable MMD physics simulation");
            physicsGravityY = cfg
                .getFloat("physicsGravityY", "animation", physicsGravityY, -50.0f, 0.0f, "Physics gravity Y component");
            physicsFps = cfg.getFloat("physicsFps", "animation", physicsFps, 15.0f, 120.0f, "Physics simulation FPS");
            maxSubstepCount = cfg
                .getInt("maxSubstepCount", "animation", maxSubstepCount, 1, 20, "Max physics substeps per frame");

        } catch (Exception e) {
            PmxMod.LOG.error("Failed to load config", e);
        } finally {
            if (cfg.hasChanged()) {
                cfg.save();
            }
        }
    }
}
