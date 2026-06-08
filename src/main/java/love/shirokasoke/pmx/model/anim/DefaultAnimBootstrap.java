package love.shirokasoke.pmx.model.anim;

import java.io.File;

import love.shirokasoke.pmx.PmxMod;

/**
 * 默认动画引导 - 确保 DefaultAnim/ 目录存在，
 * 并以默认配置引导用户创建动画文件。
 */
public class DefaultAnimBootstrap {

    /** DefaultAnim 子目录名 */
    public static final String DEFAULT_ANIM_DIR = "DefaultAnim";

    /** CustomAnim 子目录名 */
    public static final String CUSTOM_ANIM_DIR = "CustomAnim";

    /** 需要匹配的动画槽位列表 */
    public static final String[] ANIMATION_SLOTS = { "idle", "walk", "sprint", "sneak", "air", "swim", "crawl", "sleep",
        "die", "ride", "driven", "onHorse", "elytraFly", "onClimbable", "onClimbableUp", "onClimbableDown", "lieDown",
        "swingRight", "swingLeft" };

    /** 预设空 VMD 文件的最小字节序列 (典型的空动画) */
    private static final byte[] EMPTY_VMD_TEMPLATE = createMinimalVmd();

    private DefaultAnimBootstrap() {}

    /**
     * 确保 DefaultAnim/ 和 CustomAnim/ 目录存在
     */
    public static void ensureDirectories(File skinDir) {
        File defaultDir = new File(skinDir, DEFAULT_ANIM_DIR);
        if (!defaultDir.exists()) {
            defaultDir.mkdirs();
            PmxMod.LOG.info("Created DefaultAnim directory: " + defaultDir.getAbsolutePath());
        }

        File customDir = new File(skinDir, CUSTOM_ANIM_DIR);
        if (!customDir.exists()) {
            customDir.mkdirs();
            PmxMod.LOG.info("Created CustomAnim directory: " + customDir.getAbsolutePath());
        }

        // Create README in DefaultAnim to guide users
        File readme = new File(defaultDir, "README.txt");
        if (!readme.exists()) {
            try {
                String content = "Place your default .vmd animation files here.\n" + "Supported animation slots:\n"
                    + "  idle.vmd   - Standing still\n"
                    + "  walk.vmd   - Walking\n"
                    + "  sprint.vmd - Sprinting\n"
                    + "  sneak.vmd  - Sneaking\n"
                    + "  swim.vmd   - Swimming\n"
                    + "  sleep.vmd  - Sleeping\n"
                    + "  die.vmd    - Death\n"
                    + "  ride.vmd   - Riding\n"
                    + "  air.vmd    - In air / jumping\n"
                    + "  swingRight.vmd - Right hand swing\n"
                    + "  swingLeft.vmd  - Left hand swing\n"
                    + "\n"
                    + "You can also put animations in your model's 'anims/' subfolder\n"
                    + "to override defaults for that specific model.\n";
                java.io.PrintWriter pw = new java.io.PrintWriter(readme, "UTF-8");
                pw.print(content);
                pw.close();
            } catch (Exception e) {
                PmxMod.LOG.debug("Failed to create README in DefaultAnim/", e);
            }
        }
    }

    /**
     * 获取 DefaultAnim 目录路径
     */
    public static String getDefaultAnimDir(File skinDir) {
        return new File(skinDir, DEFAULT_ANIM_DIR).getAbsolutePath();
    }

    /**
     * 获取 CustomAnim 目录路径
     */
    public static String getCustomAnimDir(File skinDir) {
        return new File(skinDir, CUSTOM_ANIM_DIR).getAbsolutePath();
    }

    /**
     * 生成最小化的空 VMD 文件字节数组（用作占位/模板）。
     * 注意: 这不是有效的可播放 VMD，只是供外部替换的标记文件。
     */
    private static byte[] createMinimalVmd() {
        // Minimal VMD header: 30 bytes magic "Vocaloid Motion Data 0002" + null
        // This is NOT a valid VMD animation - it's a template file for users to replace
        byte[] header = new byte[50];
        byte[] magic = "Vocaloid Motion Data 0002".getBytes();
        System.arraycopy(magic, 0, header, 0, Math.min(magic.length, 49));
        return header;
    }
}
