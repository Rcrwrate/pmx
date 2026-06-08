package love.shirokasoke.pmx.model.render;

/**
 * 渲染场景上下文 - 描述模型渲染发生的环境。
 * 迁移自 MC-MMD-rust 1.20.x 的 RenderScene。
 */
public class RenderScene {

    public enum SceneType {
        WORLD,
        INVENTORY,
        ITEM,
        GUI,
        FIRST_PERSON,
        OTHER
    }

    public static final RenderScene WORLD = new RenderScene(SceneType.WORLD, false, false);
    public static final RenderScene INVENTORY = new RenderScene(SceneType.INVENTORY, false, true);
    public static final RenderScene FIRST_PERSON = new RenderScene(SceneType.FIRST_PERSON, true, false);
    public static final RenderScene ITEM = new RenderScene(SceneType.ITEM, false, false);

    private final SceneType sceneType;
    private final boolean firstPerson;
    private final boolean mirror;

    public RenderScene(SceneType sceneType, boolean firstPerson, boolean mirror) {
        this.sceneType = sceneType;
        this.firstPerson = firstPerson;
        this.mirror = mirror;
    }

    public SceneType getSceneType() {
        return sceneType;
    }

    public boolean isFirstPerson() {
        return firstPerson;
    }

    public boolean isMirror() {
        return mirror;
    }

    public boolean isWorldScene() {
        return sceneType == SceneType.WORLD;
    }

    public boolean isInventoryScene() {
        return sceneType == SceneType.INVENTORY;
    }
}
