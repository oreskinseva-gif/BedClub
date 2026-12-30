package com.bedclub.util;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Arrays;

/**
 * Rasterizes printable ASCII, Cyrillic and a few punctuation glyphs of a
 * TrueType font into one alpha atlas.
 * Only referenced from a try/catch block so a JVM without AWT can fall back to
 * the vanilla font renderer without failing to load the rest of the client.
 */
final class AwtGlyphAtlas {
    static final int RASTER_SIZE = 36;
    private static final int ATLAS_WIDTH = 512;
    private static final int PADDING = 2;
    static final char[] CHARS = buildChars();

    static final class Glyph {
        int x;
        int y;
        int w;
        int h;
        float advance;
    }

    static final class Atlas {
        BufferedImage image;
        Glyph[] glyphs;
        int[] glyphIndex;
        int height;
    }

    private static char[] buildChars() {
        StringBuilder builder = new StringBuilder();
        for (char ch = 32; ch <= 126; ch++) {
            builder.append(ch);
        }
        // Cyrillic А-я plus Ё/ё.
        for (char ch = 1040; ch <= 1103; ch++) {
            builder.append(ch);
        }
        builder.append('\u0401').append('\u0451');
        // « » — – … •
        builder.append('\u00ab').append('\u00bb');
        builder.append('\u2014').append('\u2013').append('\u2026').append('\u2022');
        char[] result = new char[builder.length()];
        builder.getChars(0, builder.length(), result, 0);
        return result;
    }

    private AwtGlyphAtlas() {
    }

    static Atlas build(InputStream stream) throws Exception {
        Font base = Font.createFont(Font.TRUETYPE_FONT, stream);
        Font font = base.deriveFont(Font.PLAIN, (float) RASTER_SIZE);

        BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D probe = scratch.createGraphics();
        applyHints(probe);
        probe.setFont(font);
        FontMetrics metrics = probe.getFontMetrics();
        int ascent = metrics.getAscent();
        int lineHeight = metrics.getAscent() + metrics.getDescent() + metrics.getLeading();
        probe.dispose();
        scratch.flush();

        int count = CHARS.length;
        Glyph[] glyphs = new Glyph[count];
        int x = PADDING;
        int y = PADDING;
        int rowHeight = 0;

        for (int i = 0; i < count; i++) {
            char ch = CHARS[i];
            int advance = metrics.charWidth(ch);
            int w = Math.max(1, advance + PADDING);
            if (x + w + PADDING > ATLAS_WIDTH) {
                x = PADDING;
                y += rowHeight + PADDING;
                rowHeight = 0;
            }
            Glyph glyph = new Glyph();
            glyph.x = x;
            glyph.y = y;
            glyph.w = w;
            glyph.h = lineHeight;
            glyph.advance = advance;
            glyphs[i] = glyph;
            x += w + PADDING;
            rowHeight = Math.max(rowHeight, lineHeight);
        }

        int usedHeight = y + rowHeight + PADDING;
        int atlasHeight = nextPowerOfTwo(usedHeight);
        BufferedImage atlasImage = new BufferedImage(ATLAS_WIDTH, atlasHeight, BufferedImage.TYPE_INT_ARGB);
        Graphics2D atlasGraphics = atlasImage.createGraphics();

        for (int i = 0; i < count; i++) {
            char ch = CHARS[i];
            Glyph glyph = glyphs[i];
            BufferedImage glyphImage = new BufferedImage(glyph.w, glyph.h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D glyphGraphics = glyphImage.createGraphics();
            applyHints(glyphGraphics);
            glyphGraphics.setFont(font);
            glyphGraphics.setColor(Color.WHITE);
            glyphGraphics.drawString(String.valueOf(ch), 0, ascent);
            glyphGraphics.dispose();
            // Store pure white RGB with coverage in alpha; this avoids dark fringes
            // when the texture is filtered and modulated in OpenGL.
            for (int py = 0; py < glyph.h; py++) {
                for (int px = 0; px < glyph.w; px++) {
                    int alpha = (glyphImage.getRGB(px, py) >>> 24) & 255;
                    glyphImage.setRGB(px, py, alpha == 0 ? 0 : (alpha << 24) | 0x00FFFFFF);
                }
            }
            atlasGraphics.drawImage(glyphImage, glyph.x, glyph.y, null);
            glyphImage.flush();
        }
        atlasGraphics.dispose();

        Atlas atlas = new Atlas();
        atlas.image = atlasImage;
        atlas.glyphs = glyphs;
        atlas.glyphIndex = new int[65536];
        Arrays.fill(atlas.glyphIndex, -1);
        for (int i = 0; i < CHARS.length; i++) {
            atlas.glyphIndex[CHARS[i]] = i;
        }
        atlas.height = lineHeight;
        return atlas;
    }

    private static void applyHints(Graphics2D graphics) {
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
                RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING,
                RenderingHints.VALUE_RENDER_QUALITY);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
    }

    private static int nextPowerOfTwo(int value) {
        int result = 1;
        while (result < value) {
            result <<= 1;
        }
        return result;
    }
}
