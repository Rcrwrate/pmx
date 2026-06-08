package love.shirokasoke.pmx.render;

/**
 * 模型材质定义 - MMD 子网格材质信息。
 * 迁移自 MC-MMD-rust 1.20.x 的 ModelMaterial。
 */
public class ModelMaterial {
    public int tex = 0;
    public boolean hasAlpha = false;
    public String name = "";
    public String texturePath = "";
    public boolean ownsTexture = false;

    private static final String[] FACIAL_TOKENS = {
        "eye", "瞳", "目", "eyes", "eyebrow", "眉", "eyebrow",
        "mouth", "唇", "口", "lip", "teeth", "歯", "tongue", "舌",
        "highlight", "ハイライト", "specular"
    };

    private Boolean facialCache = null;

    public boolean isFacialFeature() {
        if (facialCache == null) {
            String lower = (name + "/" + texturePath).toLowerCase();
            facialCache = containsFacialToken(lower);
        }
        return facialCache;
    }

    private static boolean containsFacialToken(String text) {
        for (String token : FACIAL_TOKENS) {
            if (text.contains(token)) return true;
        }
        return false;
    }
}
