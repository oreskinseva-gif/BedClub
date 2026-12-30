package com.bedclub.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/**
 * Real backdrop-refracting Liquid Glass renderer for Minecraft 1.8.9.
 *
 * This is a port of the open-source
 * <a href="https://github.com/Jacquesqwq/LiquidGlassShader">Jacquesqwq/LiquidGlassShader</a>
 * implementation (MIT License, Copyright (c) 2026 Jack), written specifically
 * for legacy Minecraft 1.8.9 / OpenGL 1.2 shaders:
 *   - backdrop blur pipeline and shader calls from LiquidGlass.java (v2),
 *   - refraction / fresnel / chromatic dispersion / adaptive tint / film grain
 *     from liquidGlassV2Tinted.frag,
 *   - directional rim glow from liquidGlassV2Clear.frag.
 *
 * The only adaptation is the signed-distance shape: the original superellipse
 * is replaced by a pixel-space rounded-rectangle SDF so every panel keeps the
 * same corner radius at any aspect ratio.
 *
 * The glass samples a blurred copy of the current world framebuffer (FBO ping
 * pong, half resolution) and bends it near the rim, so the panels genuinely
 * refract what is behind them. If shaders or FBOs are unavailable the caller
 * falls back to plain translucent angular panels automatically.
 */
public final class LiquidGlass {
    private static final String VERTEX_SHADER =
            "#version 120\n"
            + "uniform vec2 uQuadCenter;\n"
            + "varying vec2 vMidPointNDC;\n"
            + "varying vec2 vLocalOffsetNDC;\n"
            + "varying vec2 vLocalUV;\n"
            + "void main() {\n"
            + "    vec4 clip = gl_ModelViewProjectionMatrix * gl_Vertex;\n"
            + "    gl_Position = clip;\n"
            + "    vLocalUV = gl_MultiTexCoord0.xy;\n"
            + "    vec4 centerClip = gl_ModelViewProjectionMatrix * vec4(uQuadCenter, 0.0, 1.0);\n"
            + "    vec2 screenUV = (clip.xy / clip.w) * 0.5 + 0.5;\n"
            + "    vec2 centerUV = (centerClip.xy / centerClip.w) * 0.5 + 0.5;\n"
            + "    vMidPointNDC = centerUV * 2.0 - 1.0;\n"
            + "    vLocalOffsetNDC = (screenUV - centerUV) * 2.0;\n"
            + "}\n";

    private static final String BLUR_VERTEX =
            "#version 120\n"
            + "varying vec2 vUV;\n"
            + "void main() {\n"
            + "    gl_Position = gl_Vertex;\n"
            + "    vUV = gl_MultiTexCoord0.xy;\n"
            + "}\n";

    private static final String BLUR_FRAGMENT =
            "#version 120\n"
            + "uniform sampler2D uTextureIn;\n"
            + "uniform vec2 uTexelSize;\n"
            + "uniform vec2 uDirection;\n"
            + "uniform float uRadius;\n"
            + "varying vec2 vUV;\n"
            + "void main() {\n"
            + "    vec4 sum = vec4(0.0);\n"
            + "    float weightSum = 0.0;\n"
            + "    for (int i = -4; i <= 4; i++) {\n"
            + "        float fi = float(i);\n"
            + "        float w = exp(-fi * fi / 8.0);\n"
            + "        vec2 uv = vUV + uDirection * uTexelSize * fi * uRadius;\n"
            + "        sum += texture2D(uTextureIn, clamp(uv, vec2(0.0005), vec2(0.9995))) * w;\n"
            + "        weightSum += w;\n"
            + "    }\n"
            + "    gl_FragColor = sum / weightSum;\n"
            + "}\n";

