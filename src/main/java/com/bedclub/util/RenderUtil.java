package com.bedclub.util;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/**
 * 2D drawing helpers for the ClickGUI and HUD (scaled GUI coordinates).
 *
 * Everything is built from GL_QUADS geometry: rounded rectangles, circles,
 * outlines, arcs, lines and icons. Some OpenGL translators used for Java
 * Minecraft (GL4ES / MobileGlues and certain mobile drivers) corrupt large
 * triangle fans and GL line primitives (GL_LINE_LOOP / GL_LINE_STRIP /
 * glLineWidth can break into missing segments), which showed up as broken
 * white rims on panels. No GL line primitive is used anywhere in this class.
 * Blend stays enabled after drawing because the font renderer expects it.
 */
public final class RenderUtil {
    private static final int GL_MULTISAMPLE = 0x809D;

    private RenderUtil() {
    }

    public static void drawRect(float left, float top, float right, float bottom, int color) {
        begin2D(color);
        drawRawQuad(left, top, right, bottom);
        end2D();
    }

    public static void drawGradientRect(float left, float top, float right, float bottom,
                                        int topColor, int bottomColor) {
        GL11.glEnable(GL_MULTISAMPLE);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GlStateManager.disableCull();
        GlStateManager.disableDepth();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.disableTexture2D();

        GL11.glBegin(GL11.GL_QUADS);
        GL11.glColor4f(red(topColor), green(topColor), blue(topColor), alpha(topColor));
        GL11.glVertex2f(right, top);
        GL11.glVertex2f(left, top);
        GL11.glColor4f(red(bottomColor), green(bottomColor), blue(bottomColor), alpha(bottomColor));
        GL11.glVertex2f(left, bottom);
        GL11.glVertex2f(right, bottom);
        GL11.glEnd();

        // glColor was changed directly, so reset the real GL color and the GlStateManager cache.
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    /** Horizontal gradient: leftColor on the left edge, rightColor on the right edge. */
    public static void drawGradientRectH(float left, float top, float right, float bottom,
                                         int leftColor, int rightColor) {
        GL11.glEnable(GL_MULTISAMPLE);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GlStateManager.disableCull();
        GlStateManager.disableDepth();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.disableTexture2D();

        GL11.glBegin(GL11.GL_QUADS);
        GL11.glColor4f(red(leftColor), green(leftColor), blue(leftColor), alpha(leftColor));
        GL11.glVertex2f(left, bottom);
        GL11.glVertex2f(left, top);
        GL11.glColor4f(red(rightColor), green(rightColor), blue(rightColor), alpha(rightColor));
        GL11.glVertex2f(right, top);
        GL11.glVertex2f(right, bottom);
        GL11.glEnd();

        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    /**
     * Rounded rectangle filled with a vertical top-to-bottom gradient. Built
     * from the same GL_QUADS slices as drawRoundedRect for mobile GL safety.
     */
    public static void drawRoundedGradientRect(float x, float y, float width, float height,
                                               float radius, int topColor, int bottomColor) {
        if (width <= 0.0F || height <= 0.0F) {
            return;
        }
        float r = Math.min(radius, Math.min(width, height) / 2.0F);
        beginState();
        if (r <= 0.01F) {
            GL11.glBegin(GL11.GL_QUADS);
            setRawColor(bottomColor);
            GL11.glVertex2f(x, y + height);
            GL11.glVertex2f(x + width, y + height);
            setRawColor(topColor);
            GL11.glVertex2f(x + width, y);
            GL11.glVertex2f(x, y);
            GL11.glEnd();
            end2D();
            return;
        }

        int steps = Math.max(4, Math.min(12, (int) Math.ceil(r)));
        GL11.glBegin(GL11.GL_QUADS);

        // Top rounded part.
        float previousInset = r;
        float previousY = y;
        for (int i = 1; i <= steps; i++) {
            float t = (float) i / (float) steps;
            float sliceY = y + r * t;
            float inset = cornerInset(r, 1.0F - t);
            addGradientSlice(x, width, previousY, sliceY, previousInset, inset,
                    y, height, topColor, bottomColor);
            previousY = sliceY;
            previousInset = inset;
        }

        // Middle rectangle.
        float middleTop = y + r;
        float middleBottom = y + height - r;
        if (middleBottom > middleTop) {
            int middleTopColor = mixColor(topColor, bottomColor,
                    clamp((middleTop - y) / height, 0.0F, 1.0F));
            int middleBottomColor = mixColor(topColor, bottomColor,
                    clamp((middleBottom - y) / height, 0.0F, 1.0F));
            addGradientQuad(x, width, middleTop, middleBottom, 0.0F, 0.0F,
                    middleTopColor, middleBottomColor);
        }

        // Bottom rounded part.
        previousInset = 0.0F;
        previousY = middleBottom;
        for (int i = 1; i <= steps; i++) {
            float t = (float) i / (float) steps;
            float sliceY = middleBottom + r * t;
            float inset = cornerInset(r, t);
            addGradientSlice(x, width, previousY, sliceY, previousInset, inset,
                    y, height, topColor, bottomColor);
            previousY = sliceY;
            previousInset = inset;
        }
        GL11.glEnd();
        end2D();
    }

    /** Thin horizontal glint that fades from transparent to color and back. */
    public static void drawHorizontalGlint(float x1, float y, float x2, int color,
                                           float thickness) {
        if (x2 <= x1 || thickness <= 0.0F) {
            return;
        }
        int clear = color & 0x00FFFFFF;
        float mid = (x1 + x2) * 0.5F;
        drawGradientRectH(x1, y, mid, y + thickness, clear, color);
        drawGradientRectH(mid, y, x2, y + thickness, color, clear);
    }

    private static void drawVerticalGlint(float x, float y1, float y2, int color, float thickness) {
        if (y2 <= y1 || thickness <= 0.0F) {
            return;
        }
        int clear = color & 0x00FFFFFF;
        float mid = (y1 + y2) * 0.5F;
        drawGradientRect(x, y1, x + thickness, mid, clear, color);
        drawGradientRect(x, mid, x + thickness, y2, color, clear);
    }

    /**
     * Liquid Glass panel (slow orbit light). Uses the backdrop-refracting
     * shader ported from Jacquesqwq/LiquidGlassShader (MIT): blurred world
     * refraction with dispersion, fresnel rim, adaptive neutral tint and rim
     * glow, framed by a crisp quad-built white rim and a pointer-following
     * edge light. Falls back to smooth translucent gradients if the device
     * cannot compile the shaders.
     */
    public static void drawGlassPanel(float x, float y, float width, float height,
                                      float radius, float time, float phase,
                                      float opacity) {
        drawLiquidGlass(x, y, width, height, radius, time, phase, opacity,
                time * 0.45F + phase, 0.55F);
    }

    /** Neutral Liquid Glass for the menu (white rims, no colour accent). */
    public static void drawLiquidGlass(float x, float y, float width, float height,
                                       float radius, float time, float phase,
                                       float opacity, float lightAngle, float hover) {
        drawGlass(x, y, width, height, radius, lightAngle, hover, opacity, false);
    }

    /** Liquid Glass for the Interface HUD (ice-blue tinted, same shader). */
    public static void drawHudGlass(float x, float y, float width, float height,
                                    float radius, float time, float phase,
                                    float opacity, float lightAngle, float hover) {
        drawGlass(x, y, width, height, radius, lightAngle, hover, opacity, true);
    }

    private static void drawGlass(float x, float y, float width, float height,
                                  float radius, float lightAngle, float hover,
                                  float opacity, boolean hud) {
        if (width <= 0.0F || height <= 0.0F || opacity <= 0.001F) {
            return;
        }
        float op = clamp(opacity, 0.0F, 1.0F);
        float hv = clamp(hover, 0.0F, 1.0F);
        float r = Math.min(radius, Math.min(width, height) / 2.0F);

        // Soft neutral drop shadow under the pane.
        if (height > 6.0F) {
            drawRoundedRect(x + 1.0F, y + 4.0F, width - 2.0F, height, r + 1.0F,
                    withAlpha(0x3C04060A, op));
        }

        boolean liquidAvailable = LiquidGlass.isSupported();
        // Translucent pane underneath: keeps text readable and is the complete
        // fallback look when the shader path is unavailable.
        int baseTop = hud ? 0x7A101A26 : Theme.GLASS_TOP;
        int baseBottom = hud ? 0x96101824 : Theme.GLASS_BOTTOM;
        float baseMul = liquidAvailable ? (hud ? 0.80F : 0.92F) : 1.0F;
        drawRoundedGradientRect(x, y, width, height, r,
                withAlpha(baseTop, op * baseMul), withAlpha(baseBottom, op * baseMul));

        boolean rendered = false;
        if (liquidAvailable) {
            float tintR;
            float tintG;
            float tintB;
            float tintStrength;
            float darkness;
            float chroma;
            float refraction;
            float glow;
            if (hud) {
                tintR = 0.56F;
                tintG = 0.83F;
                tintB = 1.0F;
                tintStrength = 0.20F;
                darkness = 0.42F;
                chroma = 0.0028F;
                refraction = 0.95F;
                glow = 0.32F;
            } else {
                tintR = 0.80F;
                tintG = 0.84F;
                tintB = 0.90F;
                tintStrength = 0.10F;
                darkness = 0.44F;
                chroma = 0.0014F;
                refraction = 0.85F;
                glow = 0.28F;
            }
            rendered = LiquidGlass.draw(x, y, width, height, r, op * (hud ? 0.82F : 0.78F),
                    refraction, 0.03F, tintR, tintG, tintB, tintStrength, chroma,
                    darkness, glow, 0.03F);
        }

        // Smooth top gloss (and bottom frost in fallback mode).
        if (height > 12.0F && width > 8.0F) {
            float sheenH = Math.min(height * (rendered ? 0.34F : 0.42F), 42.0F);
            if (sheenH > 1.0F) {
                drawRoundedGradientRect(x + 1.2F, y + 1.2F, width - 2.4F, sheenH,
                        Math.max(0.5F, r - 1.2F),
                        withAlpha(rendered ? 0x22FFFFFF : 0x36FFFFFF, op * (0.70F + 0.30F * hv)),
                        withAlpha(0x00FFFFFF, op));
            }
            if (!rendered) {
                float frostH = Math.min(height * 0.24F, 24.0F);
                if (frostH > 1.0F) {
                    drawRoundedGradientRect(x + 1.2F, y + height - frostH - 1.2F,
                            width - 2.4F, frostH, Math.max(0.5F, r - 1.2F),
                            withAlpha(0x00FFFFFF, op), withAlpha(0x14FFFFFF, op));
                }
            }
        }

        // Crisp quad-built glass rim (never GL lines, so it can't break apart).
        if (width > 6.0F && height > 6.0F) {
            int rimColor = hud ? 0xDCEAF6FF : Theme.GLASS_BORDER;
            drawRoundedOutline(x + 0.55F, y + 0.55F, width - 1.1F, height - 1.1F,
                    Math.max(0.5F, r - 0.55F),
                    withAlpha(rimColor, op * (0.82F + 0.18F * hv)), 1.2F);
            if (width > 18.0F && height > 14.0F) {
                drawRoundedOutline(x + 2.1F, y + 2.1F, width - 4.2F, height - 4.2F,
                        Math.max(0.5F, r - 2.1F), withAlpha(0x2EFFFFFF, op), 0.8F);
            }
        }

        // Pointer-following edge light and opposite inner glow.
        if (width > 14.0F && height > 10.0F) {
            drawEdgeLight(x, y, width, height, r, lightAngle, hv, op);
        }
    }

    /**
     * Clean chrome-edge lighting: a bright glint along each straight edge
     * facing the light, small rounded caps near the lit corners and a softer
     * glow on the opposite inner rim. Quad gradients and fills only.
     */
    private static void drawEdgeLight(float x, float y, float width, float height,
                                      float r, float lightAngle, float hover, float op) {
        float gain = (0.35F + 0.65F * hover) * 0.85F;
        float top = facingWeight(0.0F, lightAngle);
        float right = facingWeight(90.0F, lightAngle);
        float bottom = facingWeight(180.0F, lightAngle);
        float left = facingWeight(270.0F, lightAngle);
        float inset = Math.min(r * 0.8F, width * 0.25F);

        if (top > 0.03F) {
            drawHorizontalGlint(x + inset, y + 1.2F, x + width - inset,
                    withAlpha(0xF2FFFFFF, op * top * gain), 1.2F);
        }
        if (bottom > 0.03F) {
            drawHorizontalGlint(x + inset, y + height - 2.2F, x + width - inset,
                    withAlpha(0xD8FFFFFF, op * bottom * gain), 1.1F);
        }
        if (right > 0.03F && height > 24.0F) {
            drawVerticalGlint(x + width - 2.2F, y + inset, y + height - inset,
                    withAlpha(0xE0FFFFFF, op * right * gain), 1.2F);
        }
        if (left > 0.03F && height > 24.0F) {
            drawVerticalGlint(x + 1.2F, y + inset, y + height - inset,
                    withAlpha(0xE0FFFFFF, op * left * gain), 1.2F);
        }

        float backTop = facingWeight(180.0F, lightAngle);
        float backRight = facingWeight(270.0F, lightAngle);
        float backBottom = facingWeight(0.0F, lightAngle);
        float backLeft = facingWeight(90.0F, lightAngle);
        float backGain = 0.45F + 0.35F * hover;
        if (backTop > 0.05F) {
            drawHorizontalGlint(x + inset, y + 3.0F, x + width - inset,
                    withAlpha(0x48FFFFFF, op * backTop * backGain), 2.0F);
        }
        if (backBottom > 0.05F) {
            drawHorizontalGlint(x + inset, y + height - 4.8F, x + width - inset,
                    withAlpha(0x48FFFFFF, op * backBottom * backGain), 2.0F);
        }
        if (backRight > 0.05F && height > 26.0F) {
            drawVerticalGlint(x + width - 4.6F, y + inset, y + height - inset,
                    withAlpha(0x48FFFFFF, op * backRight * backGain), 2.0F);
        }
        if (backLeft > 0.05F && height > 26.0F) {
            drawVerticalGlint(x + 2.6F, y + inset, y + height - inset,
                    withAlpha(0x48FFFFFF, op * backLeft * backGain), 2.0F);
        }

        if (r >= 3.0F) {
            float cornerGain = 0.25F + 0.75F * hover;
            float hh = 1.5F;
            float hw = Math.min(r * 1.35F, width * 0.28F);
            float hOffset = Math.min(r * 0.55F, width * 0.28F);
            if (top > 0.10F) {
                float a = op * top * top * cornerGain;
                drawRoundedRect(x + hOffset, y - 0.4F, hw, hh, hh / 2.0F,
                        withAlpha(0xFFFFFFFF, a * 0.75F));
                drawRoundedRect(x + width - hOffset - hw, y - 0.4F, hw, hh, hh / 2.0F,
                        withAlpha(0xFFFFFFFF, a * 0.75F));
            }
            if (bottom > 0.10F) {
                float a = op * bottom * bottom * cornerGain;
                drawRoundedRect(x + hOffset, y + height - hh + 0.4F, hw, hh, hh / 2.0F,
                        withAlpha(0xFFFFFFFF, a * 0.75F));
                drawRoundedRect(x + width - hOffset - hw, y + height - hh + 0.4F, hw, hh,
                        hh / 2.0F, withAlpha(0xFFFFFFFF, a * 0.75F));
            }
            if (height > 26.0F) {
                float ww = 1.5F;
                float vh = Math.min(r * 1.35F, height * 0.28F);
                float vOffset = Math.min(r * 0.55F, height * 0.28F);
                if (left > 0.10F) {
                    float a = op * left * left * cornerGain;
                    drawRoundedRect(x - 0.4F, y + vOffset, ww, vh, ww / 2.0F,
                            withAlpha(0xFFFFFFFF, a * 0.75F));
                    drawRoundedRect(x - 0.4F, y + height - vOffset - vh, ww, vh, ww / 2.0F,
                            withAlpha(0xFFFFFFFF, a * 0.75F));
                }
                if (right > 0.10F) {
                    float a = op * right * right * cornerGain;
                    drawRoundedRect(x + width - ww + 0.4F, y + vOffset, ww, vh, ww / 2.0F,
                            withAlpha(0xFFFFFFFF, a * 0.75F));
                    drawRoundedRect(x + width - ww + 0.4F, y + height - vOffset - vh, ww, vh,
                            ww / 2.0F, withAlpha(0xFFFFFFFF, a * 0.75F));
                }
            }
        }
    }

    private static float facingWeight(float directionDegrees, float lightAngleRadians) {
        double diff = Math.toRadians(directionDegrees) - lightAngleRadians;
        float c = (float) Math.cos(diff);
        return c <= 0.0F ? 0.0F : c;
    }

    /** Filled axis-aligned ellipse built from GL_QUADS slices. */
    public static void drawEllipse(float centerX, float centerY, float radiusX, float radiusY, int color) {
        if (radiusX <= 0.0F || radiusY <= 0.0F) {
            return;
        }
        begin2D(color);
        int steps = Math.max(8, Math.min(56, (int) Math.ceil(radiusY * 1.2F)));
        GL11.glBegin(GL11.GL_QUADS);
        float previousY = centerY - radiusY;
        float previousHalf = 0.0F;
        for (int i = 1; i <= steps; i++) {
            float t = (float) i / (float) steps;
            float sliceY = centerY - radiusY + 2.0F * radiusY * t;
            float dy = (sliceY - centerY) / radiusY;
            float inside = 1.0F - dy * dy;
            float half = inside <= 0.0F ? 0.0F : radiusX * (float) Math.sqrt(inside);
            GL11.glVertex2f(centerX - previousHalf, previousY);
            GL11.glVertex2f(centerX + previousHalf, previousY);
            GL11.glVertex2f(centerX + half, sliceY);
            GL11.glVertex2f(centerX - half, sliceY);
            previousY = sliceY;
            previousHalf = half;
        }
        GL11.glEnd();
        end2D();
    }

    public static void drawRoundedRect(float x, float y, float width, float height,
                                       float radius, int color) {
        if (width <= 0.0F || height <= 0.0F) {
            return;
        }

        float r = Math.min(radius, Math.min(width, height) / 2.0F);
        begin2D(color);

        if (r <= 0.01F) {
            drawRawQuad(x, y, x + width, y + height);
            end2D();
            return;
        }

        int steps = Math.max(4, Math.min(10, (int) Math.ceil(r)));
        GL11.glBegin(GL11.GL_QUADS);

        // Top rounded part: inset shrinks from r at the very top to 0 at y + r.
        float previousInset = r;
        float previousY = y;
        for (int i = 1; i <= steps; i++) {
            float t = (float) i / (float) steps;
            float sliceY = y + r * t;
            float inset = cornerInset(r, 1.0F - t);
            addSliceQuad(x, width, previousY, sliceY, previousInset, inset);
            previousY = sliceY;
            previousInset = inset;
        }

        // Middle rectangle.
        float middleTop = y + r;
        float middleBottom = y + height - r;
        if (middleBottom > middleTop) {
            addQuad(x, middleTop, x + width, middleTop,
                    x + width, middleBottom, x, middleBottom);
        }

        // Bottom rounded part: inset grows from 0 to r.
        previousInset = 0.0F;
        previousY = middleBottom;
        for (int i = 1; i <= steps; i++) {
            float t = (float) i / (float) steps;
            float sliceY = middleBottom + r * t;
            float inset = cornerInset(r, t);
            addSliceQuad(x, width, previousY, sliceY, previousInset, inset);
            previousY = sliceY;
            previousInset = inset;
        }

        GL11.glEnd();
        end2D();
    }

    /**
     * Rounded-rect corner inset for a slice at normalized offset t (0 = corner
     * circle center side, 1 = outer edge).
     */
    private static float cornerInset(float radius, float t) {
        float clamped = t < 0.0F ? 0.0F : (t > 1.0F ? 1.0F : t);
        float dy = radius * clamped;
        float inside = radius * radius - dy * dy;
        if (inside < 0.0F) {
            inside = 0.0F;
        }
        return radius - (float) Math.sqrt(inside);
    }

    private static void addSliceQuad(float x, float width, float topY, float bottomY,
                                     float topInset, float bottomInset) {
        if (bottomY <= topY) {
            return;
        }
        float topLeft = x + topInset;
        float topRight = x + width - topInset;
        float bottomLeft = x + bottomInset;
        float bottomRight = x + width - bottomInset;
        if (topRight < topLeft) {
            float middle = (topLeft + topRight) * 0.5F;
            topLeft = middle;
            topRight = middle;
        }
        if (bottomRight < bottomLeft) {
            float middle = (bottomLeft + bottomRight) * 0.5F;
            bottomLeft = middle;
            bottomRight = middle;
        }
        // Same winding order as drawRawQuad.
        GL11.glVertex2f(bottomLeft, bottomY);
        GL11.glVertex2f(bottomRight, bottomY);
        GL11.glVertex2f(topRight, topY);
        GL11.glVertex2f(topLeft, topY);
    }

    private static void addQuad(float x1, float y1, float x2, float y2,
                                float x3, float y3, float x4, float y4) {
        GL11.glVertex2f(x1, y1);
        GL11.glVertex2f(x2, y2);
        GL11.glVertex2f(x3, y3);
        GL11.glVertex2f(x4, y4);
    }

    public static void drawCircle(float centerX, float centerY, float radius, int color) {
        if (radius <= 0.0F) {
            return;
        }
        begin2D(color);
        int steps = Math.max(6, Math.min(16, (int) Math.ceil(radius * 2.0F)));
        GL11.glBegin(GL11.GL_QUADS);
        float previousY = centerY - radius;
        float previousHalf = 0.0F;
        for (int i = 1; i <= steps; i++) {
            float t = (float) i / (float) steps;
            float sliceY = centerY - radius + 2.0F * radius * t;
            float dy = sliceY - centerY;
            float inside = radius * radius - dy * dy;
            float half = inside <= 0.0F ? 0.0F : (float) Math.sqrt(inside);
            GL11.glVertex2f(centerX - previousHalf, previousY);
            GL11.glVertex2f(centerX + previousHalf, previousY);
            GL11.glVertex2f(centerX + half, sliceY);
            GL11.glVertex2f(centerX - half, sliceY);
            previousY = sliceY;
            previousHalf = half;
        }
        GL11.glEnd();
        end2D();
    }

    /**
     * Emits a closed or open ring of quads along a sampled path: each sample
     * carries a point and an outward normal, offset by {@code outer} outward
     * and {@code inner} inward.
     */
    private static final class QuadRing {
        final float outer;
        final float inner;
        boolean has;
        float firstX;
        float firstY;
        float firstNx;
        float firstNy;
        float prevX;
        float prevY;
        float prevNx;
        float prevNy;

        QuadRing(float outer, float inner) {
            this.outer = outer;
            this.inner = inner;
        }

        void add(float x, float y, float nx, float ny) {
            if (!has) {
                has = true;
                firstX = prevX = x;
                firstY = prevY = y;
                firstNx = prevNx = nx;
                firstNy = prevNy = ny;
                return;
            }
            emit(prevX, prevY, prevNx, prevNy, x, y, nx, ny);
            prevX = x;
            prevY = y;
            prevNx = nx;
            prevNy = ny;
        }

        void finish(boolean closed) {
            if (has && closed) {
                emit(prevX, prevY, prevNx, prevNy, firstX, firstY, firstNx, firstNy);
            }
        }

        private void emit(float ax, float ay, float anx, float any,
                          float bx, float by, float bnx, float bny) {
            GL11.glVertex2f(ax + anx * outer, ay + any * outer);
            GL11.glVertex2f(bx + bnx * outer, by + bny * outer);
            GL11.glVertex2f(bx + bnx * inner, by + bny * inner);
            GL11.glVertex2f(ax + anx * inner, ay + any * inner);
        }
    }

    /** Quad-built circle outline (ring of quads, no GL_LINE_LOOP). */
    public static void drawCircleOutline(float centerX, float centerY, float radius, int color, float width) {
        if (radius <= 0.0F || width <= 0.0F) {
            return;
        }
        int segments = Math.max(16, Math.min(48, (int) Math.ceil(radius * 3.0F)));
        begin2D(color);
        GL11.glBegin(GL11.GL_QUADS);
        QuadRing ring = new QuadRing(width * 0.5F, -width * 0.5F);
        for (int i = 0; i < segments; i++) {
            double angle = Math.PI * 2.0D * i / segments;
            float nx = (float) Math.cos(angle);
            float ny = (float) Math.sin(angle);
            ring.add(centerX + nx * radius, centerY + ny * radius, nx, ny);
        }
        ring.finish(true);
        GL11.glEnd();
        end2D();
    }

    /** Draws a circular arc (angles in degrees, 0 = right, 90 = down, -90 = up). */
    public static void drawArc(float centerX, float centerY, float radius,
                               float startDegrees, float endDegrees, int color, float width) {
        if (radius <= 0.0F || width <= 0.0F) {
            return;
        }
        int segments = Math.max(4, (int) Math.ceil(Math.abs(endDegrees - startDegrees) / 8.0F));
        begin2D(color);
        GL11.glBegin(GL11.GL_QUADS);
        QuadRing ring = new QuadRing(width * 0.5F, -width * 0.5F);
        for (int i = 0; i <= segments; i++) {
            double angle = Math.toRadians(startDegrees + (endDegrees - startDegrees) * i / segments);
            float nx = (float) Math.cos(angle);
            float ny = (float) Math.sin(angle);
            ring.add(centerX + nx * radius, centerY + ny * radius, nx, ny);
        }
        ring.finish(false);
        GL11.glEnd();
        end2D();
    }

    /** Draws connected line segments through the given x,y pairs (quad strips). */
    public static void drawPath(float[] points, int color, float width) {
        if (points == null || points.length < 4) {
            return;
        }
        for (int i = 0; i + 3 < points.length; i += 2) {
            drawLine(points[i], points[i + 1], points[i + 2], points[i + 3], color, width);
        }
        for (int i = 2; i + 2 < points.length - 1; i += 2) {
            drawCircle(points[i], points[i + 1], width * 0.48F, color);
        }
    }

    /** Draws a straight line as a thin rotated quad (no GL_LINES). */
    public static void drawLine(float x1, float y1, float x2, float y2, int color, float width) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length <= 0.0001F || width <= 0.0F) {
            return;
        }
        float half = width * 0.5F;
        float nx = -dy / length * half;
        float ny = dx / length * half;
        begin2D(color);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(x1 + nx, y1 + ny);
        GL11.glVertex2f(x2 + nx, y2 + ny);
        GL11.glVertex2f(x2 - nx, y2 - ny);
        GL11.glVertex2f(x1 - nx, y1 - ny);
        GL11.glEnd();
        end2D();
    }

