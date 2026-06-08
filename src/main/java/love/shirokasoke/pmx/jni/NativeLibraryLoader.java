package love.shirokasoke.pmx.jni;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.LinkedHashSet;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 原生库加载器 - 负责平台识别、临时解压、加载与版本校验。
 * 迁移自 MC-MMD-rust 1.20.x 的 NativeLibraryLoader。
 */
public final class NativeLibraryLoader {

    private static final Logger LOG = LogManager.getLogger();

    private static final boolean isAndroid;
    private static final boolean isLinux;
    private static final boolean isWindows;
    private static final boolean isMacOS;
    private static final boolean isArm64;
    private static final boolean isLoongArch64;
    private static final boolean isRiscv64;

    static {
        String os = System.getProperty("os.name")
            .toLowerCase();
        isWindows = os.contains("windows");
        isMacOS = os.contains("mac");

        String arch = System.getProperty("os.arch")
            .toLowerCase();
        isArm64 = arch.contains("aarch64") || arch.contains("arm64");
        isLoongArch64 = arch.contains("loongarch64") || arch.contains("loong64");
        isRiscv64 = arch.contains("riscv64");

        boolean androidDetected = false;
        String[] launcherEnvKeys = { "FCL_NATIVEDIR", "POJAV_NATIVEDIR", "MOD_ANDROID_RUNTIME", "FCL_VERSION_CODE" };
        for (String key : launcherEnvKeys) {
            String val = System.getenv(key);
            if (val != null && !val.isEmpty()) {
                androidDetected = true;
                break;
            }
        }
        if (!androidDetected) {
            String androidRoot = System.getenv("ANDROID_ROOT");
            String androidData = System.getenv("ANDROID_DATA");
            androidDetected = (androidRoot != null && !androidRoot.isEmpty())
                || (androidData != null && !androidData.isEmpty());
        }
        if (!androidDetected) {
            try {
                androidDetected = new File("/system/build.prop").exists();
            } catch (Exception ignored) {}
        }
        if (!androidDetected) {
            String vendor = System.getProperty("java.vendor", "")
                .toLowerCase();
            String vmName = System.getProperty("java.vm.name", "")
                .toLowerCase();
            androidDetected = vendor.contains("android") || vmName.contains("dalvik") || vmName.contains("art");
        }
        isAndroid = androidDetected;
        isLinux = os.contains("linux") && !isAndroid;
    }

    static final String LIBRARY_VERSION = "v1.0.5-1.7.10";

    private static final String TEMP_DIR_PREFIX = "pmx-native-";
    private static final Object TEMP_DIR_LOCK = new Object();
    private static volatile Path sessionTempDirectory;

    public static boolean isAndroid() {
        return isAndroid;
    }

    private NativeLibraryLoader() {}

    static void loadAndVerify(NativeFunc instance) {
        boolean loaded = false;
        try {
            for (NativeLibrarySpec library : resolveLibrariesForCurrentPlatform()) {
                loadBundledLibrary(library);
            }
            loaded = true;
        } catch (UnsatisfiedLinkError e) {
            LOG.error("Failed to load native library: " + e.getMessage());
            LOG.warn("MC-MMD-rust will run without native engine. Model rendering disabled.");
        }

        if (loaded) {
            try {
                verifyLoadedLibraryVersion(instance);
            } catch (Exception | Error e) {
                LOG.warn("Version verification failed: " + e.getMessage());
            }
        }
    }

    private static List<NativeLibrarySpec> resolveLibrariesForCurrentPlatform() {
        String libName = isWindows ? "mmd_engine.dll" : isMacOS ? "libmmd_engine.dylib" : "libmmd_engine.so";

        if (isAndroid) {
            String archDir = isArm64 ? "android-arm64" : "android-amd64";
            return java.util.Arrays.asList(
                new NativeLibrarySpec("/natives/" + archDir + "/libc++_shared.so", "libc++_shared.so"),
                new NativeLibrarySpec("/natives/" + archDir + "/libmmd_engine.so", "libmmd_engine.so"));
        }

        String archDir;
        if (isWindows) {
            archDir = isArm64 ? "windows-arm64" : "windows-x64";
        } else if (isMacOS) {
            archDir = isArm64 ? "macos-arm64" : "macos-x64";
        } else {
            if (isArm64) archDir = "linux-arm64";
            else if (isLoongArch64) archDir = "linux-loongarch64";
            else if (isRiscv64) archDir = "linux-riscv64";
            else archDir = "linux-x64";
        }
        LOG.info("Detected platform: " + archDir + " (" + System.getProperty("os.name") + ")");

        return java.util.Arrays.asList(new NativeLibrarySpec("/natives/" + archDir + "/" + libName, libName));
    }

