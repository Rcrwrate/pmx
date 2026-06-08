package love.shirokasoke.pmx.render.shader;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;

import org.lwjgl.opengl.ARBFragmentShader;
import org.lwjgl.opengl.ARBShaderObjects;
import org.lwjgl.opengl.ARBVertexShader;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import love.shirokasoke.pmx.PmxMod;

/**
 * MMD Toon 着色器管理器 - CPU 蒙皮版本的自定义着色器。
 * 迁移并适配 1.7.10 OpenGL (使用 ARB shader)。
 */
public class ToonShaderCpu {

    private static ToonShaderCpu instance;

    private int mainProgram = 0;
    private int outlineProgram = 0;
    private boolean initialized = false;

    // Uniform locations for main pass
    private int mainProjMatLoc, mainModelViewLoc;
    private int mainSampler0Loc, mainLightDirLoc, mainLightIntensityLoc;
    private int mainToonLevelsLoc, mainRimLightLoc, mainShadowColorLoc;
    private int mainSpecularLoc, mainAlphaThresholdLoc;

    // Uniform locations for outline pass
    private int outlineProjMatLoc, outlineModelViewLoc;
    private int outlineWidthLoc, outlineColorLoc, outlineAlphaThresholdLoc;

    // Attribute locations
    private int positionLoc, normalLoc, uv0Loc, uv1Loc, uv2Loc;

    public static ToonShaderCpu getInstance() {
        if (instance == null) {
            synchronized (ToonShaderCpu.class) {
                if (instance == null) {
                    instance = new ToonShaderCpu();
                }
            }
        }
        return instance;
    }

    public void initialize() {
        if (initialized) return;

        // Software renderers (llvmpipe, swrast) have bugs with custom shaders
        // mixing fixed-function and programmable pipeline. Skip toon shader.
        String renderer = org.lwjgl.opengl.GL11.glGetString(GL11.GL_RENDERER);
        if (renderer != null && (renderer.contains("llvmpipe") || renderer.contains("softpipe"))) {
            PmxMod.LOG.warn("Software renderer detected ({}), toon shader disabled", renderer);
            return;
        }

        try {
            String vertSource = loadResource("/assets/love.shirokasoke.pmx/shaders/toon_main_body.vert");
            String fragSource = loadResource("/assets/love.shirokasoke.pmx/shaders/toon_main_body.frag");
            String outlineVert = loadResource("/assets/love.shirokasoke.pmx/shaders/toon_outline_body.vert");
            String outlineFrag = loadResource("/assets/love.shirokasoke.pmx/shaders/toon_outline_body.frag");

            int vertShader = compileShader(ARBVertexShader.GL_VERTEX_SHADER_ARB, vertSource);
            int fragShader = compileShader(ARBFragmentShader.GL_FRAGMENT_SHADER_ARB, fragSource);
            mainProgram = createProgram(vertShader, fragShader);

            int oVertShader = compileShader(ARBVertexShader.GL_VERTEX_SHADER_ARB, outlineVert);
            int oFragShader = compileShader(ARBFragmentShader.GL_FRAGMENT_SHADER_ARB, outlineFrag);
            outlineProgram = createProgram(oVertShader, oFragShader);

            // Cache locations
            cacheUniformLocations();

            initialized = true;
            PmxMod.LOG.info("MMD Toon shader initialized successfully");
        } catch (Exception e) {
            PmxMod.LOG.warn("Failed to initialize MMD Toon shader: " + e.getMessage());
            PmxMod.LOG.warn("Falling back to default Minecraft rendering");
        }
    }

    public void destroy() {
        if (mainProgram > 0) GL20.glDeleteProgram(mainProgram);
        if (outlineProgram > 0) GL20.glDeleteProgram(outlineProgram);
        mainProgram = 0;
        outlineProgram = 0;
        initialized = false;
    }

    public void useMainPass() {
        GL20.glUseProgram(mainProgram);
    }

    public void useOutlinePass() {
        GL20.glUseProgram(outlineProgram);
    }

    public void unbind() {
        GL20.glUseProgram(0);
    }

    public boolean isInitialized() {
        return initialized;
    }

    public int getMainProgram() {
        return mainProgram;
    }

    public int getOutlineProgram() {
        return outlineProgram;
    }

