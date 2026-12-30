package com.bedclub.util;

/**
 * BedClub colour palette. The menu uses clear, neutral Liquid Glass surfaces
 * (smoke-grey translucent glass, white specular highlights and white text)
 * with no coloured accent; the ice-blue accent is reserved for the Interface
 * HUD, and the ESP/BedESP/TNT widgets stay white/neutral with red warnings.
 */
public final class Theme {
    /** Ice-blue accent, used by the Interface HUD. */
    public static final int ACCENT = 0xFF8FD4FF;
    public static final int ACCENT_BRIGHT = 0xFFB8E4FF;
    public static final int ACCENT_SOFT = 0xFFD6F0FF;
    public static final int ACCENT_DARK = 0xFF4E9CD6;
    public static final int ACCENT_DEEP = 0xFF1C4A70;

    public static final int BG_DARKEST = 0xFF08090B;
    public static final int BG_DARK = 0xFF0D0F12;
    public static final int BG_PANEL = 0xFF15181C;
    public static final int BG_CARD = 0xFF1D2126;
    public static final int BG_CARD_HOVER = 0xFF282D33;
    public static final int BG_BORDER = 0xFF3A4048;
    public static final int LINE = 0xFF2C3138;

    public static final int TEXT = 0xFFFFFFFF;
    public static final int TEXT_SOFT = 0xFFE6EAEE;
    public static final int TEXT_MUTED = 0xFFA9B1BA;

    // Clear neutral Liquid Glass surfaces (ARGB), no colour tint.
    public static final int GLASS_TOP = 0x8A2A2E34;
    public static final int GLASS_BOTTOM = 0xA60E1014;
    public static final int GLASS_BORDER = 0xCCFFFFFF;
    public static final int GLASS_FIELD = 0xB81C1F24;
    public static final int GLASS_FIELD_FOCUS = 0xD6282C33;
    public static final int GLASS_CHIP = 0x66262A30;
    public static final int GLASS_CHIP_HOVER = 0x99424850;
    public static final int GLASS_INLINE = 0x5A0C0E11;

    private Theme() {
    }

    public static int alpha(int rgb, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }
}