    private static void loadBundledLibrary(NativeLibrarySpec library) {
        Path extractedPath = extractBundledLibrary(library);
        try {
            System.load(
                extractedPath.toAbsolutePath()
                    .toString());
            LOG.info("Loaded native library: " + library.fileName());
        } catch (Error error) {
            throw new UnsatisfiedLinkError(
                "Failed to load native library: " + library
                    .resourcePath() + " -> " + extractedPath + ": " + error.getMessage());
        }
    }

    private static Path extractBundledLibrary(NativeLibrarySpec library) {
        Path targetPath = ensureSessionTempDirectory().resolve(library.fileName());

        // Check if already extracted
        if (Files.exists(targetPath)) {
            try {
                System.load(
                    targetPath.toAbsolutePath()
                        .toString());
                LOG.debug("Native library already extracted at: " + targetPath);
                return targetPath;
            } catch (Error ignored) {
                // re-extract if incompatible
            }
        }

        try (InputStream is = NativeLibraryLoader.class.getResourceAsStream(library.resourcePath())) {
            if (is == null) {
                throw new UnsatisfiedLinkError("Native library resource not found: " + library.resourcePath());
            }
            Files.copy(is, targetPath, StandardCopyOption.REPLACE_EXISTING);
            markForDeletionOnExit(targetPath);
            return targetPath;
        } catch (IOException exception) {
            throw new UnsatisfiedLinkError(
                "Failed to extract native library: " + library.resourcePath() + " -> " + targetPath);
        }
    }

    private static Path ensureSessionTempDirectory() {
        if (sessionTempDirectory == null) {
            synchronized (TEMP_DIR_LOCK) {
                if (sessionTempDirectory == null) {
                    sessionTempDirectory = createSessionTempDirectory();
                }
            }
        }
        return sessionTempDirectory;
    }

    private static Path createSessionTempDirectory() {
        for (Path root : resolveTempRootCandidates()) {
            try {
                Files.createDirectories(root);
                if (!Files.isDirectory(root) || !Files.isWritable(root)) continue;

                Path directory = Files.createTempDirectory(root, TEMP_DIR_PREFIX);
                markForDeletionOnExit(directory);
                Runtime.getRuntime()
                    .addShutdownHook(new Thread(() -> deleteRecursively(directory), "pmx-native-cleanup"));
                LOG.info("Native library temp dir: " + directory.toAbsolutePath());
                return directory;
            } catch (IOException exception) {
                LOG.debug("Cannot create temp dir in: " + root);
            }
        }
        throw new UnsatisfiedLinkError("Cannot create temp directory for native libraries");
    }

    private static List<Path> resolveTempRootCandidates() {
        LinkedHashSet<Path> candidates = new LinkedHashSet<>();

        String tmpdir = System.getProperty("java.io.tmpdir");
        if (tmpdir != null && !tmpdir.isEmpty()) {
            candidates.add(
                Paths.get(tmpdir)
                    .toAbsolutePath()
                    .normalize());
        }

        if (isAndroid) {
            for (String key : new String[] { "MOD_ANDROID_RUNTIME", "POJAV_NATIVEDIR", "FCL_NATIVEDIR" }) {
                String val = System.getenv(key);
                if (val != null && !val.isEmpty()) {
                    candidates.add(
                        Paths.get(val)
                            .toAbsolutePath()
                            .normalize());
                }
            }
        }

        String home = System.getProperty("user.home");
        if (home != null && !home.isEmpty()) {
            candidates.add(
                Paths.get(home)
                    .toAbsolutePath()
                    .normalize());
        }

        return new java.util.ArrayList<>(candidates);
    }

    private static void markForDeletionOnExit(Path path) {
        try {
            path.toFile()
                .deleteOnExit();
        } catch (Exception ignored) {}
    }

    private static void deleteRecursively(Path path) {
        if (path == null || !Files.exists(path)) return;
        try {
            Files.walkFileTree(path, new SimpleFileVisitor<Path>() {

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Files.deleteIfExists(file);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                    Files.deleteIfExists(dir);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException exception) {
            LOG.debug("Failed to clean up temp dir: " + path);
        }
    }

    private static void verifyLoadedLibraryVersion(NativeFunc instance) {
        try {
            String rustVersion = instance.GetVersion();
            if (!LIBRARY_VERSION.equals(rustVersion)) {
                LOG.warn(
                    "Native library version mismatch! Java expects: " + LIBRARY_VERSION + ", Rust: " + rustVersion);
            }
        } catch (Exception | Error e) {
            LOG.warn("Version verification failed: " + e.getMessage());
        }
    }

    private static class NativeLibrarySpec {

        final String resourcePath;
        final String fileName;

        NativeLibrarySpec(String resourcePath, String fileName) {
            this.resourcePath = resourcePath;
            this.fileName = fileName;
        }

        String resourcePath() {
            return resourcePath;
        }

        String fileName() {
            return fileName;
        }
    }
}
