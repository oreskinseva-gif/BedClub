package com.bedclub.gui;

import com.bedclub.BedClub;
import com.bedclub.module.Category;
import com.bedclub.module.Module;
import com.bedclub.module.ModuleManager;
import com.bedclub.module.setting.BoolSetting;
import com.bedclub.module.setting.ModeSetting;
import com.bedclub.module.setting.NumberSetting;
import com.bedclub.module.setting.Setting;
import com.bedclub.util.ConfigManager;
import com.bedclub.util.Fonts;
import com.bedclub.util.GuiFont;
import com.bedclub.util.RenderUtil;
import com.bedclub.util.Theme;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * BedClub ClickGUI — a real Liquid Glass overlay: rounded, translucent
 * smoke-grey columns that blur and refract the live world backdrop through
 * the Jacquesqwq/LiquidGlassShader port, with quad-built white specular rims,
 * glossy sheens, pointer-following edge light and white text (no coloured
 * accent). Animations are spring-driven with overshoot. Columns
 * (Combat, Render, Configs) sit side by side at the top-center of the
 * screen and are tall from the start, leaving empty glass space for more
 * modules and settings. Module rows expand inline to show their settings,
 * the search bar sits below and a small info button sits in the bottom-right.
 */
public class ClickGui extends GuiScreen {
    // ── Palette (neutral glass + white text, no colour accent) ─────────────
    private static final int ACCENT = 0xFFFFFFFF;
    private static final int ACCENT_BRIGHT = 0xFFFFFFFF;
    private static final int ACCENT_SOFT = 0xFFE9EDF1;
    private static final int TEXT = Theme.TEXT;
    private static final int TEXT_SOFT = Theme.TEXT_SOFT;
    private static final int TEXT_MUTED = Theme.TEXT_MUTED;

    private static final int CHIP_BG = Theme.GLASS_CHIP;
    private static final int CHIP_HOVER = Theme.GLASS_CHIP_HOVER;
    private static final int ERROR_COLOR = 0xFFFF7088;

    // ── Layout constants ───────────────────────────────────────────────────
    private static final int COL_COMBAT = 0;
    private static final int COL_RENDER = 1;
    private static final int COL_CONFIGS = 2;
    private static final int COLUMN_COUNT = 3;

    private static final int KIND_BOOL = 0;
    private static final int KIND_NUMBER = 1;
    private static final int KIND_MODE = 2;
    private static final int KIND_OTHER = 3;

    private static final int HEADER_H = 28;
    private static final int ROW_H = 26;
    private static final int SEARCH_H = 26;
    private static final int CHIP_H = 19;
    private static final int CONFIG_ROW_H = 26;
    private static final int CONFIG_INPUT_H = 22;
    private static final int BOOL_SW_W = 26;
    private static final int BOOL_SW_H = 14;
    private static final int MAX_SEARCH_LEN = 24;
    private static final int MAX_CONFIG_NAME_LEN = 20;

    // ── State ──────────────────────────────────────────────────────────────
    private final Column[] columns = new Column[COLUMN_COUNT];
    private final List<Row> rows = new ArrayList<Row>();
    private final List<SettingRow> settingRows = new ArrayList<SettingRow>();
    private final List<ChipRow> chipRows = new ArrayList<ChipRow>();
    private final List<ConfigRow> configRows = new ArrayList<ConfigRow>();

    private static final String KEY_SEARCH = "ui.search";
    private static final String KEY_SEARCH_FOCUS = "ui.searchFocus";
    private static final String KEY_CONFIG_INPUT = "ui.configInput";
    private static final String KEY_INFO = "ui.info";
    private static final String KEY_ABOUT = "ui.about";
    private static final String KEY_GLASS_SEARCH = "glass.search";
    private static final String KEY_GLASS_INFO = "glass.info";
    private static final String KEY_GLASS_ABOUT = "glass.about";

    private final Map<Object, Float> hoverAnim = new HashMap<Object, Float>();
    private final Map<Object, Float> springVel = new HashMap<Object, Float>();
    private final Map<Object, Float> lightAngle = new HashMap<Object, Float>();
    private final Map<Object, Float> lightHover = new HashMap<Object, Float>();
    private final Map<Object, Float> toggleAnim = new HashMap<Object, Float>();
    private final Map<Object, Float> expandAnim = new HashMap<Object, Float>();
    private final Map<Object, Float> sliderAnim = new HashMap<Object, Float>();
    private final Map<Object, Float> chipAnim = new HashMap<Object, Float>();
    private final Map<Object, Float> toggleVel = new HashMap<Object, Float>();
    private final Map<Object, Float> expandVel = new HashMap<Object, Float>();
    private final Map<Object, Float> sliderVel = new HashMap<Object, Float>();
    private final Map<Object, Float> chipVel = new HashMap<Object, Float>();
    private final Map<Object, Float> aboutVel = new HashMap<Object, Float>();
    private final Set<Module> expanded = new HashSet<Module>();

    private long lastFrameNanos;
    private float openElapsed;
    private float openOffset;
    private final float[] columnOpenExtra = new float[COLUMN_COUNT];
    private float searchOpenExtra;
    private float aboutAnim;

    private float dragOffsetX;
    private float dragOffsetY;
    private int dragMode; // 0 none, 1 window, 2 number slider
    private float dragStartMouseX;
    private float dragStartMouseY;
    private float dragStartOffsetX;
    private float dragStartOffsetY;
    private Setting draggedNumber;

    private float blockX;
    private float blockY;
    private float colsH;
    private float colW;
    private float colGap;
    private float totalW;

    private int mouseX;
    private int mouseY;

    private boolean searchFocused;
    private String searchQuery = "";
    private long searchCursorStart;
    private float searchX;
    private float searchY;
    private float searchW;
    private float searchH;

    private float infoBtnX;
    private float infoBtnY;
    private float infoBtnSize;

    private boolean configInputFocused;
    private String configInput = "";
    private String configError = "";
    private long configCursorStart;

    private boolean aboutOpen;
    private float aboutX;
    private float aboutY;
    private float aboutW;
    private float aboutH;
    private float aboutCloseX;
    private float aboutCloseY;
    private float aboutCloseS;

    private static final class Column {
        final int kind;
        final String title;
        final Category category;
        float x;
        float y;
        float w;
        float h;
        float bodyX;
        float bodyY;
        float bodyW;
        float bodyH;
        float contentHeight;
        float scroll;
        float scrollTarget;
        float scrollVel;
        float minScroll;
        float glassAngle;
        float glassHover;

        Column(int kind, String title, Category category) {
            this.kind = kind;
            this.title = title;
            this.category = category;
        }
    }

    private static final class Row {
        Module module;
        Column column;
        float x;
        float y;
        float w;
        float h;
        float chevronX;
        boolean hasSettings;
        boolean expanded;
        float expand;
        float inlineH;
    }

    private static final class SettingRow {
        Module module;
        Column column;
        Setting setting;
        int kind;
        float x;
        float y;
        float w;
        float h;
        float clipBottom;
        float controlX;
        float controlY;
        float controlW;
        float controlH;
    }

    private static final class ChipRow {
        SettingRow parent;
        ModeSetting mode;
        String value;
        float x;
        float y;
        float w;
        float h;
    }

    private static final class ConfigRow {
        ConfigManager.ConfigEntry entry;
        float x;
        float y;
        float w;
        float h;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Lifecycle
    // ══════════════════════════════════════════════════════════════════════

    @Override
    public void initGui() {
        Fonts.init(mc.fontRendererObj);
        ensureColumns();
        lastFrameNanos = System.nanoTime();
        openElapsed = 0.0F;
        openOffset = 0.0F;
        searchOpenExtra = 0.0F;
        aboutAnim = 0.0F;
        for (int i = 0; i < COLUMN_COUNT; i++) {
            columnOpenExtra[i] = 0.0F;
        }
        dragOffsetX = 0.0F;
        dragOffsetY = 0.0F;
        dragMode = 0;
        draggedNumber = null;
        searchFocused = false;
        searchQuery = "";
        configInputFocused = false;
        configInput = "";
        configError = "";
        aboutOpen = false;
        expanded.clear();
        hoverAnim.clear();
        springVel.clear();
        toggleAnim.clear();
        expandAnim.clear();
        sliderAnim.clear();
        chipAnim.clear();
        toggleVel.clear();
        expandVel.clear();
        sliderVel.clear();
        chipVel.clear();
        aboutVel.clear();
        lightAngle.clear();
        lightHover.clear();
        for (Column col : columns) {
            col.scroll = 0.0F;
            col.scrollTarget = 0.0F;
            col.scrollVel = 0.0F;
            col.minScroll = 0.0F;
            col.glassAngle = (float) col.kind * 1.37F;
            col.glassHover = 0.0F;
            lightAngle.put(col, Float.valueOf(col.glassAngle));
            lightHover.put(col, Float.valueOf(0.0F));
        }
        buildLayout();
    }

    @Override
    public void onGuiClosed() {
        draggedNumber = null;
        dragMode = 0;
        searchFocused = false;
        configInputFocused = false;
        aboutOpen = false;
        // Flush any pending changes as soon as the menu closes.
        ConfigManager.save();
        super.onGuiClosed();
    }

    public boolean isTyping() {
        return searchFocused || configInputFocused;
    }