    public static void drawChevron(float centerX, float centerY, boolean down, int color) {
        float halfWidth = 3.2F;
        float halfHeight = 1.9F;
        float direction = down ? 1.0F : -1.0F;
        drawLine(centerX - halfWidth, centerY - halfHeight * direction,
                centerX, centerY + halfHeight * direction, color, 1.5F);
        drawLine(centerX, centerY + halfHeight * direction,
                centerX + halfWidth, centerY - halfHeight * direction, color, 1.5F);
    }

    /** Draws a rounded rectangle outline as a closed ring of GL_QUADS. */
    public static void drawRoundedOutline(float x, float y, float width, float height,
                                          float radius, int color, float lineWidth) {
        if (width <= 0.0F || height <= 0.0F || lineWidth <= 0.0F) {
            return;
        }
        float r = Math.min(radius, Math.min(width, height) / 2.0F);
        float half = lineWidth * 0.5F;
        begin2D(color);
        GL11.glBegin(GL11.GL_QUADS);
        if (r <= 0.01F) {
            // Four non-overlapping strips: no corner double-blending.
            float t = Math.max(0.5F, lineWidth);
            addQuad(x, y, x + width, y, x + width, y + t, x, y + t);
            addQuad(x, y + height - t, x + width, y + height - t,
                    x + width, y + height, x, y + height);
            addQuad(x, y + t, x + t, y + t, x + t, y + height - t, x, y + height - t);
            addQuad(x + width - t, y + t, x + width, y + t,
                    x + width, y + height - t, x + width - t, y + height - t);
        } else {
            int arcSegs = Math.max(3, Math.min(10, (int) Math.ceil(r * 0.9F)));
            QuadRing ring = new QuadRing(half, -half);
            // Top edge.
            ring.add(x + r, y, 0.0F, -1.0F);
            ring.add(x + width - r, y, 0.0F, -1.0F);
            // Top-right corner.
            addRingArc(ring, x + width - r, y + r, r, -90.0D, 0.0D, arcSegs, arcSegs);
            // Right edge.
            ring.add(x + width, y + r, 1.0F, 0.0F);
            ring.add(x + width, y + height - r, 1.0F, 0.0F);
            // Bottom-right corner.
            addRingArc(ring, x + width - r, y + height - r, r, 0.0D, 90.0D, arcSegs, arcSegs);
            // Bottom edge.
            ring.add(x + width - r, y + height, 0.0F, 1.0F);
            ring.add(x + r, y + height, 0.0F, 1.0F);
            // Bottom-left corner.
            addRingArc(ring, x + r, y + height - r, r, 90.0D, 180.0D, arcSegs, arcSegs);
            // Left edge.
            ring.add(x, y + height - r, -1.0F, 0.0F);
            ring.add(x, y + r, -1.0F, 0.0F);
            // Top-left corner (skip the duplicate first point).
            addRingArc(ring, x + r, y + r, r, 180.0D, 270.0D, arcSegs, arcSegs - 1);
            ring.finish(true);
        }
        GL11.glEnd();
        end2D();
    }