    /**
     * Adapted from liquidGlassV2Tinted.frag and liquidGlassV2Clear.frag
     * (Jacquesqwq/LiquidGlassShader, MIT). Pixel-space rounded rect SDF.
     */
    private static final String GLASS_FRAGMENT =
            "#version 120\n"
            + "// Adapted from Jacquesqwq/LiquidGlassShader (MIT)\n"
            + "// liquidGlassV2Tinted.frag + liquidGlassV2Clear.frag\n"
            + "uniform sampler2D uBlurTex;\n"
            + "uniform vec2 uQuadSize;\n"
            + "uniform float uRadius;\n"
            + "uniform float uNoise;\n"
            + "uniform float uRefractionPower;\n"
            + "uniform vec3 uTintColor;\n"
            + "uniform float uTintStrength;\n"
            + "uniform float uChromaStrength;\n"
            + "uniform float uDarkness;\n"
            + "uniform float uGlobalAlpha;\n"
            + "uniform float uGlowWeight;\n"
            + "uniform float uGlowBias;\n"
            + "varying vec2 vMidPointNDC;\n"
            + "varying vec2 vLocalOffsetNDC;\n"
            + "varying vec2 vLocalUV;\n"
            + "const float M_E = 2.718281828459045;\n"
            + "float f(float x) {\n"
            + "    return 1.0 - 2.3 * pow(5.2 * M_E, -6.9 * x - 0.7);\n"
            + "}\n"
            + "float sdRoundBox(vec2 p, vec2 b, float r) {\n"
            + "    vec2 q = abs(p) - b + r;\n"
            + "    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;\n"
            + "}\n"
            + "void main() {\n"
            + "    vec2 localUV = vLocalUV;\n"
            + "    vec2 localPx = (localUV - 0.5) * uQuadSize;\n"
            + "    vec2 halfSize = uQuadSize * 0.5;\n"
            + "    float r = min(uRadius, min(halfSize.x, halfSize.y));\n"
            + "    float d = sdRoundBox(localPx, halfSize, r);\n"
            + "    float edge = 1.0 - smoothstep(-0.7, 0.7, d);\n"
            + "    if (edge <= 0.001) discard;\n"
            + "    float dist = clamp(max(-d, 0.0) / max(min(halfSize.x, halfSize.y), 1.0), 0.0, 1.0);\n"
            + "    float fresnel = pow(1.0 - dist, 3.0);\n"
            + "    float refraction = pow(f(dist), uRefractionPower);\n"
            + "    vec2 sampleUV = (vMidPointNDC + vLocalOffsetNDC * refraction) * 0.5 + 0.5;\n"
            + "    sampleUV = clamp(sampleUV, vec2(0.001), vec2(0.999));\n"
            + "    vec2 chromaDir = normalize(vLocalOffsetNDC + vec2(0.00001));\n"
            + "    vec2 chromaOffset = chromaDir * fresnel * uChromaStrength;\n"
            + "    vec4 color = vec4(\n"
            + "        texture2D(uBlurTex, clamp(sampleUV + chromaOffset, vec2(0.001), vec2(0.999))).r,\n"
            + "        texture2D(uBlurTex, sampleUV).g,\n"
            + "        texture2D(uBlurTex, clamp(sampleUV - chromaOffset, vec2(0.001), vec2(0.999))).b,\n"
            + "        1.0\n"
            + "    );\n"
            + "    float micro = sin(gl_FragCoord.x * 0.015 + gl_FragCoord.y * 0.008) * sin(gl_FragCoord.y * 0.012 - gl_FragCoord.x * 0.006);\n"
            + "    color.rgb += micro * uNoise * 0.015;\n"
            + "    float luma = dot(color.rgb, vec3(0.299, 0.587, 0.114));\n"
            + "    float grain = (micro - 0.5) * uNoise * 0.22;\n"
            + "    color.rgb += grain;\n"
            + "    vec3 grayscale = vec3(luma);\n"
            + "    float saturation = mix(0.45, 0.75, luma);\n"
            + "    color.rgb = mix(grayscale, color.rgb, saturation);\n"
            + "    vec3 adaptiveTintColor = mix(uTintColor, vec3(0.08, 0.09, 0.11), uDarkness);\n"
            + "    float adaptiveTint = uTintStrength * (1.0 - luma * 0.5);\n"
            + "    color.rgb = mix(color.rgb, adaptiveTintColor, adaptiveTint);\n"
            + "    float adaptiveFresnel = mix(0.12, 0.06, luma);\n"
            + "    color.rgb += uTintColor * fresnel * adaptiveFresnel;\n"
            + "    color.rgb *= 0.96 + smoothstep(0.0, 1.0, dist) * 0.04;\n"
            + "    color.rgb *= mix(1.08, 0.98, luma) * mix(1.0, 0.82, uDarkness);\n"
            + "    vec2 glowUV = localUV * 2.0 - 1.0;\n"
            + "    float glow = sin(atan(glowUV.y, glowUV.x) - 0.5);\n"
            + "    float glowMask = 1.0 - smoothstep(0.0, 0.06, dist);\n"
            + "    color.rgb *= (glow * uGlowWeight * glowMask + 1.0 + uGlowBias);\n"
            + "    float opticalEdge = pow(edge, 1.35);\n"
            + "    gl_FragColor = vec4(color.rgb, opticalEdge * uGlobalAlpha);\n"
            + "}\n";

