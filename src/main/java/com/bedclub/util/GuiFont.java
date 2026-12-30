package com.bedclub.util;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.opengl.GL11;

import java.io.InputStream;

/**
 * Small TrueType text renderer for the ClickGUI.
 *
 * Glyphs are rasterized once with Java2D antialiasing into a texture atlas and
 * then drawn with linear filtering, which gives smooth text at any GUI scale.
 * If AWT or the bundled font is unavailable, everything falls back to the
 * vanilla FontRenderer automatically.
 */
public final class GuiFont {
    private static final Logger LOGGER = LogManager.getLogger("BedClub");

    private final FontRenderer fallback;
    private final boolean custom;
    private final AwtGlyphAtlas.Glyph[] glyphs;
    private final int[] glyphIndex;
    private final float scale;
    private final float height;
    private final int textureId;
    private final int atlasWidth;
    private final int atlasHeight;

    GuiFont(String resourcePath, float targetSize, FontRenderer fallback) {
        this.fallback = fallback;

        AwtGlyphAtlas.Glyph[] loadedGlyphs = null;
        int[] loadedGlyphIndex = null;
        float loadedScale = 0.0F;
        float loadedHeight = fallback.FONT_HEIGHT;
        int loadedTexture = -1;
        int loadedWidth = 0;
        int loadedHeightPx = 0;
        boolean loadedCustom = false;

        InputStream stream = null;
        try {
            stream = GuiFont.class.getResourceAsStream(resourcePath);
            if (stream == null) {
                throw new IllegalStateException("Missing font resource " + resourcePath);
            }
            AwtGlyphAtlas.Atlas atlas = AwtGlyphAtlas.build(stream);
            float pixelScale = targetSize / (float) AwtGlyphAtlas.RASTER_SIZE;
            int texture = TextureUtil.glGenTextures();
            TextureUtil.uploadTextureImageAllocate(texture, atlas.image, true, true);

            loadedGlyphs = atlas.glyphs;
            loadedGlyphIndex = atlas.glyphIndex;
            loadedScale = pixelScale;
            loadedHeight = atlas.height * pixelScale;
            loadedTexture = texture;
            loadedWidth = atlas.image.getWidth();
            loadedHeightPx = atlas.image.getHeight();
            loadedCustom = true;
        } catch (Throwable throwable) {
            LOGGER.warn("[BedClub] Custom font {} unavailable, using vanilla font: {}",
                    resourcePath, throwable.toString());
        } finally {
            if (stream != null) {
                try {
                    stream.close();
                } catch (Exception ignored) {
                }
            }
        }

        this.custom = loadedCustom;
        this.glyphs = loadedGlyphs;
        this.glyphIndex = loadedGlyphIndex;
        this.scale = loadedScale;
        this.height = loadedHeight;
        this.textureId = loadedTexture;
        this.atlasWidth = loadedWidth;
        this.atlasHeight = loadedHeightPx;
    }

    public float getHeight() {
        return custom ? height : (float) fallback.FONT_HEIGHT;
    }

    public float getStringWidth(String text) {
        if (text == null || text.isEmpty()) {
            return 0.0F;
        }
        if (!supports(text)) {
            return (float) fallback.getStringWidth(text);
        }
        float width = 0.0F;
        for (int i = 0; i < text.length(); i++) {
            width += glyphFor(text.charAt(i)).advance * scale;
        }
        return width;
    }

    /**
     * Draws text with the given top-left position. The color is ARGB; the alpha
     * channel is respected.
     */
    public float drawString(String text, float x, float y, int color) {
        if (text == null || text.isEmpty()) {
            return 0.0F;
        }
        if (!supports(text)) {
            int rgb = color & 0xFFFFFF;
            if (((color >>> 24) & 255) == 0) {
                return (float) fallback.getStringWidth(text);
            }
            fallback.drawString(text, x, y, rgb, false);
            return (float) fallback.getStringWidth(text);
        }

        float alpha = (float) ((color >>> 24) & 255) / 255.0F;
        if (alpha <= 0.0F) {
            return getStringWidth(text);
        }
        float red = (float) ((color >>> 16) & 255) / 255.0F;
        float green = (float) ((color >>> 8) & 255) / 255.0F;
        float blue = (float) (color & 255) / 255.0F;

        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        GL11.glDisable(GL11.GL_CULL_FACE);
        GlStateManager.bindTexture(textureId);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
        GlStateManager.color(red, green, blue, alpha);

        float pen = x;
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < text.length(); i++) {
            AwtGlyphAtlas.Glyph glyph = glyphFor(text.charAt(i));
            if (glyph.w > 0 && glyph.h > 0) {
                float x0 = pen;
                float x1 = pen + (float) glyph.w * scale;
                float y0 = y;
                float y1 = y + (float) glyph.h * scale;
                float u0 = (float) glyph.x / (float) atlasWidth;
                float u1 = (float) (glyph.x + glyph.w) / (float) atlasWidth;
                float v0 = (float) glyph.y / (float) atlasHeight;
                float v1 = (float) (glyph.y + glyph.h) / (float) atlasHeight;

                GL11.glTexCoord2f(u0, v0);
                GL11.glVertex2f(x0, y0);
                GL11.glTexCoord2f(u0, v1);
                GL11.glVertex2f(x0, y1);
                GL11.glTexCoord2f(u1, v1);
                GL11.glVertex2f(x1, y1);
                GL11.glTexCoord2f(u1, v0);
                GL11.glVertex2f(x1, y0);
            }
            pen += glyph.advance * scale;
        }
        GL11.glEnd();

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        return pen - x;
    }

    public String trimToWidth(String text, float maxWidth) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        if (getStringWidth(text) <= maxWidth) {
            return text;
        }
        String dots = "...";
        if (getStringWidth(dots) > maxWidth) {
            return "";
        }
        int end = text.length();
        while (end > 0 && getStringWidth(text.substring(0, end) + dots) > maxWidth) {
            end--;
        }
        return text.substring(0, end) + dots;
    }

    private boolean supports(String text) {
        if (!custom || glyphIndex == null) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch >= glyphIndex.length || glyphIndex[ch] < 0) {
                return false;
            }
        }
        return true;
    }

    private AwtGlyphAtlas.Glyph glyphFor(char ch) {
        int index = ch < glyphIndex.length ? glyphIndex[ch] : -1;
        return index >= 0 ? glyphs[index] : null;
    }
}
