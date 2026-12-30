package com.bedclub.util;

import net.minecraft.client.gui.FontRenderer;

/**
 * Holds the shared ClickGUI fonts.
 *
 * Fonts are taken from the open-source CrossSine client (Urbanist for the
 * BEDCLUB logo and title, SF / SF Semibold for the interface text; SF includes
 * Cyrillic glyphs so Russian labels render correctly). See CREDITS.md.
 */
public final class Fonts {
    private static final String SF = "/assets/bedclub/fonts/SF.ttf";
    private static final String SF_SEMIBOLD = "/assets/bedclub/fonts/SFSemiBold.ttf";
    private static final String URBANIST_BOLD = "/assets/bedclub/fonts/Urbanist-Bold.ttf";
    private static final String URBANIST_SEMIBOLD = "/assets/bedclub/fonts/Urbanist-SemiBold.ttf";

    private static GuiFont small;
    private static GuiFont medium;
    private static GuiFont semibold;
    private static GuiFont big;
    private static GuiFont title;
    private static GuiFont logo;
    private static GuiFont heading;

    private Fonts() {
    }

    public static void init(FontRenderer vanilla) {
        if (medium != null) {
            return;
        }
        small = new GuiFont(SF, 9.5F, vanilla);
        medium = new GuiFont(SF, 12.8F, vanilla);
        semibold = new GuiFont(SF_SEMIBOLD, 14.0F, vanilla);
        big = new GuiFont(SF_SEMIBOLD, 18.0F, vanilla);
        title = new GuiFont(URBANIST_BOLD, 32.0F, vanilla);
        logo = new GuiFont(URBANIST_BOLD, 26.0F, vanilla);
        heading = new GuiFont(URBANIST_SEMIBOLD, 14.5F, vanilla);
    }

    /** Tiny SF font for HUD stat-bar labels (CrossSine SF family). */
    public static GuiFont small() {
        return small;
    }

    public static GuiFont medium() {
        return medium;
    }

    public static GuiFont semibold() {
        return semibold;
    }

    public static GuiFont big() {
        return big;
    }

    /** Clean geometric sans for the main menu title (Urbanist Bold, CrossSine font). */
    public static GuiFont title() {
        return title;
    }

    /** Bold geometric sans for the BC logo in the ClickGUI (Urbanist Bold, CrossSine font). */
    public static GuiFont logo() {
        return logo;
    }

    /** Extra weight used for highlighted headings (Urbanist SemiBold, CrossSine font). */
    public static GuiFont heading() {
        return heading;
    }
}