    private static final float BLUR_SCALE = 0.5F;
    private static final float BLUR_RADIUS = 2.0F;

    private static final Minecraft mc = Minecraft.getMinecraft();

    private static boolean checked;
    private static boolean supported;
    private static int glassProgram = -1;
    private static int blurProgram = -1;

    private static int fboA = -1;
    private static int fboB = -1;
    private static int texA = -1;
    private static int texB = -1;
    private static int fboW;
    private static int fboH;

    private static long lastBackdropNanos;
    private static boolean backdropValid;

    private LiquidGlass() {
    }

    public static boolean isSupported() {
        ensureInit();
        return supported;
    }

    /**
     * Captures and blurs the current world framebuffer. Call once per frame
     * before drawing glass (ClickGui.drawScreen and the HUD overlay hook).
     */
    public static void updateBackdrop() {
        if (!ensureInit()) {
            return;
        }
        try {
            int sw = mc.displayWidth;
            int sh = mc.displayHeight;
            if (sw <= 0 || sh <= 0 || mc.getFramebuffer() == null) {
                backdropValid = false;
                return;
            }
            int bw = Math.max(1, (int) (sw * BLUR_SCALE));
            int bh = Math.max(1, (int) (sh * BLUR_SCALE));
            if (!ensureFramebuffers(bw, bh)) {
                backdropValid = false;
                return;
            }
            int worldTexture = mc.getFramebuffer().framebufferTexture;
            if (worldTexture <= 0) {
                backdropValid = false;
                return;
            }

            IntBuffer viewport = org.lwjgl.BufferUtils.createIntBuffer(16);
            GL11.glGetInteger(GL11.GL_VIEWPORT, viewport);
            int prevFbo = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
            int prevActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
            boolean prevDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
            boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
            boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
            boolean prevTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
            boolean prevScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);

            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GlStateManager.disableDepth();
            GlStateManager.disableBlend();
            GlStateManager.disableCull();
            GlStateManager.enableTexture2D();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);

            GL20.glUseProgram(blurProgram);
            int uTex = GL20.glGetUniformLocation(blurProgram, "uTextureIn");
            int uTexel = GL20.glGetUniformLocation(blurProgram, "uTexelSize");
            int uDir = GL20.glGetUniformLocation(blurProgram, "uDirection");
            int uRadius = GL20.glGetUniformLocation(blurProgram, "uRadius");
            GL20.glUniform1i(uTex, 0);
            GL20.glUniform2f(uTexel, 1.0F / (float) bw, 1.0F / (float) bh);
            GL20.glUniform1f(uRadius, BLUR_RADIUS);

            // Horizontal pass: world texture -> A.
            drawBlurPass(fboA, bw, bh, worldTexture, uDir, 1.0F, 0.0F);
            // Vertical pass: A -> B.
            drawBlurPass(fboB, bw, bh, texA, uDir, 0.0F, 1.0F);

