package love.shirokasoke.pmx.client;

import java.util.Map;

import cpw.mods.fml.client.registry.RenderingRegistry;
import love.shirokasoke.pmx.Config;
import love.shirokasoke.pmx.PmxMod;
import love.shirokasoke.pmx.bridge.NativeBridge;
import love.shirokasoke.pmx.bridge.RenderBackendPort;
import love.shirokasoke.pmx.model.ModelRepository;
import love.shirokasoke.pmx.render.entity.MmdSkinRenderer;
import love.shirokasoke.pmx.render.shader.ToonShaderCpu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.input.Keyboard;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * 客户端引导 - 初始化客户端渲染运行时。
 * 迁移并简化自 MC-MMD-rust 1.20.x 的客户端初始化代码。
 */
public class ClientBootstrap {

    private static RenderBackendPort backend;
    private static ModelRepository modelRepository;
    private static boolean initialized = false;

    // Key bindings
    public static final KeyBinding KEY_RELOAD_MODELS = new KeyBinding(
            "key.pmx.reload", Keyboard.KEY_R, "key.categories.pmx");
    public static final KeyBinding KEY_TOGGLE_PHYSICS = new KeyBinding(
            "key.pmx.toggle_physics", Keyboard.KEY_P, "key.categories.pmx");

    private ClientBootstrap() {}

    public static void init() {
        if (initialized) return;

        PmxMod.LOG.info("Initializing MMD client rendering runtime...");

        try {
            // Initialize native bridge
            backend = NativeBridge.get();
            PmxMod.LOG.info("Native bridge initialized");

            // Initialize model repository
            modelRepository = new ModelRepository(backend);
            PmxMod.LOG.info("Model repository initialized");

            // Initialize toon shader
            if (Config.mmdShaderEnabled) {
                ToonShaderCpu.getInstance().initialize();
            }

            // Register key bindings
            cpw.mods.fml.client.registry.ClientRegistry.registerKeyBinding(KEY_RELOAD_MODELS);
            cpw.mods.fml.client.registry.ClientRegistry.registerKeyBinding(KEY_TOGGLE_PHYSICS);

            // Register client event handlers
            MinecraftForge.EVENT_BUS.register(new ClientEventHandler());
            cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new ClientTickHandler());

            // Register default entity renders
            registerEntityRenders();

            initialized = true;
            PmxMod.LOG.info("MMD client runtime initialized successfully");
        } catch (Exception e) {
            PmxMod.LOG.error("Failed to initialize MMD client runtime", e);
        }
    }

    public static void postInit() {
        // Post-init: scan for models and register additional renders
    }

    public static ModelRepository getModelRepository() {
        return modelRepository;
    }

    public static RenderBackendPort getBackend() {
        return backend;
    }

    private static void registerEntityRenders() {
        // Scan for model directories and register renders
        // In a full implementation, this would scan for models and automatically
        // register entity renders matching entity names

        // Example: register a render for a specific entity type
        // RenderingRegistry.registerEntityRenderingHandler(
        //     MyCustomEntity.class, new MmdSkinRenderer("my_model_name"));

        PmxMod.LOG.info("Entity render registration complete");
    }

    /**
     * 客户端事件处理器
     */
    public static class ClientEventHandler {
        @SubscribeEvent
        public void onRenderWorldLast(RenderWorldLastEvent event) {
            // Stage rendering (future implementation)
        }
    }

    /**
     * 客户端 Tick 处理器
     */
    public static class ClientTickHandler {
        @SubscribeEvent
        public void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;

            // Handle key bindings
            if (KEY_RELOAD_MODELS.isPressed()) {
                if (modelRepository != null) {
                    modelRepository.reloadAll();
                    PmxMod.LOG.info("Reloaded all MMD models");
                }
            }

            if (KEY_TOGGLE_PHYSICS.isPressed()) {
                Config.physicsEnabled = !Config.physicsEnabled;
                PmxMod.LOG.info("Physics: " + (Config.physicsEnabled ? "enabled" : "disabled"));
            }

            // Tick model repository
            if (modelRepository != null) {
                modelRepository.tick();
            }
        }
    }
}
