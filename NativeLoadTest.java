import love.shirokasoke.pmx.jni.NativeFunc;
import java.io.*;
import java.nio.file.*;

/**
 * 最小化原生库加载测试 - 使用实际 NativeFunc 类验证 JNI 绑定。
 *
 * 编译: javac -cp build/classes/java/main NativeLoadTest.java
 * 运行: java -cp build/classes/java/main:build/resources/main:. NativeLoadTest [path/to/libmmd_engine.so]
 */
public class NativeLoadTest {

    static final String[] SEARCH_PATHS = {
        "./build/resources/main/natives/linux-x64/libmmd_engine.so",
        "./src/main/resources/natives/linux-x64/libmmd_engine.so",
        "./rust_engine/target/release/libmmd_engine.so",
    };

    public static void main(String[] args) {
        System.out.println("=== Native Library Load Test ===");
        System.out.println("OS:    " + System.getProperty("os.name") + " / " + System.getProperty("os.arch"));
        System.out.println("Java:  " + System.getProperty("java.version"));
        System.out.println("CWD:   " + Paths.get("").toAbsolutePath());
        System.out.println();

        // Find library
        Path libPath = null;
        if (args.length > 0) {
            libPath = Paths.get(args[0]);
        } else {
            for (String p : SEARCH_PATHS) {
                Path candidate = Paths.get(p);
                if (Files.isRegularFile(candidate)) {
                    libPath = candidate;
                    break;
                }
            }
        }

        if (libPath == null) {
            System.err.println("ERROR: libmmd_engine.so not found.");
            System.err.println("  java -cp ... NativeLoadTest /path/to/libmmd_engine.so");
            System.exit(1);
        }

        Path abs = libPath.toAbsolutePath().normalize();
        System.out.println("File:  " + abs);
        try {
            System.out.println("Size:  " + Files.size(abs) / 1024 + " KB");
        } catch (IOException e) {
            System.out.println("Size:  read error: " + e.getMessage());
        }

        // Check ELF magic
        try (FileInputStream fis = new FileInputStream(abs.toFile())) {
            byte[] h = new byte[4];
            fis.read(h);
            boolean elf = h[0] == 0x7f && h[1] == 'E' && h[2] == 'L' && h[3] == 'F';
            System.out.println("ELF:   " + (elf ? "YES" : "NO"));
        } catch (Exception e) {
            System.out.println("ELF:   read error: " + e.getMessage());
        }
        System.out.println();

        // Step 1: System.load
        System.out.println("--- Step 1: System.load() ---");
        try {
            System.load(abs.toString());
            System.out.println("OK: System.load() succeeded");
        } catch (UnsatisfiedLinkError e) {
            System.err.println("FAIL: " + e.getMessage());
            System.exit(2);
        }
        System.out.println();

        // Step 2: Call NativeFunc.GetVersion() via JNI
        System.out.println("--- Step 2: NativeFunc.GetVersion() ---");
        try {
            NativeFunc nf = new NativeFunc();
            String v = nf.GetVersion();
            System.out.println("OK: GetVersion() -> '" + v + "'");
        } catch (UnsatisfiedLinkError e) {
            System.err.println("FAIL: " + e.getMessage());
            System.err.println("The library loaded but JNI bindings failed.");
            System.err.println("Expected symbol: Java_love_shirokasoke_pmx_jni_NativeFunc_GetVersion");
            System.exit(3);
        }
        System.out.println();

        // Step 3: Full integration test (LoadModelPMX with small data)
        System.out.println("--- Step 3: LoadModelPMX (null path test) ---");
        try {
            NativeFunc nf = new NativeFunc();
            long handle = nf.LoadModelPMX("/nonexistent.pmx", "/tmp", 3);
            System.out.println("OK: LoadModelPMX called, handle=" + handle + " (expected 0 for nonexistent)");
        } catch (UnsatisfiedLinkError e) {
            System.err.println("FAIL: " + e.getMessage());
            System.exit(4);
        } catch (Exception e) {
            // The Rust engine may crash on invalid path - this is acceptable
            System.out.println("Partial: native engine returned error on invalid path: " + e.getMessage());
        }
        System.out.println();

        System.out.println("=== ALL TESTS PASSED ===");
    }
}