            GL20.glUseProgram(0);
            GlStateManager.bindTexture(0);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, prevFbo);
            GL11.glViewport(viewport.get(0), viewport.get(1), viewport.get(2), viewport.get(3));
            if (prevDepth) {
                GlStateManager.enableDepth();
            } else {
                GlStateManager.disableDepth();
            }
            if (prevBlend) {
                GlStateManager.enableBlend();
            } else {
                GlStateManager.disableBlend();
            }
            if (prevCull) {
                GlStateManager.enableCull();
            } else {
                GlStateManager.disableCull();
            }
            if (prevTexture) {
                GlStateManager.enableTexture2D();
            } else {
                GlStateManager.disableTexture2D();
            }
            if (prevScissor) {
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
            }
            if (prevActiveTexture != GL13.GL_TEXTURE0) {
                GL13.glActiveTexture(prevActiveTexture);
            }

            lastBackdropNanos = System.nanoTime();
            backdropValid = true;
        } catch (Throwable throwable) {
            supported = false;
            backdropValid = false;
            try {
                GL20.glUseProgram(0);
            } catch (Throwable ignored) {
            }
        }
    }

    private static void drawBlurPass(int targetFbo, int bw, int bh, int sourceTexture,
                                     int uDir, float dirX, float dirY) {
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, targetFbo);
        GL11.glViewport(0, 0, bw, bh);
        GlStateManager.bindTexture(sourceTexture);
        GL20.glUniform2f(uDir, dirX, dirY);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0.0F, 0.0F);
        GL11.glVertex2f(-1.0F, -1.0F);
        GL11.glTexCoord2f(1.0F, 0.0F);
        GL11.glVertex2f(1.0F, -1.0F);
        GL11.glTexCoord2f(1.0F, 1.0F);
        GL11.glVertex2f(1.0F, 1.0F);
        GL11.glTexCoord2f(0.0F, 1.0F);
        GL11.glVertex2f(-1.0F, 1.0F);
        GL11.glEnd();
    }

    /**
     * Draws a liquid glass quad in the current GUI model-view matrix. The quad
     * must be drawn at x,y,width,height in scaled GUI coordinates.
     */
    public static boolean draw(float x, float y, float width, float height, float radius,
                               float opacity, float refractionPower, float noise,
                               float tintR, float tintG, float tintB, float tintStrength,
                               float chromaStrength, float darkness,
                               float glowWeight, float glowBias) {
        if (!ensureInit() || !backdropValid) {
            return false;
        }
        if (width <= 0.0F || height <= 0.0F || opacity <= 0.001F) {
            return false;
        }
        try {
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL20.glUseProgram(glassProgram);
            GlStateManager.bindTexture(texB);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
            GlStateManager.disableDepth();
            GlStateManager.disableLighting();
            GlStateManager.disableCull();
            GlStateManager.enableTexture2D();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

            setUniform2f("uQuadSize", width, height);
            setUniform2f("uQuadCenter", x + width * 0.5F, y + height * 0.5F);
            setUniform1f("uRadius", radius);
            setUniform1f("uNoise", noise);
            setUniform1f("uRefractionPower", refractionPower);
            setUniform3f("uTintColor", tintR, tintG, tintB);
            setUniform1f("uTintStrength", tintStrength);
            setUniform1f("uChromaStrength", chromaStrength);
            setUniform1f("uDarkness", darkness);
            setUniform1f("uGlobalAlpha", opacity);
            setUniform1f("uGlowWeight", glowWeight);
            setUniform1f("uGlowBias", glowBias);
            setUniform1i("uBlurTex", 0);

            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(0.0F, 0.0F);
            GL11.glVertex2f(x, y);
            GL11.glTexCoord2f(1.0F, 0.0F);
            GL11.glVertex2f(x + width, y);
            GL11.glTexCoord2f(1.0F, 1.0F);
            GL11.glVertex2f(x + width, y + height);
            GL11.glTexCoord2f(0.0F, 1.0F);
            GL11.glVertex2f(x, y + height);
            GL11.glEnd();

            GL20.glUseProgram(0);
            GlStateManager.bindTexture(0);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            return true;
        } catch (Throwable throwable) {
            supported = false;
            try {
                GL20.glUseProgram(0);
            } catch (Throwable ignored) {
            }
            return false;
        }
    }

    private static void setUniform1f(String name, float value) {
        GL20.glUniform1f(GL20.glGetUniformLocation(glassProgram, name), value);
    }

    private static void setUniform2f(String name, float a, float b) {
        GL20.glUniform2f(GL20.glGetUniformLocation(glassProgram, name), a, b);
    }

    private static void setUniform3f(String name, float a, float b, float c) {
        GL20.glUniform3f(GL20.glGetUniformLocation(glassProgram, name), a, b, c);
    }

    private static void setUniform1i(String name, int value) {
        GL20.glUniform1i(GL20.glGetUniformLocation(glassProgram, name), value);
    }

    private static synchronized boolean ensureInit() {
        if (checked) {
            return supported;
        }
        checked = true;
        try {
            glassProgram = buildProgram(VERTEX_SHADER, GLASS_FRAGMENT);
            blurProgram = buildProgram(BLUR_VERTEX, BLUR_FRAGMENT);
            supported = glassProgram > 0 && blurProgram > 0;
        } catch (Throwable throwable) {
            supported = false;
            glassProgram = -1;
            blurProgram = -1;
        }
        return supported;
    }

    private static int buildProgram(String vertexSource, String fragmentSource) {
        int vertex = compileShader(GL20.GL_VERTEX_SHADER, vertexSource);
        if (vertex == 0) {
            return -1;
        }
        int fragment = compileShader(GL20.GL_FRAGMENT_SHADER, fragmentSource);
        if (fragment == 0) {
            GL20.glDeleteShader(vertex);
            return -1;
        }
        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vertex);
        GL20.glAttachShader(program, fragment);
        GL20.glLinkProgram(program);
        int linked = GL20.glGetProgrami(program, GL20.GL_LINK_STATUS);
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        if (linked == 0) {
            GL20.glDeleteProgram(program);
            return -1;
        }
        return program;
    }

    private static int compileShader(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
            GL20.glDeleteShader(shader);
            return 0;
        }
        return shader;
    }

    private static boolean ensureFramebuffers(int width, int height) {
        if (fboA != -1 && fboW == width && fboH == height) {
            return true;
        }
        deleteFramebuffers();
        try {
            int[] created = createTarget(width, height);
            if (created == null) {
                return false;
            }
            texA = created[0];
            fboA = created[1];
            int[] second = createTarget(width, height);
            if (second == null) {
                deleteFramebuffers();
                return false;
            }
            texB = second[0];
            fboB = second[1];
            fboW = width;
            fboH = height;
            return true;
        } catch (Throwable throwable) {
            deleteFramebuffers();
            return false;
        }
    }

    private static int[] createTarget(int width, int height) {
        int prevFbo = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        int prevTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        int fbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                GL11.GL_TEXTURE_2D, texture, 0);
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, prevFbo);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTexture);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            GL11.glDeleteTextures(texture);
            GL30.glDeleteFramebuffers(fbo);
            return null;
        }
        return new int[]{texture, fbo};
    }

    private static void deleteFramebuffers() {
        if (texA != -1) {
            GL11.glDeleteTextures(texA);
            texA = -1;
        }
        if (texB != -1) {
            GL11.glDeleteTextures(texB);
            texB = -1;
        }
        if (fboA != -1) {
            GL30.glDeleteFramebuffers(fboA);
            fboA = -1;
        }
        if (fboB != -1) {
            GL30.glDeleteFramebuffers(fboB);
            fboB = -1;
        }
        fboW = 0;
        fboH = 0;
    }
}