    private static void addRingArc(QuadRing ring, float cx, float cy, float r,
                                   double startDegrees, double endDegrees,
                                   int segments, int count) {
        for (int i = 1; i <= count; i++) {
            double angle = Math.toRadians(startDegrees
                    + (endDegrees - startDegrees) * i / (double) segments);
            float nx = (float) Math.cos(angle);
            float ny = (float) Math.sin(angle);
            ring.add(cx + nx * r, cy + ny * r, nx, ny);
        }
    }

    public static int withAlpha(int color, float multiplier) {
        float a = alpha(color) * clamp(multiplier, 0.0F, 1.0F);
        return ((int) (a * 255.0F + 0.5F) << 24) | (color & 0x00FFFFFF);
    }

    public static int mixColor(int from, int to, float t) {
        float k = clamp(t, 0.0F, 1.0F);
        int a = (int) (((from >>> 24) & 255) + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * k + 0.5F);
        int r = (int) (((from >>> 16) & 255) + (((to >>> 16) & 255) - ((from >>> 16) & 255)) * k + 0.5F);
        int g = (int) (((from >>> 8) & 255) + (((to >>> 8) & 255) - ((from >>> 8) & 255)) * k + 0.5F);
        int b = (int) ((from & 255) + ((to & 255) - (from & 255)) * k + 0.5F);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static float clamp(float value, float min, float max) {
        return value < min ? min : (value > max ? max : value);
    }

    private static void addGradientSlice(float x, float width, float topY, float bottomY,
                                         float topInset, float bottomInset,
                                         float gradY, float gradH,
                                         int topColor, int bottomColor) {
        if (bottomY <= topY) {
            return;
        }
        float topLeft = x + topInset;
        float topRight = x + width - topInset;
        float bottomLeft = x + bottomInset;
        float bottomRight = x + width - bottomInset;
        if (topRight < topLeft) {
            float middle = (topLeft + topRight) * 0.5F;
            topLeft = middle;
            topRight = middle;
        }
        if (bottomRight < bottomLeft) {
            float middle = (bottomLeft + bottomRight) * 0.5F;
            bottomLeft = middle;
            bottomRight = middle;
        }
        int colTop = mixColor(topColor, bottomColor,
                clamp((topY - gradY) / gradH, 0.0F, 1.0F));
        int colBottom = mixColor(topColor, bottomColor,
                clamp((bottomY - gradY) / gradH, 0.0F, 1.0F));
        setRawColor(colBottom);
        GL11.glVertex2f(bottomLeft, bottomY);
        GL11.glVertex2f(bottomRight, bottomY);
        setRawColor(colTop);
        GL11.glVertex2f(topRight, topY);
        GL11.glVertex2f(topLeft, topY);
    }

    private static void addGradientQuad(float x, float width, float topY, float bottomY,
                                        float topInset, float bottomInset,
                                        int topColor, int bottomColor) {
        if (bottomY <= topY) {
            return;
        }
        float topLeft = x + topInset;
        float topRight = x + width - topInset;
        float bottomLeft = x + bottomInset;
        float bottomRight = x + width - bottomInset;
        setRawColor(bottomColor);
        GL11.glVertex2f(bottomLeft, bottomY);
        GL11.glVertex2f(bottomRight, bottomY);
        setRawColor(topColor);
        GL11.glVertex2f(topRight, topY);
        GL11.glVertex2f(topLeft, topY);
    }

    private static void beginState() {
        GL11.glEnable(GL_MULTISAMPLE);
        // GUI must never be back-face culled: Minecraft can leave culling enabled
        // after world rendering, which hides 2D geometry.
        GL11.glDisable(GL11.GL_CULL_FACE);
        GlStateManager.disableCull();
        GlStateManager.disableDepth();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.disableTexture2D();
    }

    private static void setRawColor(int color) {
        GL11.glColor4f(red(color), green(color), blue(color), alpha(color));
    }

    private static void begin2D(int color) {
        beginState();
        GL11.glColor4f(red(color), green(color), blue(color), alpha(color));
        GlStateManager.color(red(color), green(color), blue(color), alpha(color));
    }

    private static void end2D() {
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    private static void drawRawQuad(float left, float top, float right, float bottom) {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(left, bottom);
        GL11.glVertex2f(right, bottom);
        GL11.glVertex2f(right, top);
        GL11.glVertex2f(left, top);
        GL11.glEnd();
    }

    private static float red(int color) {
        return (float) (color >> 16 & 255) / 255.0F;
    }

    private static float green(int color) {
        return (float) (color >> 8 & 255) / 255.0F;
    }

    private static float blue(int color) {
        return (float) (color & 255) / 255.0F;
    }

    private static float alpha(int color) {
        return (float) (color >> 24 & 255) / 255.0F;
    }
}