    private void ensureColumns() {
        if (columns[COL_COMBAT] == null) {
            columns[COL_COMBAT] = new Column(COL_COMBAT, "Combat", Category.COMBAT);
            columns[COL_RENDER] = new Column(COL_RENDER, "Render", Category.RENDER);
            columns[COL_CONFIGS] = new Column(COL_CONFIGS, "Configs", null);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.nanoTime();
        float dt = (float) (now - lastFrameNanos) / 1_000_000_000.0F;
        lastFrameNanos = now;
        dt = Math.max(0.001F, Math.min(0.05F, dt));

        updateOpenAnimation(dt);
        com.bedclub.util.LiquidGlass.updateBackdrop();

        this.mouseX = mouseX;
        this.mouseY = mouseY;

        ensureColumns();
        for (Module module : ModuleManager.getModules()) {
            boolean open = module.hasSettings() && expanded.contains(module);
            stepSpring(expandAnim, expandVel, module, open ? 1.0F : 0.0F, 230.0F, 18.0F, dt);
        }
        for (Column col : columns) {
            updateScrollSpring(col, dt);
        }
        buildLayout();
        updateAnimations(dt);
        drawWindow(mouseX, mouseY);
        if (aboutOpen || aboutAnim > 0.002F) {
            drawAbout(mouseX, mouseY);
        }
    }

    private void updateOpenAnimation(float dt) {
        openElapsed = Math.min(openElapsed + dt, 3.0F);
        // New motion: the window rises from below with a soft overshoot and
        // each column cascades up with its own springy back-out; the search
        // bar drops in from above afterwards.
        float globalEase = easeOutBack(clamp01(openElapsed / 0.36F), 1.35F);
        openOffset = (1.0F - globalEase) * 22.0F;
        for (int k = 0; k < COLUMN_COUNT; k++) {
            float p = clamp01((openElapsed - 0.05F * (float) k) / 0.44F);
            columnOpenExtra[k] = (1.0F - easeOutBack(p, 1.15F)) * 30.0F;
        }
        float searchP = clamp01((openElapsed - 0.14F) / 0.42F);
        searchOpenExtra = -(1.0F - easeOutBack(searchP, 1.65F)) * 16.0F;
    }

    private static void updateScrollSpring(Column col, float dt) {
        float stiffness = 150.0F;
        float damping = 23.0F;
        float accel = (col.scrollTarget - col.scroll) * stiffness - col.scrollVel * damping;
        col.scrollVel += accel * dt;
        col.scroll += col.scrollVel * dt;
        if (col.scroll > 0.0F) {
            col.scroll = 0.0F;
            if (col.scrollVel > 0.0F) {
                col.scrollVel = 0.0F;
            }
        } else if (col.scroll < col.minScroll) {
            col.scroll = col.minScroll;
            if (col.scrollVel < 0.0F) {
                col.scrollVel = 0.0F;
            }
        }
        if (Math.abs(col.scrollTarget - col.scroll) < 0.02F && Math.abs(col.scrollVel) < 0.15F) {
            col.scroll = col.scrollTarget;
            col.scrollVel = 0.0F;
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Layout
    // ══════════════════════════════════════════════════════════════════════

    private void buildLayout() {
        ensureColumns();
        GuiFont medium = Fonts.medium();
        GuiFont semibold = Fonts.semibold();

        colGap = width < 360 ? 6.0F : 8.0F;
        float margin = 5.0F;
        float maxW = Math.max(150.0F, (float) width - margin * 2.0F);
        colW = (maxW - colGap * (float) (COLUMN_COUNT - 1)) / (float) COLUMN_COUNT;
        if (colW > 176.0F) {
            colW = 176.0F;
        }
        if (colW < 78.0F) {
            colW = 78.0F;
        }
        totalW = colW * (float) COLUMN_COUNT + colGap * (float) (COLUMN_COUNT - 1);

        // Dry-run pass: measure each column's natural height.
        float maxContent = 0.0F;
        for (Column col : columns) {
            col.x = 0.0F;
            col.y = 0.0F;
            col.w = colW;
            col.h = 0.0F;
            col.bodyX = 1.0F;
            col.bodyY = (float) HEADER_H;
            col.bodyW = colW - 2.0F;
            col.bodyH = 0.0F;
            float content = fillColumn(col, 0.0F, false);
            col.contentHeight = content;
            if (content > maxContent) {
                maxContent = content;
            }
        }

        // Columns are anchored at the top-center of the screen, with enough room
        // below them for the search bar. They are always tall (filling all the
        // available vertical space) so empty glass space stays ready for future
        // modules and settings; content taller than that scrolls inside.
        float topMargin = Math.max(10.0F, Math.min(20.0F, (float) height * 0.04F));
        float maxAvailH = Math.max(90.0F, (float) height - topMargin - 7.0F
                - (float) SEARCH_H - 10.0F);
        colsH = Math.max(maxAvailH, 90.0F);

        float centerX = ((float) width - totalW) / 2.0F;
        float topY = topMargin + dragOffsetY;
        float rawX = centerX + dragOffsetX;
        float rawY = topY;

        float minX = -(totalW - 80.0F);
        float maxX = (float) width - 80.0F;
        if (minX > maxX) {
            float mid = (minX + maxX) / 2.0F;
            minX = mid;
            maxX = mid;
        }
        float clampedX = RenderUtil.clamp(rawX, minX, maxX);
        dragOffsetX += clampedX - rawX;
        rawX = clampedX;

        float minY = 0.0F;
        float maxY = Math.max(0.0F, (float) height - 28.0F);
        float clampedY = RenderUtil.clamp(rawY, minY, maxY);
        dragOffsetY += clampedY - rawY;
        rawY = clampedY;

        blockX = rawX;
        blockY = rawY + openOffset;

        rows.clear();
        settingRows.clear();
        chipRows.clear();
        configRows.clear();

        for (Column col : columns) {
            col.x = blockX + (float) col.kind * (colW + colGap);
            col.y = blockY + columnOpenExtra[col.kind];
            col.w = colW;
            col.h = colsH;
            col.bodyX = col.x + 2.0F;
            col.bodyY = col.y + (float) HEADER_H;
            col.bodyW = col.w - 4.0F;
            col.bodyH = col.h - (float) HEADER_H - 4.0F;
            if (col.kind == COL_CONFIGS) {
                float avail = configListBottom(col) - configListTop(col);
                float content = (float) ConfigManager.listConfigs().size() * (float) CONFIG_ROW_H;
                col.minScroll = Math.min(0.0F, avail - content);
            } else {
                col.minScroll = Math.min(0.0F, col.bodyH - col.contentHeight);
            }
            col.scrollTarget = RenderUtil.clamp(col.scrollTarget, col.minScroll, 0.0F);
            if (col.scroll > 0.0F) {
                col.scroll = 0.0F;
                if (col.scrollVel > 0.0F) {
                    col.scrollVel = 0.0F;
                }
            } else if (col.scroll < col.minScroll) {
                col.scroll = col.minScroll;
                if (col.scrollVel < 0.0F) {
                    col.scrollVel = 0.0F;
                }
            }
            col.contentHeight = fillColumn(col, col.scroll, true);
        }

        searchW = Math.min(300.0F, Math.max(150.0F, totalW * 0.72F));
        searchH = (float) SEARCH_H;
        searchX = RenderUtil.clamp(blockX + (totalW - searchW) / 2.0F,
                4.0F, Math.max(4.0F, (float) width - searchW - 4.0F));
        searchY = Math.min(blockY + colsH + 7.0F + searchOpenExtra,
                (float) height - searchH - 5.0F);
        if (searchY < 2.0F) {
            searchY = 2.0F;
        }

        infoBtnSize = 24.0F;
        infoBtnX = (float) width - infoBtnSize - 8.0F;
        infoBtnY = (float) height - infoBtnSize - 8.0F;
    }

    private float configInputY(Column col) {
        return col.y + col.h - (float) CONFIG_INPUT_H - 7.0F;
    }

    private float configListTop(Column col) {
        return col.y + (float) HEADER_H + 20.0F;
    }

    private float configListBottom(Column col) {
        return configInputY(col) - (configError.isEmpty() ? 7.0F : 20.0F);
    }

    private String normalizedQuery() {
        return searchQuery == null ? "" : searchQuery.trim().toLowerCase(Locale.ROOT);
    }

    private List<Module> listedModules(Category category, String query) {
        List<Module> result = new ArrayList<Module>();
        for (Module module : ModuleManager.getModulesByCategory(category)) {
            if (query.isEmpty() || matchesQuery(module, query)) {
                result.add(module);
            }
        }
        return result;
    }

    private boolean matchesQuery(Module module, String query) {
        if (query.isEmpty()) {
            return true;
        }
        if (containsIgnoreCase(module.getName(), query)
                || containsIgnoreCase(module.getDescription(), query)
                || containsIgnoreCase(module.getCategory().getDisplayName(), query)) {
            return true;
        }
        for (Setting setting : module.getSettings()) {
            if (containsIgnoreCase(setting.getName(), query)
                    || containsIgnoreCase(setting.displayValue(), query)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsIgnoreCase(String text, String query) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(query);
    }

    /** Builds rows/settings for one column and returns its natural content height. */
    private float fillColumn(Column col, float scroll, boolean collect) {
        if (col.kind == COL_CONFIGS) {
            return fillConfigsColumn(col, scroll, collect);
        }
        float x = col.x + 7.0F;
        float w = col.w - 14.0F;
        float y = col.bodyY + 4.0F + scroll;
        String query = normalizedQuery();
        List<Module> modules = listedModules(col.category, query);
        for (Module module : modules) {
            boolean hasSettings = module.hasSettings();
            float expand = hasSettings ? clamp01(anim(expandAnim, module)) : 0.0F;
            boolean active = hasSettings && (expanded.contains(module) || expand > 0.001F);
            Row row = new Row();
            row.module = module;
            row.column = col;
            row.x = x;
            row.y = y;
            row.w = w;
            row.h = (float) ROW_H;
            row.chevronX = x + w - 10.0F;
            row.hasSettings = hasSettings;
            row.expanded = active;
            row.expand = expand;
            float rowBottom = y + (float) ROW_H;
            if (active) {
                int settingStart = settingRows.size();
                float fullInline = fillInlineSettings(col, module, x, w, rowBottom, collect);
                row.inlineH = fullInline * row.expand;
                if (collect) {
                    float clipBottom = rowBottom + row.inlineH - 1.5F;
                    for (int i = settingStart; i < settingRows.size(); i++) {
                        settingRows.get(i).clipBottom = clipBottom;
                    }
                }
            } else {
                row.inlineH = 0.0F;
            }
            if (collect) {
                rows.add(row);
            }
            y = rowBottom + row.inlineH + 2.0F;
        }
        return (y - scroll - col.bodyY) + 5.0F;
    }

    private float fillInlineSettings(Column col, Module module, float x, float w,
                                     float yStart, boolean collect) {
        float innerX = x + 6.0F;
        float innerW = Math.max(20.0F, w - 12.0F);
        float curY = yStart + 6.0F;
        for (Setting setting : module.getSettings()) {
            SettingRow row = new SettingRow();
            row.module = module;
            row.column = col;
            row.setting = setting;
            row.x = innerX;
            row.w = innerW;
            if (setting instanceof BoolSetting) {
                row.kind = KIND_BOOL;
                row.y = curY;
                row.h = 21.0F;
                row.controlW = (float) BOOL_SW_W;
                row.controlH = (float) BOOL_SW_H;
                row.controlX = innerX + innerW - (float) BOOL_SW_W;
                row.controlY = curY + (row.h - (float) BOOL_SW_H) / 2.0F;
                if (collect) {
                    settingRows.add(row);
                }
                curY += row.h + 2.0F;
            } else if (setting instanceof NumberSetting) {
                row.kind = KIND_NUMBER;
                row.y = curY;
                row.h = 36.0F;
                row.controlX = innerX;
                row.controlW = innerW;
                row.controlY = curY + 21.0F;
                row.controlH = 10.0F;
                if (collect) {
                    settingRows.add(row);
                }
                curY += row.h + 3.0F;
            } else if (setting instanceof ModeSetting) {
                ModeSetting mode = (ModeSetting) setting;
                row.kind = KIND_MODE;
                row.y = curY;
                float chipTop = curY + 17.0F;
                float chipsBottom = layoutChips(row, mode, innerX, chipTop, innerW, collect);
                row.h = chipsBottom - curY;
                row.controlX = innerX;
                row.controlY = chipTop;
                row.controlW = innerW;
                row.controlH = chipsBottom - chipTop;
                if (collect) {
                    settingRows.add(row);
                }
                curY = chipsBottom + 5.0F;
            } else {
                row.kind = KIND_OTHER;
                row.y = curY;
                row.h = 16.0F;
                if (collect) {
                    settingRows.add(row);
                }
                curY += row.h + 2.0F;
            }
        }
        return (curY + 4.0F) - yStart;
    }

    private float layoutChips(SettingRow parent, ModeSetting mode, float startX, float top,
                              float maxW, boolean collect) {
        GuiFont medium = Fonts.medium();
        String[] modes = mode.getModes();
        float lineX = 0.0F;
        float y = top;
        for (String m : modes) {
            float cw = Math.min(maxW, Math.max(28.0F, medium.getStringWidth(m) + 12.0F));
            if (lineX > 0.0F && lineX + 4.0F + cw > maxW) {
                lineX = 0.0F;
                y += (float) CHIP_H + 4.0F;
            }
            if (collect) {
                ChipRow chip = new ChipRow();
                chip.parent = parent;
                chip.mode = mode;
                chip.value = m;
                chip.x = startX + lineX;
                chip.y = y;
                chip.w = cw;
                chip.h = (float) CHIP_H;
                chipRows.add(chip);
            }
            lineX += cw + 4.0F;
        }
        return y + (float) CHIP_H;
    }

    private float fillConfigsColumn(Column col, float scroll, boolean collect) {
        List<ConfigManager.ConfigEntry> entries = ConfigManager.listConfigs();
        if (collect) {
            float x = col.x + 7.0F;
            float w = col.w - 14.0F;
            float listTop = configListTop(col);
            float y = listTop + scroll;
            for (ConfigManager.ConfigEntry entry : entries) {
                ConfigRow row = new ConfigRow();
                row.entry = entry;
                row.x = x;
                row.y = y;
                row.w = w;
                row.h = (float) CONFIG_ROW_H - 2.0F;
                configRows.add(row);
                y += (float) CONFIG_ROW_H;
            }
        }
        return (float) HEADER_H + 20.0F + entries.size() * (float) CONFIG_ROW_H
                + (configError.isEmpty() ? 7.0F : 20.0F)
                + (float) CONFIG_INPUT_H + 7.0F;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Drawing
    // ══════════════════════════════════════════════════════════════════════

    private void drawWindow(int mouseX, int mouseY) {
        float time = (System.currentTimeMillis() % 3600000L) / 1000.0F;
        float pulse = 0.5F + 0.5F * (float) Math.sin(time * 0.65D);

        // Soft white halo behind the glass columns.
        int haloAlpha = 0x16 + (int) (pulse * 0x14);
        RenderUtil.drawRoundedRect(blockX - 6.0F, blockY - 6.0F, totalW + 12.0F, colsH + 16.0F,
                20.0F, (haloAlpha << 24) | (ACCENT & 0xFFFFFF));

        for (Column col : columns) {
            drawColumn(col, mouseX, mouseY, time);
        }
        drawSearchBar(mouseX, mouseY, time);
        drawInfoButton(mouseX, mouseY, time);
    }

    private void drawColumn(Column col, int mouseX, int mouseY, float time) {
        GuiFont medium = Fonts.medium();
        GuiFont semibold = Fonts.semibold();
        float x = col.x;
        float y = col.y;
        float w = col.w;
        float h = col.h;
        float rad = 11.0F;

        RenderUtil.drawLiquidGlass(x, y, w, h, rad, time,
                (float) col.kind * 1.63F + 0.4F, 1.0F, col.glassAngle, col.glassHover);

        // Header: small icon + centered title.
        float cy = y + (float) HEADER_H / 2.0F;
        drawHeaderIcon(col, x + 13.0F, cy);
        String title = semibold.trimToWidth(col.title, w - 30.0F);
        float titleAreaX = x + 22.0F;
        float titleAreaW = w - 28.0F;
        semibold.drawString(title,
                titleAreaX + (titleAreaW - semibold.getStringWidth(title)) / 2.0F,
                cy - semibold.getHeight() / 2.0F + 0.5F, TEXT);
        RenderUtil.drawHorizontalGlint(x + 9.0F, y + (float) HEADER_H - 1.0F,
                x + w - 9.0F, 0x66FFFFFF, 1.0F);

        if (col.kind == COL_CONFIGS) {
            medium.drawString(medium.trimToWidth("Active: " + ConfigManager.getActiveConfigName(),
                    w - 16.0F), x + 8.0F, y + (float) HEADER_H + 6.0F, TEXT_MUTED);
            float listTop = configListTop(col);
            float listBottom = configListBottom(col);
            if (listBottom > listTop + 1.0F) {
                enableScissor(x + 2.0F, listTop, x + w - 2.0F, listBottom);
                drawConfigRows(col, mouseX, mouseY, medium);
                disableScissor();
            }
            drawScrollbar(col);
            if (!configError.isEmpty()) {
                medium.drawString(medium.trimToWidth(configError, w - 16.0F),
                        x + 8.0F, configInputY(col) - 16.0F, ERROR_COLOR);
            }
            drawConfigInput(col, mouseX, mouseY, medium);
            return;
        }

        float bodyLeft = x + 2.0F;
        float bodyTop = col.bodyY;
        float bodyRight = x + w - 2.0F;
        float bodyBottom = y + h - 4.0F;
        enableScissor(bodyLeft, bodyTop, bodyRight, bodyBottom);
        boolean any = false;
        for (Row row : rows) {
            if (row.column != col) {
                continue;
            }
            any = true;
            drawRow(row, mouseX, mouseY, medium);
            if (row.expanded && row.inlineH > 0.5F) {
                float clipBottom = Math.min(bodyBottom, row.y + row.h + row.inlineH - 1.5F);
                if (clipBottom > bodyTop) {
                    enableScissor(bodyLeft, bodyTop, bodyRight, clipBottom);
                    for (SettingRow settingRow : settingRows) {
                        if (settingRow.column == col && settingRow.module == row.module) {
                            drawSetting(settingRow, mouseX, mouseY, medium);
                        }
                    }
                    enableScissor(bodyLeft, bodyTop, bodyRight, bodyBottom);
                }
            }
        }
        if (!any) {
            String empty = normalizedQuery().isEmpty() ? "No modules" : "No matches";
            medium.drawString(medium.trimToWidth(empty, w - 16.0F),
                    x + (w - medium.getStringWidth(empty)) / 2.0F,
                    col.bodyY + 12.0F, TEXT_MUTED);
        }
        disableScissor();
        drawScrollbar(col);
    }

    private void drawHeaderIcon(Column col, float cx, float cy) {
        int color = ACCENT_BRIGHT;
        if (col.kind == COL_COMBAT) {
            RenderUtil.drawCircleOutline(cx, cy, 4.4F, color, 1.4F);
            RenderUtil.drawLine(cx - 6.4F, cy, cx - 2.3F, cy, color, 1.4F);
            RenderUtil.drawLine(cx + 2.3F, cy, cx + 6.4F, cy, color, 1.4F);
            RenderUtil.drawLine(cx, cy - 6.4F, cx, cy - 2.3F, color, 1.4F);
            RenderUtil.drawLine(cx, cy + 2.3F, cx, cy + 6.4F, color, 1.4F);
        } else if (col.kind == COL_RENDER) {
            RenderUtil.drawPath(new float[]{
                    cx - 5.8F, cy, cx - 2.9F, cy - 2.9F, cx, cy - 3.6F,
                    cx + 2.9F, cy - 2.9F, cx + 5.8F, cy, cx + 2.9F, cy + 2.9F,
                    cx, cy + 3.6F, cx - 2.9F, cy + 2.9F, cx - 5.8F, cy
            }, color, 1.35F);
            RenderUtil.drawCircle(cx, cy, 1.5F, color);
        } else {
            RenderUtil.drawLine(cx - 5.0F, cy - 3.2F, cx + 5.0F, cy - 3.2F, color, 1.3F);
            RenderUtil.drawLine(cx - 5.0F, cy, cx + 5.0F, cy, color, 1.3F);
            RenderUtil.drawLine(cx - 5.0F, cy + 3.2F, cx + 5.0F, cy + 3.2F, color, 1.3F);
            RenderUtil.drawCircle(cx - 1.8F, cy - 3.2F, 1.4F, color);
            RenderUtil.drawCircle(cx + 2.1F, cy, 1.4F, color);
            RenderUtil.drawCircle(cx - 2.5F, cy + 3.2F, 1.4F, color);
        }
    }

    private void drawRow(Row row, int mouseX, int mouseY, GuiFont medium) {
        float hover = anim(hoverAnim, row.module);
        float enabled = anim(toggleAnim, row.module);
        boolean hovered = rowHovered(row, mouseX, mouseY);
        float x = row.x;
        float y = row.y;
        float w = row.w;
        float h = row.h;

        if (hover > 0.01F) {
            RenderUtil.drawRoundedRect(x, y, w, h, 7.0F,
                    RenderUtil.mixColor(0x00FFFFFF, 0x1CFFFFFF, hover));
        }
        if (enabled > 0.01F) {
            RenderUtil.drawRoundedGradientRect(x, y, w, h, 7.0F,
                    RenderUtil.mixColor(0x00FFFFFF, 0x24FFFFFF, enabled),
                    RenderUtil.mixColor(0x00FFFFFF, 0x14FFFFFF, enabled));
            RenderUtil.drawRoundedGradientRect(x + 1.5F, y + 6.0F, 2.6F, h - 12.0F, 1.3F,
                    RenderUtil.mixColor(0x00FFFFFF, ACCENT_SOFT, enabled),
                    RenderUtil.mixColor(0x00FFFFFF, ACCENT, enabled));
        }
        float centerY = y + h / 2.0F;
        float textMax = w - 12.0F - (row.hasSettings ? 18.0F : 2.0F);
        String label = medium.trimToWidth(row.module.getName(), textMax);
        int nameColor = RenderUtil.mixColor(TEXT_SOFT, ACCENT_BRIGHT,
                Math.max(enabled * 0.9F, hover * 0.4F));
        medium.drawString(label, x + 9.0F, centerY - medium.getHeight() / 2.0F + 0.4F, nameColor);

        if (row.hasSettings) {
            boolean chevronHover = hovered && mouseX >= row.x + row.w - 24.0F;
            float chevLight = Math.max(row.expand, chevronHover ? 1.0F : hover * 0.55F);
            int chevColor = RenderUtil.mixColor(TEXT_MUTED, ACCENT_BRIGHT, clamp01(chevLight));
            drawAnimatedChevron(row.chevronX, centerY, row.expand, chevColor);
        }

        if (row.expanded && row.inlineH > 1.0F) {
            float inlineY = y + h;
            RenderUtil.drawRoundedGradientRect(x, inlineY + 1.0F, w, row.inlineH - 2.0F, 8.0F,
                    RenderUtil.mixColor(0x00282C32, 0x99282C32, row.expand),
                    RenderUtil.mixColor(0x000E1014, 0x990E1014, row.expand));
            RenderUtil.drawRoundedOutline(x + 0.5F, inlineY + 1.5F, w - 1.0F,
                    row.inlineH - 3.0F, 7.5F,
                    RenderUtil.mixColor(0x00FFFFFF, 0x55FFFFFF, row.expand), 1.0F);
        }
    }

    private void drawAnimatedChevron(float cx, float cy, float progress, int color) {
        float angle = (float) Math.PI * clamp01(progress);
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        float hw = 3.6F;
        float hh = 2.1F;
        float ax = -hw * cos - (-hh) * sin;
        float ay = -hw * sin + (-hh) * cos;
        float bx = 0.0F * cos - hh * sin;
        float by = 0.0F * sin + hh * cos;
        float dx = hw * cos - (-hh) * sin;
        float dy = hw * sin + (-hh) * cos;
        RenderUtil.drawLine(cx + ax, cy + ay, cx + bx, cy + by, color, 1.6F);
        RenderUtil.drawLine(cx + bx, cy + by, cx + dx, cy + dy, color, 1.6F);
    }

    private void drawSetting(SettingRow row, int mouseX, int mouseY, GuiFont medium) {
        GuiFont semibold = Fonts.semibold();
        Setting setting = row.setting;
        float hover = anim(hoverAnim, setting);

        if (row.kind == KIND_BOOL) {
            BoolSetting bool = (BoolSetting) setting;
            float t = anim(toggleAnim, setting);
            float centerY = row.y + row.h / 2.0F;
            int labelColor = RenderUtil.mixColor(TEXT_SOFT, TEXT,
                    Math.max(hover * 0.6F, bool.getValue() ? 0.75F : 0.0F));
            medium.drawString(medium.trimToWidth(setting.getName(),
                    row.w - (float) BOOL_SW_W - 8.0F),
                    row.x, centerY - medium.getHeight() / 2.0F + 0.4F, labelColor);
            drawSwitch(row.controlX, row.controlY, (float) BOOL_SW_W, (float) BOOL_SW_H,
                    t, settingRowHovered(row, mouseX, mouseY));
        } else if (row.kind == KIND_NUMBER) {
            NumberSetting number = (NumberSetting) setting;
            String value = number.displayValue();
            float valueW = semibold.getStringWidth(value);
            medium.drawString(medium.trimToWidth(setting.getName(), row.w - valueW - 8.0F),
                    row.x, row.y, RenderUtil.mixColor(TEXT_SOFT, TEXT, hover * 0.5F));
            semibold.drawString(value, row.x + row.w - valueW, row.y - 0.5F, ACCENT_SOFT);
            float x0 = row.controlX;
            float x1 = row.controlX + row.controlW;
            float ty = row.controlY;
            float ratio = RenderUtil.clamp(anim(sliderAnim, setting), 0.0F, 1.0F);
            float trackH = 4.0F;
            RenderUtil.drawRoundedRect(x0, ty - trackH / 2.0F, x1 - x0, trackH, trackH / 2.0F,
                    0x663E444C);
            float knobX = x0 + (x1 - x0) * ratio;
            if (knobX > x0 + 0.5F) {
                RenderUtil.drawRoundedGradientRect(x0, ty - trackH / 2.0F, knobX - x0, trackH,
                        trackH / 2.0F, ACCENT_BRIGHT, ACCENT);
            }
            float activeAmt = Math.max(hover, draggedNumber == setting ? 1.0F : 0.0F);
            if (activeAmt > 0.01F) {
                RenderUtil.drawCircle(knobX, ty, 3.2F + 2.2F * activeAmt,
                        RenderUtil.mixColor(0x00FFFFFF, 0x66FFFFFF, activeAmt));
            }
            RenderUtil.drawCircle(knobX, ty, 3.2F,
                    RenderUtil.mixColor(TEXT, ACCENT_BRIGHT, activeAmt));
        } else if (row.kind == KIND_MODE) {
            ModeSetting mode = (ModeSetting) setting;
            medium.drawString(medium.trimToWidth(setting.getName(), row.w),
                    row.x, row.y, RenderUtil.mixColor(TEXT_SOFT, TEXT, hover * 0.5F));
            for (ChipRow chip : chipRows) {
                if (chip.parent != row) {
                    continue;
                }
                boolean chipHover = chipHovered(chip, mouseX, mouseY);
                float selected = clamp01(anim(chipAnim, chipKey(chip)));
                int baseBg = chipHover ? CHIP_HOVER : CHIP_BG;
                float chipRadius = chip.h / 2.0F;
                RenderUtil.drawRoundedRect(chip.x, chip.y, chip.w, chip.h, chipRadius, baseBg);
                if (selected > 0.001F) {
                    RenderUtil.drawRoundedGradientRect(chip.x, chip.y, chip.w, chip.h, chipRadius,
                            RenderUtil.mixColor(0x00FFFFFF, 0xFFFFFFFF, selected),
                            RenderUtil.mixColor(0x00D2D7DC, 0xFFE2E6EA, selected));
                    RenderUtil.drawRoundedOutline(chip.x + 0.5F, chip.y + 0.5F,
                            chip.w - 1.0F, chip.h - 1.0F, Math.max(0.5F, chipRadius - 0.5F),
                            RenderUtil.mixColor(0x00FFFFFF, 0x66FFFFFF, selected), 1.0F);
                }
                String label = medium.trimToWidth(chip.value, chip.w - 10.0F);
                int baseText = chipHover ? TEXT : TEXT_SOFT;
                int textColor = RenderUtil.mixColor(baseText, 0xFF0B0D10, selected);
                medium.drawString(label,
                        chip.x + (chip.w - medium.getStringWidth(label)) / 2.0F,
                        chip.y + (chip.h - medium.getHeight()) / 2.0F + 0.4F,
                        textColor);
            }
        } else {
            medium.drawString(medium.trimToWidth(setting.getName(), row.w),
                    row.x, row.y, TEXT_SOFT);
        }
    }

    private void drawSwitch(float x, float y, float w, float h, float t, boolean hovered) {
        float amount = RenderUtil.clamp(t, 0.0F, 1.0F);
        int top = RenderUtil.mixColor(0x773E444C, ACCENT_BRIGHT, amount);
        int bottom = RenderUtil.mixColor(0x773E444C, ACCENT, amount);
        if (hovered) {
            top = RenderUtil.mixColor(top, 0xFFFFFFFF, 0.22F);
            bottom = RenderUtil.mixColor(bottom, 0xFFFFFFFF, 0.16F);
        }
        RenderUtil.drawRoundedGradientRect(x, y, w, h, h / 2.0F, top, bottom);
        RenderUtil.drawRoundedOutline(x + 0.5F, y + 0.5F, w - 1.0F, h - 1.0F,
                Math.max(0.5F, h / 2.0F - 0.5F),
                RenderUtil.mixColor(0x44FFFFFF, 0x88FFFFFF, amount), 1.0F);
        // LiquidSpan-style thumb: it stretches into a rounded pill while
        // travelling between the ends and relaxes back at rest.
        float knobR = h / 2.0F - 2.0F;
        float baseW = knobR * 2.0F;
        float stretch = (float) Math.sin(Math.PI * amount);
        float maxExtra = Math.max(0.0F, w - 4.0F - baseW);
        float knobW = baseW + stretch * Math.min(9.0F, maxExtra);
        float travel = Math.max(0.0F, w - 4.0F - knobW);
        float knobX = x + 2.0F + travel * amount;
        float knobY = y + 2.0F;
        float knobH = baseW;
        int knobColor = RenderUtil.mixColor(0xFFE6EAEE, 0xFFFFFFFF, amount);
        RenderUtil.drawRoundedGradientRect(knobX, knobY + 0.9F, knobW, knobH,
                knobH / 2.0F, 0x44020810, 0x44020810);
        RenderUtil.drawRoundedGradientRect(knobX, knobY, knobW, knobH,
                knobH / 2.0F, knobColor, knobColor);
        if (knobW > 6.0F && knobH > 4.0F) {
            RenderUtil.drawRoundedGradientRect(knobX + 2.0F, knobY + 1.0F,
                    knobW - 4.0F, knobH * 0.46F, knobH * 0.23F, 0x44FFFFFF, 0x00FFFFFF);
        }
    }

    private void drawConfigRows(Column col, int mouseX, int mouseY, GuiFont medium) {
        for (ConfigRow row : configRows) {
            float hov = clamp01(anim(hoverAnim, configRowKey(row)));
            boolean active = row.entry.getId().equals(ConfigManager.getActiveConfigId());
            if (hov > 0.01F) {
                RenderUtil.drawRoundedRect(row.x, row.y, row.w, row.h, 7.0F,
                        RenderUtil.mixColor(0x00FFFFFF, 0x18FFFFFF, hov));
            }
            if (active) {
                RenderUtil.drawRoundedGradientRect(row.x, row.y, row.w, row.h, 7.0F,
                        0x26FFFFFF, 0x14FFFFFF);
                RenderUtil.drawRoundedGradientRect(row.x + 1.5F, row.y + 5.0F, 2.4F,
                        row.h - 10.0F, 1.2F, ACCENT_SOFT, ACCENT);
            }
            int color = active ? ACCENT_BRIGHT : RenderUtil.mixColor(TEXT_SOFT, TEXT, hov);
            float textMax = row.w - (active ? 28.0F : 14.0F);
            medium.drawString(medium.trimToWidth(row.entry.getName(), textMax),
                    row.x + 9.0F, row.y + (row.h - medium.getHeight()) / 2.0F + 0.4F, color);
            if (active) {
                float cx = row.x + row.w - 12.0F;
                float cy = row.y + row.h / 2.0F;
                RenderUtil.drawLine(cx - 3.4F, cy, cx - 1.1F, cy + 2.4F, ACCENT_BRIGHT, 1.4F);
                RenderUtil.drawLine(cx - 1.1F, cy + 2.4F, cx + 3.4F, cy - 2.4F, ACCENT_BRIGHT, 1.4F);
            }
        }
        if (configRows.isEmpty()) {
            String empty = "No configs";
            medium.drawString(empty, col.x + (col.w - medium.getStringWidth(empty)) / 2.0F,
                    configListTop(col) + 4.0F, TEXT_MUTED);
        }
    }

    private void drawConfigInput(Column col, int mouseX, int mouseY, GuiFont medium) {
        float inputX = col.x + 7.0F;
        float inputW = col.w - 14.0F;
        float inputY = configInputY(col);
        float inputH = (float) CONFIG_INPUT_H;
        float hover = clamp01(anim(hoverAnim, KEY_CONFIG_INPUT));
        float focus = configInputFocused ? 1.0F : 0.0F;
        RenderUtil.drawRoundedGradientRect(inputX, inputY, inputW, inputH, 8.0F,
                RenderUtil.mixColor(0xB82A2E34, 0xD6343942, focus),
                RenderUtil.mixColor(0xC40E1014, 0xD6121418, focus));
        int border = RenderUtil.mixColor(
                RenderUtil.mixColor(0x55FFFFFF, 0x99FFFFFF, hover), ACCENT_BRIGHT, focus);
        RenderUtil.drawRoundedOutline(inputX + 0.5F, inputY + 0.5F, inputW - 1.0F,
                inputH - 1.0F, 7.5F, border, 1.0F + 0.35F * focus);
        float tx = inputX + 10.0F;
        float ty = inputY + (inputH - medium.getHeight()) / 2.0F + 0.4F;
        float maxTextW = inputW - 20.0F;
        boolean caretOn = configInputFocused
                && ((System.currentTimeMillis() - configCursorStart) / 500L) % 2L == 0L;
        if (configInput.isEmpty()) {
            medium.drawString(medium.trimToWidth("New config...", maxTextW), tx, ty, TEXT_MUTED);
            if (caretOn) {
                RenderUtil.drawRect(tx, inputY + 5.0F, tx + 1.0F, inputY + inputH - 5.0F,
                        ACCENT_BRIGHT);
            }
        } else {
            String shown = configInput;
            while (shown.length() > 1 && medium.getStringWidth(shown) > maxTextW) {
                shown = shown.substring(1);
            }
            float drawn = medium.drawString(shown, tx, ty, TEXT);
            if (caretOn) {
                RenderUtil.drawRect(tx + drawn + 1.0F, inputY + 5.0F,
                        tx + drawn + 2.0F, inputY + inputH - 5.0F, ACCENT_BRIGHT);
            }
        }
    }

    private void drawScrollbar(Column col) {
        if (col.minScroll >= -0.5F) {
            return;
        }
        float top;
        float bottom;
        if (col.kind == COL_CONFIGS) {
            top = configListTop(col);
            bottom = configListBottom(col);
        } else {
            top = col.bodyY + 2.0F;
            bottom = col.y + col.h - 5.0F;
        }
        float trackH = bottom - top;
        if (trackH <= 10.0F) {
            return;
        }
        float contentH = trackH - col.minScroll;
        float thumbH = Math.max(14.0F, trackH * (trackH / contentH));
        float progress = RenderUtil.clamp(col.scroll / col.minScroll, 0.0F, 1.0F);
        float thumbY = top + (trackH - thumbH) * progress;
        float trackX = col.x + col.w - 7.5F;
        RenderUtil.drawRoundedRect(trackX, top, 3.0F, trackH, 1.5F, 0x22FFFFFF);
        RenderUtil.drawRoundedGradientRect(trackX, thumbY, 3.0F, thumbH, 1.5F,
                ACCENT_BRIGHT, ACCENT);
    }

    private void drawSearchBar(int mouseX, int mouseY, float time) {
        GuiFont medium = Fonts.medium();
        float hover = clamp01(anim(hoverAnim, KEY_SEARCH));
        float focus = clamp01(anim(hoverAnim, KEY_SEARCH_FOCUS));
        float rad = searchH / 2.0F;
        float searchGlassHover = Math.max(glassHover(KEY_GLASS_SEARCH), 0.30F + 0.70F * focus);
        RenderUtil.drawLiquidGlass(searchX, searchY, searchW, searchH, rad, time, 9.1F,
                1.0F, glassAngle(KEY_GLASS_SEARCH, wrapAngle(time * 0.55F + 9.1F)), searchGlassHover);
        int border = RenderUtil.mixColor(
                RenderUtil.mixColor(0x66FFFFFF, 0x99FFFFFF, hover), ACCENT_BRIGHT, focus);
        RenderUtil.drawRoundedOutline(searchX + 0.6F, searchY + 0.6F, searchW - 1.2F,
                searchH - 1.2F, Math.max(0.5F, rad - 0.6F), border, 1.1F + 0.4F * focus);
        float cy = searchY + searchH / 2.0F;
        drawMagnifier(searchX + 15.0F, cy - 0.5F,
                RenderUtil.mixColor(TEXT_MUTED, ACCENT_BRIGHT, Math.max(hover * 0.6F, focus)));
        float tx = searchX + 26.0F;
        float ty = searchY + (searchH - medium.getHeight()) / 2.0F + 0.4F;
        float maxW = searchW - 44.0F - (searchQuery.isEmpty() ? 0.0F : 12.0F);
        boolean caretOn = searchFocused
                && ((System.currentTimeMillis() - searchCursorStart) / 500L) % 2L == 0L;
        if (searchQuery.isEmpty()) {
            medium.drawString(medium.trimToWidth("Search...", maxW), tx, ty, TEXT_MUTED);
            if (caretOn) {
                RenderUtil.drawRect(tx, searchY + 5.0F, tx + 1.0F, searchY + searchH - 5.0F,
                        ACCENT_BRIGHT);
            }
        } else {
            String shown = searchQuery;
            while (shown.length() > 1 && medium.getStringWidth(shown) > maxW) {
                shown = shown.substring(1);
            }
            float drawn = medium.drawString(shown, tx, ty, TEXT);
            if (caretOn) {
                RenderUtil.drawRect(tx + drawn + 1.0F, searchY + 5.0F,
                        tx + drawn + 2.0F, searchY + searchH - 5.0F, ACCENT_BRIGHT);
            }
            float clearCx = searchX + searchW - 15.0F;
            RenderUtil.drawLine(clearCx - 2.8F, cy - 2.8F, clearCx + 2.8F, cy + 2.8F,
                    TEXT_SOFT, 1.4F);
            RenderUtil.drawLine(clearCx - 2.8F, cy + 2.8F, clearCx + 2.8F, cy - 2.8F,
                    TEXT_SOFT, 1.4F);
        }
    }

    private void drawInfoButton(int mouseX, int mouseY, float time) {
        float hov = clamp01(Math.max(anim(hoverAnim, KEY_INFO), aboutAnim));
        float lift = 3.0F * hov;
        float y = infoBtnY - lift;
        float infoGlassHover = Math.max(glassHover(KEY_GLASS_INFO), hov);
        RenderUtil.drawLiquidGlass(infoBtnX, y, infoBtnSize, infoBtnSize, 8.0F,
                time, 11.3F, 1.0F, glassAngle(KEY_GLASS_INFO, wrapAngle(time * 0.55F + 11.3F)), infoGlassHover);
        RenderUtil.drawRoundedOutline(infoBtnX + 0.6F, y + 0.6F,
                infoBtnSize - 1.2F, infoBtnSize - 1.2F, 7.4F,
                RenderUtil.mixColor(0x66FFFFFF, ACCENT_BRIGHT, hov), 1.2F + 0.4F * hov);
        float cx = infoBtnX + infoBtnSize / 2.0F;
        float cy = y + infoBtnSize / 2.0F;
        int color = RenderUtil.mixColor(TEXT_SOFT, ACCENT_BRIGHT, hov);
        RenderUtil.drawCircleOutline(cx, cy, 5.8F, color, 1.3F);
        RenderUtil.drawCircle(cx, cy - 2.9F, 1.2F, color);
        RenderUtil.drawLine(cx, cy - 0.4F, cx, cy + 3.2F, color, 1.5F);
    }

    private void drawMagnifier(float cx, float cy, int color) {
        RenderUtil.drawCircleOutline(cx, cy, 3.3F, color, 1.4F);
        RenderUtil.drawLine(cx + 2.6F, cy + 2.6F, cx + 5.1F, cy + 5.1F, color, 1.4F);
    }

    // ══════════════════════════════════════════════════════════════════════
    //  About overlay
    // ══════════════════════════════════════════════════════════════════════

    private void computeAboutGeometry() {
        aboutW = Math.min(360.0F, (float) width - 20.0F);
        aboutH = 248.0F;
        if (aboutH > (float) height - 16.0F) {
            aboutH = Math.max(80.0F, (float) height - 16.0F);
        }
        aboutX = ((float) width - aboutW) / 2.0F;
        aboutY = ((float) height - aboutH) / 2.0F;
        aboutCloseS = 20.0F;
        aboutCloseX = aboutX + aboutW - aboutCloseS - 9.0F;
        aboutCloseY = aboutY + 9.0F;
    }

    private void drawAbout(int mouseX, int mouseY) {
        float raw = aboutAnim;
        float progress = clamp01(raw);
        if (progress <= 0.002F) {
            return;
        }
        float ease = progress;
        float time = (System.currentTimeMillis() % 3600000L) / 1000.0F;
        computeAboutGeometry();
        GuiFont medium = Fonts.medium();
        GuiFont semibold = Fonts.semibold();
        RenderUtil.drawRoundedRect(0.0F, 0.0F, (float) width, (float) height, 0.0F,
                RenderUtil.mixColor(0x00000000, 0x99000000, clamp01(ease * 1.15F)));

        float centerX = (float) width / 2.0F;
        float centerY = (float) height / 2.0F;
        // Spring pop: scales in from 0.82 with a small overshoot and rises up.
        float scale = 0.82F + 0.18F * raw;
        float slide = (1.0F - progress) * 24.0F - (1.0F - progress) * 6.0F * progress;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(centerX, centerY + slide, 0.0F);
            GL11.glScalef(scale, scale, 1.0F);
            GL11.glTranslatef(-centerX, -centerY, 0.0F);

            float aboutHover = Math.max(glassHover(KEY_GLASS_ABOUT), 0.45F);
            RenderUtil.drawLiquidGlass(aboutX, aboutY, aboutW, aboutH, 13.0F,
                    time, 5.2F, ease, glassAngle(KEY_GLASS_ABOUT, wrapAngle(time * 0.55F + 5.2F)),
                    aboutHover);

            boolean closeHover = isHovered(mouseX, mouseY, aboutCloseX, aboutCloseY,
                    aboutCloseS, aboutCloseS);
            if (closeHover) {
                RenderUtil.drawRoundedRect(aboutCloseX, aboutCloseY, aboutCloseS, aboutCloseS,
                        7.0F, RenderUtil.mixColor(0x00FF5C72, 0x38FF5C72, ease));
            }
            float ccx = aboutCloseX + aboutCloseS / 2.0F;
            float ccy = aboutCloseY + aboutCloseS / 2.0F;
            int closeTarget = closeHover ? 0xFFFFFFFF : TEXT_SOFT;
            int closeColor = RenderUtil.mixColor(closeTarget & 0x00FFFFFF, closeTarget, ease);
            RenderUtil.drawLine(ccx - 3.4F, ccy - 3.4F, ccx + 3.4F, ccy + 3.4F, closeColor, 1.5F);
            RenderUtil.drawLine(ccx - 3.4F, ccy + 3.4F, ccx + 3.4F, ccy - 3.4F, closeColor, 1.5F);

            float tx = aboutX + 16.0F;
            float maxW = aboutW - 32.0F;
            float y = aboutY + 13.0F;
            semibold.drawString(semibold.trimToWidth("BedClub " + BedClub.VERSION,
                    maxW - 28.0F), tx, y,
                    RenderUtil.mixColor(ACCENT_BRIGHT & 0x00FFFFFF, ACCENT_BRIGHT, ease));
            y += semibold.getHeight() + 5.0F;
            RenderUtil.drawHorizontalGlint(tx, y - 2.0F, aboutX + aboutW - 16.0F,
                    RenderUtil.withAlpha(0x88FFFFFF, ease), 1.0F);
            y += 2.0F;

            String[] lines = new String[]{
                    "Real Liquid Glass: backdrop blur + refraction",
                    "Glass: Jacquesqwq/LiquidGlassShader (MIT, 1.8.9)",
                    "Menu: " + Keyboard.getKeyName(BedClub.OPEN_GUI_KEY) + "   |   Ctrl+F: Search",
                    "Active config: " + ConfigManager.getActiveConfigName(),
                    "Autosave: ON (5 s timer + flush on close)",
                    "Configs: " + ConfigManager.listConfigs().size()
                            + "   |   Modules: " + ModuleManager.getModules().size(),
                    "HUD: CrossSine-style Dynamic Island, ArrayList, stat bars.",
                    "Rims: quad-built, pointer-following edge light.",
                    "Base: CrossSine (GPLv3, shxp3) + BedClub code.",
                    "Fonts: Urbanist + SF from CrossSine."
            };
            for (String line : lines) {
                if (y + medium.getHeight() > aboutY + aboutH - 9.0F) {
                    break;
                }
                int target = line.startsWith("Liquid Glass") ? ACCENT_SOFT : TEXT_SOFT;
                int color = RenderUtil.mixColor(target & 0x00FFFFFF, target, ease);
                medium.drawString(medium.trimToWidth(line, maxW), tx, y, color);
                y += medium.getHeight() + 2.2F;
            }
        } finally {
            GL11.glPopMatrix();
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Hover helpers / animations
    // ══════════════════════════════════════════════════════════════════════

    private boolean rowHovered(Row row, int mouseX, int mouseY) {
        Column col = row.column;
        return mouseX >= col.x + 2.0F && mouseX < col.x + col.w - 2.0F
                && mouseY >= col.bodyY && mouseY < col.y + col.h - 4.0F
                && isHovered(mouseX, mouseY, row.x, row.y, row.w, row.h);
    }

    private boolean settingRowHovered(SettingRow row, int mouseX, int mouseY) {
        Column col = row.column;
        return mouseX >= col.x + 2.0F && mouseX < col.x + col.w - 2.0F
                && mouseY >= col.bodyY && mouseY < col.y + col.h - 4.0F
                && mouseY <= row.clipBottom
                && isHovered(mouseX, mouseY, row.x, row.y, row.w, row.h);
    }

    private boolean chipHovered(ChipRow chip, int mouseX, int mouseY) {
        return settingRowHovered(chip.parent, mouseX, mouseY)
                && isHovered(mouseX, mouseY, chip.x, chip.y, chip.w, chip.h);
    }

    private static Object chipKey(ChipRow chip) {
        return chip.mode.getName() + "|" + chip.value;
    }

    private static Object configRowKey(ConfigRow row) {
        return "cfg." + row.entry.getId();
    }

    private boolean configRowHovered(Column col, ConfigRow row, int mouseX, int mouseY) {
        return mouseY >= configListTop(col) && mouseY <= configListBottom(col)
                && mouseX >= col.x + 2.0F && mouseX < col.x + col.w - 2.0F
                && isHovered(mouseX, mouseY, row.x, row.y, row.w, row.h);
    }

    private void updateAnimations(float dt) {
        for (Row row : rows) {
            boolean hovered = rowHovered(row, mouseX, mouseY);
            stepAnim(hoverAnim, row.module, hovered ? 1.0F : 0.0F, 20.0F, dt);
            stepSpring(toggleAnim, toggleVel, row.module,
                    row.module.isEnabled() ? 1.0F : 0.0F, 340.0F, 15.0F, dt);
        }
        for (SettingRow row : settingRows) {
            boolean hovered = settingRowHovered(row, mouseX, mouseY);
            stepAnim(hoverAnim, row.setting, hovered ? 1.0F : 0.0F, 20.0F, dt);
            if (row.setting instanceof BoolSetting) {
                stepSpring(toggleAnim, toggleVel, row.setting,
                        ((BoolSetting) row.setting).getValue() ? 1.0F : 0.0F, 340.0F, 15.0F, dt);
            } else if (row.setting instanceof NumberSetting) {
                NumberSetting number = (NumberSetting) row.setting;
                float range = (float) (number.getMax() - number.getMin());
                float target = range <= 0.0001F ? 0.0F
                        : clamp01((float) ((number.getValue() - number.getMin()) / range));
                if (!sliderAnim.containsKey(row.setting)) {
                    sliderAnim.put(row.setting, Float.valueOf(target));
                } else {
                    stepSpring(sliderAnim, sliderVel, row.setting, target, 230.0F, 18.0F, dt);
                }
            }
        }
        for (ChipRow chip : chipRows) {
            boolean active = chip.value.equalsIgnoreCase(chip.mode.getValue());
            stepSpring(chipAnim, chipVel, chipKey(chip), active ? 1.0F : 0.0F, 310.0F, 16.0F, dt);
        }
        Column configCol = columns[COL_CONFIGS];
        if (configCol != null) {
            for (ConfigRow row : configRows) {
                boolean hovered = configRowHovered(configCol, row, mouseX, mouseY);
                stepAnim(hoverAnim, configRowKey(row), hovered ? 1.0F : 0.0F, 20.0F, dt);
            }
        }
        stepAnim(hoverAnim, KEY_SEARCH, isHovered(mouseX, mouseY, searchX, searchY, searchW, searchH)
                ? 1.0F : 0.0F, 20.0F, dt);
        stepAnim(hoverAnim, KEY_SEARCH_FOCUS, searchFocused ? 1.0F : 0.0F, 22.0F, dt);
        Column configs = columns[COL_CONFIGS];
        boolean configHover = configs != null && isHovered(mouseX, mouseY,
                configs.x + 7.0F, configInputY(configs), configs.w - 14.0F,
                (float) CONFIG_INPUT_H);
        stepAnim(hoverAnim, KEY_CONFIG_INPUT, configHover ? 1.0F : 0.0F, 20.0F, dt);
        stepAnim(hoverAnim, KEY_INFO,
                isHovered(mouseX, mouseY, infoBtnX, infoBtnY, infoBtnSize, infoBtnSize)
                        ? 1.0F : 0.0F, 20.0F, dt);
        stepSpring(hoverAnim, aboutVel, KEY_ABOUT, aboutOpen ? 1.0F : 0.0F, 260.0F, 17.0F, dt);
        aboutAnim = anim(hoverAnim, KEY_ABOUT);

        // Pointer-following Liquid Glass light: columns, search bar, info
        // button and About window each track the cursor (and orbit at rest).
        float time = (System.currentTimeMillis() % 3600000L) / 1000.0F;
        for (Column col : columns) {
            updateGlassLight(col, col.x, col.y, col.w, col.h, time, dt,
                    (float) col.kind * 1.37F);
            col.glassAngle = anim(lightAngle, col);
            col.glassHover = anim(lightHover, col);
        }
        updateGlassLight(KEY_GLASS_SEARCH, searchX, searchY, searchW, searchH,
                time, dt, 9.1F);
        updateGlassLight(KEY_GLASS_INFO, infoBtnX, infoBtnY, infoBtnSize, infoBtnSize,
                time, dt, 11.3F);
        if (aboutOpen || aboutAnim > 0.05F) {
            computeAboutGeometry();
            updateGlassLight(KEY_GLASS_ABOUT, aboutX, aboutY, aboutW, aboutH,
                    time, dt, 5.2F);
        }
    }

    private void updateGlassLight(Object key, float x, float y, float w, float h,
                                  float time, float dt, float restPhase) {
        boolean hovered = isHovered(mouseX, mouseY, x, y, w, h);
        stepAnim(lightHover, key, hovered ? 1.0F : 0.0F, 12.0F, dt);
        float hover = anim(lightHover, key);
        float target;
        if (hovered || hover > 0.25F) {
            float dx = (float) mouseX - (x + w * 0.5F);
            float dy = (float) mouseY - (y + h * 0.5F);
            target = (float) Math.atan2(dx, -dy);
        } else {
            target = wrapAngle(time * 0.55F + restPhase);
        }
        Float prevObj = lightAngle.get(key);
        float current = prevObj == null ? target : wrapAngle(prevObj.floatValue());
        float delta = wrapAngle(target - current);
        current = wrapAngle(current + delta * Math.min(1.0F, dt * 9.0F));
        lightAngle.put(key, Float.valueOf(current));
    }

    /** Wraps an angle into [-PI, PI] in O(1) — never loop over raw angles. */
    private static float wrapAngle(float angle) {
        float twoPi = (float) (Math.PI * 2.0);
        float wrapped = angle % twoPi;
        if (wrapped > (float) Math.PI) {
            wrapped -= twoPi;
        } else if (wrapped < -(float) Math.PI) {
            wrapped += twoPi;
        }
        return wrapped;
    }

    private float glassAngle(Object key, float fallback) {
        Float v = lightAngle.get(key);
        return v == null ? fallback : v.floatValue();
    }

    private float glassHover(Object key) {
        Float v = lightHover.get(key);
        return v == null ? 0.0F : v.floatValue();
    }

    private void toggleExpanded(Module module) {
        if (expanded.contains(module)) {
            expanded.remove(module);
        } else {
            expanded.add(module);
        }
    }

    private void enableScissor(float x, float y, float x2, float y2) {
        ScaledResolution resolution = new ScaledResolution(mc);
        int factor = resolution.getScaleFactor();
        int sx = (int) Math.floor(x * factor);
        int sy = (int) Math.floor(((float) height - y2) * factor);
        int sw = (int) Math.ceil((x2 - x) * factor);
        int sh = (int) Math.ceil((y2 - y) * factor);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(Math.max(0, sx), Math.max(0, sy), Math.max(0, sw), Math.max(0, sh));
    }

    private void disableScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Input
    // ══════════════════════════════════════════════════════════════════════

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        buildLayout();
        handleMenuClick(mouseX, mouseY, mouseButton);
    }

    private void handleMenuClick(int mouseX, int mouseY, int mouseButton) {
        if (aboutOpen) {
            computeAboutGeometry();
            boolean onClose = isHovered(mouseX, mouseY, aboutCloseX, aboutCloseY,
                    aboutCloseS, aboutCloseS);
            boolean inside = isHovered(mouseX, mouseY, aboutX, aboutY, aboutW, aboutH);
            if (onClose || !inside) {
                aboutOpen = false;
            }
            return;
        }
        if (aboutAnim > 0.05F) {
            // Let the closing overlay fade out before clicks reach the menu behind it.
            return;
        }

        if (mouseButton == 0 && isHovered(mouseX, mouseY, infoBtnX, infoBtnY,
                infoBtnSize, infoBtnSize)) {
            aboutOpen = true;
            searchFocused = false;
            configInputFocused = false;
            return;
        }

        if (isHovered(mouseX, mouseY, searchX, searchY, searchW, searchH)) {
            if (mouseButton == 0) {
                if (!searchQuery.isEmpty() && mouseX >= searchX + searchW - 28.0F) {
                    searchQuery = "";
                    searchCursorStart = System.currentTimeMillis();
                }
                searchFocused = true;
                configInputFocused = false;
                searchCursorStart = System.currentTimeMillis();
            }
            return;
        }

        boolean overColumn = false;
        for (Column col : columns) {
            if (isHovered(mouseX, mouseY, col.x, col.y, col.w, col.h)) {
                overColumn = true;
                break;
            }
        }
        if (!overColumn) {
            if (mouseButton == 0) {
                searchFocused = false;
                configInputFocused = false;
            }
            return;
        }

        for (Column col : columns) {
            if (!isHovered(mouseX, mouseY, col.x, col.y, col.w, col.h)) {
                continue;
            }
            if (mouseY <= col.y + (float) HEADER_H) {
                if (mouseButton == 0) {
                    dragMode = 1;
                    dragStartMouseX = mouseX;
                    dragStartMouseY = mouseY;
                    dragStartOffsetX = dragOffsetX;
                    dragStartOffsetY = dragOffsetY;
                    searchFocused = false;
                    configInputFocused = false;
                }
                return;
            }
            if (col.kind == COL_CONFIGS) {
                handleConfigsClick(col, mouseX, mouseY, mouseButton);
                return;
            }
            if (mouseY < col.bodyY + 1.0F || mouseY > col.y + col.h - 4.0F) {
                return;
            }
            searchFocused = false;
            configInputFocused = false;

            for (Row row : rows) {
                if (row.column != col) {
                    continue;
                }
                if (!isHovered(mouseX, mouseY, row.x, row.y, row.w, row.h)) {
                    continue;
                }
                boolean chevron = row.hasSettings && mouseX >= row.x + row.w - 24.0F;
                if (mouseButton == 0) {
                    if (chevron) {
                        toggleExpanded(row.module);
                    } else {
                        row.module.toggle();
                        ConfigManager.flush();
                    }
                } else if (mouseButton == 1) {
                    if (row.hasSettings) {
                        toggleExpanded(row.module);
                    } else {
                        row.module.toggle();
                        ConfigManager.flush();
                    }
                }
                return;
            }
            if (mouseButton != 0) {
                return;
            }
            for (ChipRow chip : chipRows) {
                if (chip.parent.column != col) {
                    continue;
                }
                if (!chipHovered(chip, mouseX, mouseY)) {
                    continue;
                }
                chip.mode.setValue(chip.value);
                ConfigManager.flush();
                return;
            }
            for (SettingRow row : settingRows) {
                if (row.column != col) {
                    continue;
                }
                if (!settingRowHovered(row, mouseX, mouseY)) {
                    continue;
                }
                if (row.kind == KIND_BOOL) {
                    BoolSetting bool = (BoolSetting) row.setting;
                    bool.setValue(!bool.getValue());
                    ConfigManager.flush();
                } else if (row.kind == KIND_NUMBER) {
                    draggedNumber = row.setting;
                    dragMode = 2;
                    updateNumberSetting(row, mouseX);
                } else {
                    row.setting.next();
                    ConfigManager.flush();
                }
                return;
            }
            return;
        }
    }

    private void handleConfigsClick(Column col, int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return;
        }
        searchFocused = false;
        float inputX = col.x + 7.0F;
        float inputW = col.w - 14.0F;
        float inputY = configInputY(col);
        if (isHovered(mouseX, mouseY, inputX, inputY, inputW, (float) CONFIG_INPUT_H)) {
            configInputFocused = true;
            configCursorStart = System.currentTimeMillis();
            return;
        }
        configInputFocused = false;
        if (mouseY >= configListTop(col) && mouseY <= configListBottom(col)) {
            for (ConfigRow row : configRows) {
                if (!isHovered(mouseX, mouseY, row.x, row.y, row.w, row.h)) {
                    continue;
                }
                if (!row.entry.getId().equals(ConfigManager.getActiveConfigId())) {
                    if (ConfigManager.selectConfig(row.entry.getId())) {
                        ConfigManager.flush();
                        configError = "";
                    }
                }
                return;
            }
        }
    }

    private void tryCreateConfig() {
        String name = configInput.trim();
        if (name.isEmpty()) {
            configError = "Enter a config name";
            configCursorStart = System.currentTimeMillis();
            return;
        }
        if (!ConfigManager.createConfig(name)) {
            configError = "Name already exists";
            configCursorStart = System.currentTimeMillis();
            return;
        }
        configInput = "";
        configError = "";
        configInputFocused = false;
        ConfigManager.flush();
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton,
                                  long timeSinceLastClick) {
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        if (clickedMouseButton != 0) {
            return;
        }
        if (dragMode == 1) {
            dragOffsetX = dragStartOffsetX + (mouseX - dragStartMouseX);
            dragOffsetY = dragStartOffsetY + (mouseY - dragStartMouseY);
            buildLayout();
        } else if (dragMode == 2 && draggedNumber != null) {
            SettingRow row = findSettingRow(draggedNumber);
            if (row != null) {
                updateNumberSetting(row, mouseX);
            }
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        dragMode = 0;
        if (draggedNumber != null) {
            draggedNumber = null;
            ConfigManager.flush();
        }
    }

    private void updateNumberSetting(SettingRow row, int mouseX) {
        NumberSetting number = (NumberSetting) row.setting;
        float x0 = row.controlX;
        float x1 = row.controlX + row.controlW;
        float ratio = x1 <= x0 ? 0.0F : (mouseX - x0) / (x1 - x0);
        ratio = RenderUtil.clamp(ratio, 0.0F, 1.0F);
        number.setValue(number.getMin() + ratio * (number.getMax() - number.getMin()));
    }

    private SettingRow findSettingRow(Setting setting) {
        for (SettingRow row : settingRows) {
            if (row.setting == setting) {
                return row;
            }
        }
        return null;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || aboutOpen) {
            return;
        }
        int dw = Math.max(1, mc.displayWidth);
        int dh = Math.max(1, mc.displayHeight);
        float smx = (float) Mouse.getEventX() * (float) width / (float) dw;
        float smy = (float) height - (float) Mouse.getEventY() * (float) height / (float) dh - 1.0F;
        float step = wheel / 120.0F;
        for (Column col : columns) {
            if (!isHovered(smx, smy, col.x, col.y, col.w, col.h)) {
                continue;
            }
            if (col.kind == COL_CONFIGS) {
                if (smy >= configListTop(col) - 2.0F && smy <= configListBottom(col) + 2.0F) {
                    col.scrollTarget = RenderUtil.clamp(col.scrollTarget - step * 28.0F,
                            col.minScroll, 0.0F);
                }
            } else {
                col.scrollTarget = RenderUtil.clamp(col.scrollTarget - step * 28.0F,
                        col.minScroll, 0.0F);
            }
            return;
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (aboutOpen) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                aboutOpen = false;
            }
            return;
        }
        boolean ctrl = Keyboard.isKeyDown(Keyboard.KEY_LCONTROL)
                || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL);

        if (configInputFocused) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                configInputFocused = false;
                return;
            }
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
                tryCreateConfig();
                return;
            }
            configCursorStart = System.currentTimeMillis();
            if (keyCode == Keyboard.KEY_BACK) {
                if (!configInput.isEmpty()) {
                    configInput = configInput.substring(0, configInput.length() - 1);
                    configError = "";
                }
                return;
            }
            if (keyCode == Keyboard.KEY_DELETE) {
                configInput = "";
                configError = "";
                return;
            }
            if (keyCode == Keyboard.KEY_V && ctrl) {
                String clip = GuiScreen.getClipboardString();
                if (clip != null) {
                    for (int i = 0; i < clip.length()
                            && configInput.length() < MAX_CONFIG_NAME_LEN; i++) {
                        char ch = clip.charAt(i);
                        if (isConfigNameChar(ch)) {
                            configInput += ch;
                        }
                    }
                    configError = "";
                }
                return;
            }
            if (isConfigNameChar(typedChar) && configInput.length() < MAX_CONFIG_NAME_LEN) {
                configInput += typedChar;
                configError = "";
            }
            return;
        }

        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (searchFocused) {
                searchFocused = false;
                return;
            }
            mc.displayGuiScreen(null);
            return;
        }
        if (keyCode == Keyboard.KEY_F && ctrl) {
            searchFocused = true;
            configInputFocused = false;
            searchCursorStart = System.currentTimeMillis();
            return;
        }
        if (!searchFocused) {
            return;
        }
        searchCursorStart = System.currentTimeMillis();
        if (keyCode == Keyboard.KEY_BACK) {
            if (!searchQuery.isEmpty()) {
                searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
            }
            return;
        }
        if (keyCode == Keyboard.KEY_DELETE) {
            searchQuery = "";
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN) {
            searchFocused = false;
            return;
        }
        if (keyCode == Keyboard.KEY_V && ctrl) {
            String clip = GuiScreen.getClipboardString();
            if (clip != null) {
                for (int i = 0; i < clip.length() && searchQuery.length() < MAX_SEARCH_LEN; i++) {
                    char ch = clip.charAt(i);
                    if (ch >= 32 && ch <= 126) {
                        searchQuery += ch;
                    }
                }
            }
            return;
        }
        if (typedChar >= 32 && typedChar <= 126 && searchQuery.length() < MAX_SEARCH_LEN) {
            searchQuery += typedChar;
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private static boolean isConfigNameChar(char ch) {
        if (ch < 32 || ch == 127 || ch == '\u00a7') {
            return false;
        }
        if (ch <= 126) {
            return true;
        }
        return (ch >= 1040 && ch <= 1103) || ch == 1025 || ch == 1105;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Helpers
    // ══════════════════════════════════════════════════════════════════════

    private static boolean isHovered(float mouseX, float mouseY, float x, float y, float w, float h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private static float anim(Map<Object, Float> map, Object key) {
        Float value = map.get(key);
        return value == null ? 0.0F : value.floatValue();
    }

    private static void stepAnim(Map<Object, Float> map, Object key, float target,
                                 float speed, float dt) {
        float current = anim(map, key);
        float next = current + (target - current) * (1.0F - (float) Math.exp(-speed * dt));
        if (Math.abs(target - next) < 0.001F) {
            next = target;
        }
        map.put(key, Float.valueOf(next));
    }

    private static float clamp01(float value) {
        return value < 0.0F ? 0.0F : (value > 1.0F ? 1.0F : value);
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0F - clamp01(t);
        return 1.0F - inv * inv * inv;
    }

    private static float easeOutQuint(float t) {
        float inv = 1.0F - clamp01(t);
        float inv2 = inv * inv;
        return 1.0F - inv2 * inv2 * inv;
    }

    /** Back-out ease with configurable overshoot; used for springy pop-ins. */
    private static float easeOutBack(float t, float overshoot) {
        float x = clamp01(t) - 1.0F;
        float x2 = x * x;
        return 1.0F + (overshoot + 1.0F) * x2 * x + overshoot * x2;
    }

    /** Damped spring step for bouncy toggles, chips, sliders and expansion. */
    private static void stepSpring(Map<Object, Float> map, Map<Object, Float> velocity,
                                   Object key, float target, float stiffness, float damping,
                                   float dt) {
        float x = anim(map, key);
        float v = anim(velocity, key);
        float accel = (target - x) * stiffness - v * damping;
        v += accel * dt;
        x += v * dt;
        if (Math.abs(target - x) < 0.001F && Math.abs(v) < 0.02F) {
            x = target;
            v = 0.0F;
        }
        map.put(key, Float.valueOf(x));
        velocity.put(key, Float.valueOf(v));
    }
}
