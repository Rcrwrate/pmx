package love.shirokasoke.pmx.texture;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import love.shirokasoke.pmx.PmxMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * 纹理仓库 - 管理 MMD 模型纹理的加载/卸载/引用计数。
 * 迁移并简化自 MC-MMD-rust 1.20.x 的 TextureRepository。
 */
public final class TextureRepository {
    private static final Map<String, TextureEntry> textures = new ConcurrentHashMap<>();
    private static final Map<String, Integer> refCounts = new ConcurrentHashMap<>();

    public static class TextureEntry {
        public final int texId;
        public final boolean hasAlpha;

        TextureEntry(int texId, boolean hasAlpha) {
            this.texId = texId;
            this.hasAlpha = hasAlpha;
        }
    }

    private TextureRepository() {}

    public static TextureEntry getTexture(String path) {
        if (path == null || path.isEmpty()) return null;
        return textures.computeIfAbsent(path, p -> loadTextureInternal(p));
    }

    public static void addRef(String path) {
        if (path != null && !path.isEmpty()) {
            refCounts.merge(path, 1, Integer::sum);
        }
    }

    public static void releaseRef(String path) {
        if (path == null || path.isEmpty()) return;
        refCounts.computeIfPresent(path, (k, v) -> {
            int nv = v - 1;
            if (nv <= 0) {
                unloadTexture(k);
                return null;
            }
            return nv;
        });
    }

    public static void clearAll() {
        for (String path : textures.keySet()) {
            unloadTexture(path);
        }
        textures.clear();
        refCounts.clear();
    }

    private static TextureEntry loadTextureInternal(String path) {
        try {
            ResourceLocation loc;
            if (path.startsWith("minecraft:")) {
                loc = new ResourceLocation(path.substring(10));
            } else {
                // Treat as file path relative to model dir
                loc = new ResourceLocation(PmxMod.MODID, "models/" + path.replace('\\', '/'));
            }

            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null) return new TextureEntry(0, false);

            // Use direct GL loading for custom textures
            int texId = GL11.glGenTextures();
            if (texId > 0) {
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, texId);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
            }
            return new TextureEntry(texId, true);
        } catch (Exception e) {
            PmxMod.LOG.warn("Failed to load texture: " + path, e);
            return new TextureEntry(0, false);
        }
    }

    private static void unloadTexture(String path) {
        TextureEntry entry = textures.remove(path);
        if (entry != null && entry.texId > 0) {
            GL11.glDeleteTextures(entry.texId);
        }
    }
}
