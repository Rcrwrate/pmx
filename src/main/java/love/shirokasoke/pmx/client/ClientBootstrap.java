package love.shirokasoke.pmx.client;

import java.util.List;
import java.util.Map;

import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;

import org.lwjgl.input.Keyboard;

import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import love.shirokasoke.pmx.Config;
import love.shirokasoke.pmx.PmxMod;
import love.shirokasoke.pmx.bridge.NativeBridge;
import love.shirokasoke.pmx.bridge.RenderBackendPort;
import love.shirokasoke.pmx.command.PmxCommand;
import love.shirokasoke.pmx.model.ModelRepository;
import love.shirokasoke.pmx.render.entity.MmdSkinRenderer;
import love.shirokasoke.pmx.render.shader.ToonShaderCpu;

/**
 * 客户端引导 - 初始化渲染运行时，自动扫描 3d-skin/ 并注册实体渲染器。
 *
 * 目录结构:
 * .minecraft/3d-skin/
 * ├── EntityPlayer/miku/model.pmx → 玩家可用模型
 * ├── zombie/model.pmx → 替换僵尸渲染
 * ├── DefaultAnim/ → 默认动画 (自动创建)
 * └── CustomAnim/ → 自定义动画 (自动创建)
 */
public class ClientBootstrap {

    private static RenderBackendPort backend;
    private static ModelRepository modelRepository;
    private static boolean initialized = false;

    public static final KeyBinding KEY_RELOAD_MODELS = new KeyBinding(
        "key.pmx.reload",
        Keyboard.KEY_R,
        "key.categories.pmx");
    public static final KeyBinding KEY_TOGGLE_PHYSICS = new KeyBinding(
        "key.pmx.toggle_physics",
        Keyboard.KEY_P,
        "key.categories.pmx");

    private ClientBootstrap() {}

    public static void init() {
        if (initialized) return;

        PmxMod.LOG.info("Initializing MMD client rendering runtime...");

        try {
            // Initialize native bridge
            backend = NativeBridge.get();
            PmxMod.LOG.info("Native bridge initialized");

            // Initialize toon shader
            if (Config.mmdShaderEnabled) {
                ToonShaderCpu.getInstance()
                    .initialize();
            }

            // Register key bindings
            cpw.mods.fml.client.registry.ClientRegistry.registerKeyBinding(KEY_RELOAD_MODELS);
            cpw.mods.fml.client.registry.ClientRegistry.registerKeyBinding(KEY_TOGGLE_PHYSICS);

            // Register client-only /mmd command
            ClientCommandHandler.instance.registerCommand(new PmxCommand());

            // Register client event handlers
            MinecraftForge.EVENT_BUS.register(new ClientEventHandler());
            cpw.mods.fml.common.FMLCommonHandler.instance()
                .bus()
                .register(new ClientTickHandler());

            initialized = true;
            PmxMod.LOG.info("MMD client runtime initialized");
        } catch (Exception e) {
            PmxMod.LOG.error("Failed to initialize MMD client runtime", e);
        }
    }

    public static void postInit() {
        // Lazy-init model repository (needs Minecraft dir)
        if (modelRepository == null) {
            modelRepository = new ModelRepository(backend);
            PmxMod.LOG.info("Model repository initialized");
        }
        reloadEntityRenders();
    }

    public static ModelRepository getModelRepository() {
        return modelRepository;
    }

    public static RenderBackendPort getBackend() {
        return backend;
    }

    /**
     * 扫描 3d-skin/ 并自动注册实体渲染器和玩家模型。
     */
    @SuppressWarnings("unchecked")
    private static void reloadEntityRenders() {
        List<String> models = ModelRepository.scanAvailableModels();
        int entityReg = 0;
        int playerModels = 0;

        Map<String, Class<? extends Entity>> nameToClass = EntityList.stringToClassMapping;

        for (String modelPath : models) {
            // Extract just the model name (last path segment)
            String modelName = modelPath;
            int slashIdx = modelName.lastIndexOf('/');
            if (slashIdx >= 0) {
                modelName = modelName.substring(slashIdx + 1);
            }

            // EntityPlayer/ models: available for player use (no auto-register needed,
            // PlayerRendererMixin handles by player name)
            if (modelPath.startsWith(ModelRepository.PLAYER_MODEL_DIR + "/")) {
                PmxMod.LOG.debug("Player model available: {}", modelName);
                playerModels++;
                continue;
            }

            // Top-level models: try to match entity type and auto-register renderer
            Class<? extends Entity> entityClass = nameToClass.get(modelName);

            // Case-insensitive fallback
            if (entityClass == null) {
                for (Map.Entry<String, Class<? extends Entity>> entry : nameToClass.entrySet()) {
                    if (entry.getKey()
                        .equalsIgnoreCase(modelName)) {
                        entityClass = entry.getValue();
                        break;
                    }
                }
            }

            if (entityClass != null) {
                RenderingRegistry.registerEntityRenderingHandler(entityClass, new MmdSkinRenderer(modelPath));
                PmxMod.LOG.info("Registered MMD render for entity: {}", modelName);
                entityReg++;
            } else {
                PmxMod.LOG.debug("Model '{}' — no matching entity type, " + "available by player name", modelName);
            }
        }

        PmxMod.LOG.info("3d-scan: {} player models, {} entity renders registered", playerModels, entityReg);
    }

    /** 客户端事件处理器 */
    public static class ClientEventHandler {

        @SubscribeEvent
        public void onRenderWorldLast(RenderWorldLastEvent event) {
            // Stage rendering (future)
        }
    }

    /** 客户端 Tick 处理器 */
    public static class ClientTickHandler {

        @SubscribeEvent
        public void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;

            if (KEY_RELOAD_MODELS.isPressed()) {
                if (modelRepository != null) {
                    modelRepository.reloadAll();
                    reloadEntityRenders();
                    PmxMod.LOG.info("Reloaded all MMD models from 3d-skin/");
                }
            }

            if (KEY_TOGGLE_PHYSICS.isPressed()) {
                Config.physicsEnabled = !Config.physicsEnabled;
                PmxMod.LOG.info("Physics: " + (Config.physicsEnabled ? "enabled" : "disabled"));
            }

            if (modelRepository != null) {
                modelRepository.tick();
            }
        }
    }
}