    // Uniform setters
    public void setMainUniforms(float lightIntensity, float lightDirX, float lightDirY, float lightDirZ) {
        GL20.glUniform1f(mainLightIntensityLoc, lightIntensity);
        GL20.glUniform3f(mainLightDirLoc, lightDirX, lightDirY, lightDirZ);
        GL20.glUniform1f(mainToonLevelsLoc, 4.0f);
        GL20.glUniform1f(mainRimLightLoc, 0.3f);
        GL20.glUniform3f(mainShadowColorLoc, 0.0f, 0.0f, 0.1f);
        GL20.glUniform1f(mainSpecularLoc, 0.5f);
        GL20.glUniform1f(mainAlphaThresholdLoc, 0.1f);
    }

    public void setOutlineUniforms(float width, float r, float g, float b) {
        GL20.glUniform1f(outlineWidthLoc, width);
        GL20.glUniform3f(outlineColorLoc, r, g, b);
        GL20.glUniform1f(outlineAlphaThresholdLoc, 0.1f);
    }

    // Attribute locations getters
    public int getPositionLoc() {
        return positionLoc;
    }

    public int getNormalLoc() {
        return normalLoc;
    }

    public int getUv0Loc() {
        return uv0Loc;
    }

    public int getUv1Loc() {
        return uv1Loc;
    }

    private void cacheUniformLocations() {
        GL20.glUseProgram(mainProgram);
        mainProjMatLoc = GL20.glGetUniformLocation(mainProgram, "projMat");
        mainModelViewLoc = GL20.glGetUniformLocation(mainProgram, "modelViewMat");
        mainSampler0Loc = GL20.glGetUniformLocation(mainProgram, "sampler0");
        mainLightDirLoc = GL20.glGetUniformLocation(mainProgram, "lightDirection");
        mainLightIntensityLoc = GL20.glGetUniformLocation(mainProgram, "lightIntensity");
        mainToonLevelsLoc = GL20.glGetUniformLocation(mainProgram, "toonLevels");
        mainRimLightLoc = GL20.glGetUniformLocation(mainProgram, "rimLight");
        mainShadowColorLoc = GL20.glGetUniformLocation(mainProgram, "shadowColor");
        mainSpecularLoc = GL20.glGetUniformLocation(mainProgram, "specularIntensity");
        mainAlphaThresholdLoc = GL20.glGetUniformLocation(mainProgram, "alphaThreshold");
        positionLoc = GL20.glGetAttribLocation(mainProgram, "position");
        normalLoc = GL20.glGetAttribLocation(mainProgram, "normal");
        uv0Loc = GL20.glGetAttribLocation(mainProgram, "uv0");
        uv1Loc = GL20.glGetAttribLocation(mainProgram, "uv1");

        GL20.glUseProgram(outlineProgram);
        outlineProjMatLoc = GL20.glGetUniformLocation(outlineProgram, "projMat");
        outlineModelViewLoc = GL20.glGetUniformLocation(outlineProgram, "modelViewMat");
        outlineWidthLoc = GL20.glGetUniformLocation(outlineProgram, "outlineWidth");
        outlineColorLoc = GL20.glGetUniformLocation(outlineProgram, "outlineColor");
        outlineAlphaThresholdLoc = GL20.glGetUniformLocation(outlineProgram, "alphaThreshold");

        GL20.glUseProgram(0);
    }

    private int compileShader(int type, String source) {
        int shader = ARBShaderObjects.glCreateShaderObjectARB(type);
        ARBShaderObjects.glShaderSourceARB(shader, source);
        ARBShaderObjects.glCompileShaderARB(shader);

        if (ARBShaderObjects.glGetObjectParameteriARB(shader, ARBShaderObjects.GL_OBJECT_COMPILE_STATUS_ARB)
            == GL11.GL_FALSE) {
            String log = ARBShaderObjects.glGetInfoLogARB(shader, 1024);
            throw new RuntimeException("Shader compile error: " + log);
        }
        return shader;
    }

    private int createProgram(int vertShader, int fragShader) {
        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vertShader);
        GL20.glAttachShader(program, fragShader);
        GL20.glLinkProgram(program);

        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetProgramInfoLog(program, 1024);
            throw new RuntimeException("Shader link error: " + log);
        }
        return program;
    }

    private String loadResource(String path) {
        StringBuilder sb = new StringBuilder();
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) return "";
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line)
                        .append('\n');
                }
            }
        } catch (Exception e) {
            PmxMod.LOG.warn("Failed to load shader: " + path);
        }
        return sb.toString();
    }
}
