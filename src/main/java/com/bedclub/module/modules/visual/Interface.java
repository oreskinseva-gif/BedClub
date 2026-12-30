package com.bedclub.module.modules.visual;

import com.bedclub.module.Category;
import com.bedclub.module.Module;
import com.bedclub.module.ModuleManager;
import com.bedclub.module.setting.BoolSetting;
import com.bedclub.module.setting.ModeSetting;
import com.bedclub.module.setting.Setting;
import com.bedclub.util.Fonts;
import com.bedclub.util.GuiFont;
import com.bedclub.util.LiquidGlass;
import com.bedclub.util.RenderUtil;
import com.bedclub.util.Theme;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Interface — CrossSine-style Liquid Glass HUD reworked for BedClub.
 *
 * Layout (top to bottom):
 *   - Dynamic Island: top-centre glass pill showing
 *     BedClub | player | server | fps (or the attacked target's name + health
 *     bar while in combat). Spring-morphs its size between states.
 *   - Coordinates: small glass pill centred under the island.
 *   - ArrayList: right-side glass pills, sorted by width, sliding in/out with
 *     animated re-ordering, ice-blue accent strip + value.
 *   - Hotbar stat bars: glass plates above the vanilla hotbar with health,
 *     hunger and armor bars, text labels and a ghost damage tail. The vanilla
 *     health / armor / food / air / mount / experience overlays are cancelled.
 *
 * The ice-blue accent is kept as the HUD's main colour (the menu itself stays
 * neutral white glass). Every HUD panel uses the real liquid glass shader
 * (backdrop blur + refraction, chromatic dispersion, fresnel rim, rim glow)
 * with quad-built rims and spring-driven motion. The HUD is hidden while any
 * screen/menu is open.
 */
public class Interface extends Module {
    private final BoolSetting dynamicIsland = add(new BoolSetting("Dynamic Island", true));
    private final BoolSetting targetHud = add(new BoolSetting("Target HUD", true));
    private final BoolSetting arrayList = add(new BoolSetting("ArrayList", true));
    private final BoolSetting values = add(new BoolSetting("Values", true));
    private final BoolSetting coords = add(new BoolSetting("Coordinates", true));
    private final BoolSetting fps = add(new BoolSetting("FPS", true));
    private final BoolSetting hotbarBars = add(new BoolSetting("Hotbar Bars", true));
    private final BoolSetting hotbarBarsText = add(new BoolSetting("Hotbar Bars Text", true));

    private static final String KEY_ISLAND = "hud.island";
    private static final String KEY_COORDS = "hud.coords";
    private static final String KEY_BAR_ROW1 = "hud.bar1";
    private static final String KEY_BAR_ROW2 = "hud.bar2";

    // FPS counter
    private long lastFpsTime;
    private int frames;
    private int currentFps;

    // Frame timing / scaled pointer
    private long lastFrameNanos;
    private float scaledW;
    private float scaledH;
    private float mouseX;
    private float mouseY;

    // Dynamic Island state (spring-driven)
    private boolean islandInit;
    private final Spring islandX = new Spring();
    private final Spring islandY = new Spring();
    private final Spring islandW = new Spring();
    private final Spring islandH = new Spring();
    private final Spring islandAlpha = new Spring();
    private final Spring islandTargetAnim = new Spring();
    private final Spring targetHealthAnim = new Spring();

    // Attack target (shown inside the island for a short time)
    private EntityLivingBase attackTarget;
    private long attackTargetTime;

    // ArrayList animations (springs for slide-in and re-ordering)
    private final Map<Module, Float> slideAnim = new HashMap<Module, Float>();
    private final Map<Module, Float> slideVel = new HashMap<Module, Float>();
    private final Map<Module, Float> rowYAnim = new HashMap<Module, Float>();
    private final Map<Module, Float> rowYVel = new HashMap<Module, Float>();

    // Hotbar stat bars animation state (springs + delayed damage ghost)
    private boolean barInit;
    private final Spring hpFill = new Spring();
    private final Spring hpGhost = new Spring();
    private final Spring foodFill = new Spring();
    private final Spring foodGhost = new Spring();
    private final Spring armorFill = new Spring();
    private final Spring armorGhost = new Spring();
    private final Spring barReveal = new Spring();
    private long hpGhostHoldUntil;
    private long foodGhostHoldUntil;
    private long armorGhostHoldUntil;

    /** Simple damped spring for scalar animation values. */
    private static final class Spring {
        float value;
        float velocity;
        float target;

        void set(float target) {
            this.target = target;
        }

        void snap(float value) {
            this.value = value;
            this.target = value;
            this.velocity = 0.0F;
        }

        float step(float dt, float stiffness, float damping) {
            float accel = (target - value) * stiffness - velocity * damping;
            velocity += accel * dt;
            value += velocity * dt;
            if (Math.abs(target - value) < 0.0008F && Math.abs(velocity) < 0.015F) {
                value = target;
                velocity = 0.0F;
            }
            return value;
        }
    }

    // Pointer-following glass light
    private final Map<Object, Float> lightAngles = new HashMap<Object, Float>();
    private final Map<Object, Float> lightHovers = new HashMap<Object, Float>();

    public Interface() {
        super("Interface", "CrossSine-style Liquid Glass HUD: Dynamic Island, ArrayList, coordinates, FPS and hotbar stat bars.", Category.RENDER);
        setEnabled(true);
    }

    @Override
    protected void onEnable() {
        barInit = false;
        islandInit = false;
        islandAlpha.snap(0.0F);
        islandTargetAnim.snap(0.0F);
        targetHealthAnim.snap(0.0F);
        barReveal.snap(0.0F);
        barReveal.set(1.0F);
        lightAngles.clear();
        lightHovers.clear();
        slideAnim.clear();
        slideVel.clear();
        rowYAnim.clear();
        rowYVel.clear();
    }

    @Override
    protected void onDisable() {
        attackTarget = null;
        barInit = false;
    }

    @SubscribeEvent
    public void onAttack(AttackEntityEvent event) {
        if (!isEnabled()) {
            return;
        }
        if (event.target instanceof EntityLivingBase && event.target != mc.thePlayer) {
            EntityLivingBase living = (EntityLivingBase) event.target;
            if (living.isEntityAlive()) {
                attackTarget = living;
                attackTargetTime = System.currentTimeMillis();
            }
        }
    }

    @SubscribeEvent
    public void onRenderOverlayPre(RenderGameOverlayEvent.Pre event) {
        if (!isEnabled() || !hotbarBars.getValue()) {
            return;
        }
        if (mc.thePlayer == null || mc.theWorld == null || mc.gameSettings.showDebugInfo) {
            return;
        }
        RenderGameOverlayEvent.ElementType type = event.type;
        if (type == RenderGameOverlayEvent.ElementType.HEALTH
                || type == RenderGameOverlayEvent.ElementType.ARMOR
                || type == RenderGameOverlayEvent.ElementType.FOOD
                || type == RenderGameOverlayEvent.ElementType.AIR
                || type == RenderGameOverlayEvent.ElementType.HEALTHMOUNT
                || type == RenderGameOverlayEvent.ElementType.EXPERIENCE) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        if (!isEnabled() || mc.thePlayer == null || mc.theWorld == null || mc.gameSettings.showDebugInfo
                || mc.currentScreen != null) {
            return;
        }

        long now = System.currentTimeMillis();
        long nowNanos = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 0.016F
                : (float) (nowNanos - lastFrameNanos) / 1_000_000_000.0F;
        lastFrameNanos = nowNanos;
        dt = Math.max(0.001F, Math.min(0.05F, dt));

        if (lastFpsTime == 0L) {
            lastFpsTime = now;
        }
        frames++;
        if (now - lastFpsTime >= 500L) {
            currentFps = (int) Math.round(frames * 1000.0D / (double) (now - lastFpsTime));
            frames = 0;
            lastFpsTime = now;
        }

        if (Fonts.medium() == null) {
            Fonts.init(mc.fontRendererObj);
        }
        GuiFont medium = Fonts.medium();
        GuiFont semibold = Fonts.semibold();
        if (medium == null || semibold == null || Fonts.small() == null) {
            return;
        }

        ScaledResolution scaled = new ScaledResolution(mc);
        scaledW = scaled.getScaledWidth();
        scaledH = scaled.getScaledHeight();
        updateScaledMouse(scaled);

        // Attack target lingers for a moment, like CrossSine's target timer.
        if (attackTarget != null && (now - attackTargetTime > 1500L
                || !attackTarget.isEntityAlive()
                || mc.thePlayer.getDistanceToEntity(attackTarget) > 12.0F)) {
            attackTarget = null;
        }

        float time = (now % 3600000L) / 1000.0F;
        LiquidGlass.updateBackdrop();

        float islandBottom = drawIsland(time, dt);
        drawCoords(time, dt, islandBottom);
        drawArrayList(time, dt);
        drawStatBars(time, dt);
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Dynamic Island
    // ══════════════════════════════════════════════════════════════════════

    private float drawIsland(float time, float dt) {
        GuiFont semibold = Fonts.semibold();
        GuiFont medium = Fonts.medium();
        float topMargin = 10.0F;
        if (!dynamicIsland.getValue()) {
            return topMargin - 5.0F;
        }

        String logo = "BedClub";
        float logoW = semibold.getStringWidth(logo);
        String playerName = mc.thePlayer.getName();
        String server = "Singleplayer";
        if (mc.getCurrentServerData() != null) {
            String ip = mc.getCurrentServerData().serverIP;
            if (ip != null && !ip.isEmpty()) {
                server = ip.length() > 20 ? ip.substring(0, 18) + "..." : ip;
            }
        }
        StringBuilder rest = new StringBuilder();
        rest.append(" | ").append(playerName).append(" | ").append(server);
        if (fps.getValue()) {
            rest.append(" | ").append(currentFps).append("fps");
        }
        String restText = rest.toString();
        float restW = medium.getStringWidth(restText);
        float padX = 13.0F;
        float idleW = padX * 2.0F + logoW + restW;
        float textH = Math.max(semibold.getHeight(), medium.getHeight());
        float idleH = textH + 11.0F;

        boolean showTarget = targetHud.getValue() && attackTarget != null;
        String targetName = showTarget ? attackTarget.getName() : "";
        float targetW = showTarget ? Math.max(semibold.getStringWidth(targetName) + 34.0F, 104.0F) : 0.0F;
        float targetH = showTarget ? semibold.getHeight() + 17.0F : 0.0F;

        float tW = showTarget ? targetW : idleW;
        float tH = showTarget ? targetH : idleH;
        float tX = scaledW / 2.0F - tW / 2.0F;
        float tY = topMargin;
        if (!islandInit) {
            islandX.snap(tX);
            islandY.snap(tY - 26.0F);
            islandW.snap(tW);
            islandH.snap(tH);
            islandAlpha.snap(0.0F);
            islandTargetAnim.snap(0.0F);
            targetHealthAnim.snap(attackTarget == null ? 0.0F
                    : clamp01(attackTarget.getHealth() / Math.max(1.0F, attackTarget.getMaxHealth())));
            islandInit = true;
        }
        // Bouncy spring morph between idle and target states, with the island
        // dropping in from above on enable.
        islandX.set(tX);
        islandY.set(tY);
        islandW.set(tW);
        islandH.set(tH);
        islandX.step(dt, 230.0F, 19.0F);
        islandY.step(dt, 230.0F, 18.0F);
        float ix = islandX.value;
        float iy = islandY.value;
        float iw = Math.max(20.0F, islandW.step(dt, 230.0F, 17.0F));
        float ih = Math.max(12.0F, islandH.step(dt, 230.0F, 17.0F));
        islandAlpha.set(1.0F);
        float ia = clamp01(islandAlpha.step(dt, 180.0F, 22.0F));
        float targetDest = showTarget ? 1.0F : 0.0F;
        islandTargetAnim.set(targetDest);
        float targetMix = islandTargetAnim.step(dt, 250.0F, 17.0F);

        updateLight(KEY_ISLAND, ix, iy, iw, ih, time, dt, 0.7F);
        float angle = glassAngle(KEY_ISLAND, wrapAngle(time * 0.55F + 0.7F));
        float hover = glassHover(KEY_ISLAND);
        float boost = showTarget ? 0.85F : 0.38F;
        RenderUtil.drawHudGlass(ix, iy, iw, ih,
                ih / 2.0F, time, 0.7F, ia, angle,
                Math.max(0.0F, Math.min(1.0F, boost + (1.0F - boost) * hover)));

        float idleAlpha = clamp01(ia * (1.0F - clamp01(targetMix)));
        if (idleAlpha > 0.01F) {
            float startX = ix + (iw - (logoW + restW)) / 2.0F;
            float tyS = iy + (ih - semibold.getHeight()) / 2.0F + 0.6F;
            float tyM = iy + (ih - medium.getHeight()) / 2.0F + 0.6F;
            semibold.drawString(logo, startX, tyS,
                    RenderUtil.withAlpha(Theme.ACCENT_BRIGHT, idleAlpha));
            medium.drawString(restText, startX + logoW, tyM,
                    RenderUtil.withAlpha(Theme.TEXT_SOFT, idleAlpha));
        }

        float targetAlpha = clamp01(ia * targetMix);
        if (targetAlpha > 0.01F && attackTarget != null) {
            float cx = ix + iw / 2.0F;
            float nameW = semibold.getStringWidth(targetName);
            float barH = 4.0F;
            float barY = iy + 5.0F + semibold.getHeight() + 3.0F;
            float barX = ix + 14.0F;
            float barW = Math.max(10.0F, iw - 28.0F);
            float maxHp = Math.max(1.0F, attackTarget.getMaxHealth());
            float frac = clamp01(attackTarget.getHealth() / maxHp);
            targetHealthAnim.set(frac);
            float shownFrac = clamp01(targetHealthAnim.step(dt, 190.0F, 21.0F));
            float lift = (1.0F - clamp01(targetMix)) * 5.0F;
            semibold.drawString(targetName, cx - nameW / 2.0F, iy + 5.0F + lift,
                    RenderUtil.withAlpha(Theme.TEXT, targetAlpha));
            RenderUtil.drawRoundedRect(barX, barY, barW, barH, barH / 2.0F,
                    RenderUtil.withAlpha(0x66000000, targetAlpha));
            if (shownFrac > 0.005F) {
                float fw = Math.max(barH, barW * shownFrac);
                if (fw > barW) {
                    fw = barW;
                }
                RenderUtil.drawRoundedGradientRect(barX, barY, fw, barH, barH / 2.0F,
                        RenderUtil.withAlpha(Theme.ACCENT_BRIGHT, targetAlpha),
                        RenderUtil.withAlpha(Theme.ACCENT, targetAlpha));
            }
        }
        return iy + ih;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Coordinates pill
    // ══════════════════════════════════════════════════════════════════════

    private void drawCoords(float time, float dt, float topY) {
        if (!coords.getValue()) {
            return;
        }
        GuiFont small = Fonts.small();
        if (small == null) {
            return;
        }
        String text = String.format(Locale.ROOT, "XYZ  %.0f  %.0f  %.0f",
                mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
        if (!dynamicIsland.getValue() && fps.getValue()) {
            text = text + "  |  " + currentFps + " FPS";
        }
        float w = small.getStringWidth(text) + 25.0F;
        float h = small.getHeight() + 9.0F;
        float x = scaledW / 2.0F - w / 2.0F;
        float y = topY + 5.0F;

        updateLight(KEY_COORDS, x, y, w, h, time, dt, 1.9F);
        float angle = glassAngle(KEY_COORDS, wrapAngle(time * 0.55F + 1.9F));
        float hover = glassHover(KEY_COORDS);
        RenderUtil.drawHudGlass(x, y, w, h, h / 2.0F, time, 1.9F, 1.0F,
                angle, 0.30F + 0.70F * hover);
        RenderUtil.drawRoundedGradientRect(x + 8.0F, y + (h - 8.0F) / 2.0F,
                2.6F, 8.0F, 1.3F, Theme.ACCENT_BRIGHT, Theme.ACCENT);
        small.drawString(text, x + 15.0F, y + (h - small.getHeight()) / 2.0F + 0.5F,
                Theme.TEXT_SOFT);
    }

    // ══════════════════════════════════════════════════════════════════════
    //  ArrayList
    // ══════════════════════════════════════════════════════════════════════

    private void drawArrayList(float time, float dt) {
        GuiFont semibold = Fonts.semibold();
        GuiFont medium = Fonts.medium();
        List<Module> active = new ArrayList<Module>();
        boolean enabled = arrayList.getValue();
        for (Module module : ModuleManager.getModules()) {
            if (module == this) {
                continue;
            }
            boolean show = enabled && module.isEnabled();
            stepSpring(slideAnim, slideVel, module, show ? 1.0F : 0.0F, 260.0F, 18.0F, dt);
            float next = slideAnim.get(module).floatValue();
            if (show || next > 0.02F) {
                active.add(module);
            }
        }
        if (active.isEmpty()) {
            return;
        }

        final Map<Module, Float> widths = new HashMap<Module, Float>();
        final Map<Module, String> valueLabels = new HashMap<Module, String>();
        for (Module module : active) {
            String value = null;
            if (values.getValue()) {
                for (Setting setting : module.getSettings()) {
                    if (setting instanceof ModeSetting) {
                        value = setting.displayValue();
                        break;
                    }
                }
            }
            valueLabels.put(module, value);
            float nameW = semibold.getStringWidth(module.getName());
            float valW = value == null ? 0.0F : medium.getStringWidth(value) + 6.0F;
            widths.put(module, 22.0F + nameW + valW);
        }
        Collections.sort(active, new Comparator<Module>() {
            @Override
            public int compare(Module a, Module b) {
                return Float.compare(widths.get(b).floatValue(), widths.get(a).floatValue());
            }
        });

        float rowH = 21.0F;
        float gap = 3.0F;
        float topY = 10.0F;
        int index = 0;
        for (Module module : active) {
            float targetY = topY + (float) index * (rowH + gap);
            if (!rowYAnim.containsKey(module)) {
                rowYAnim.put(module, Float.valueOf(targetY));
                rowYVel.put(module, Float.valueOf(0.0F));
            }
            stepSpring(rowYAnim, rowYVel, module, targetY, 300.0F, 21.0F, dt);
            float y = rowYAnim.get(module).floatValue();

            float slide = slideAnim.get(module).floatValue();
            float alpha = clamp01(slide);
            if (alpha > 0.01F) {
                // Springy pop-in from the right with a tiny overshoot.
                float ease = easeOutBack(alpha, 0.55F);
                float w = widths.get(module).floatValue();
                float x = scaledW - 6.0F - w + (1.0F - ease) * (w + 14.0F);
                float phase = 2.6F + (float) index * 0.73F;
                updateLight(module, x, y, w, rowH, time, dt, phase);
                float angle = glassAngle(module, wrapAngle(time * 0.55F + phase));
                float hover = glassHover(module);
                RenderUtil.drawHudGlass(x, y, w, rowH, rowH / 2.0F, time, phase, alpha,
                        angle, 0.30F + 0.70F * hover);
                RenderUtil.drawRoundedGradientRect(x + w - 5.8F, y + 4.5F, 2.6F,
                        rowH - 9.0F, 1.3F,
                        RenderUtil.withAlpha(Theme.ACCENT_BRIGHT, alpha),
                        RenderUtil.withAlpha(Theme.ACCENT, alpha));
                float tx = x + w - 10.0F;
                float nameY = y + (rowH - semibold.getHeight()) / 2.0F + 0.5F;
                String value = valueLabels.get(module);
                if (value != null) {
                    float valueW = medium.getStringWidth(value);
                    tx -= valueW;
                    medium.drawString(value, tx,
                            y + (rowH - medium.getHeight()) / 2.0F + 0.5F,
                            RenderUtil.withAlpha(Theme.ACCENT_SOFT, alpha));
                    tx -= 5.0F;
                }
                String name = module.getName();
                tx -= semibold.getStringWidth(name);
                semibold.drawString(name, tx, nameY,
                        RenderUtil.withAlpha(Theme.TEXT, alpha));
                index++;
            }
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Hotbar stat bars (health / hunger + armor) on glass plates
    // ══════════════════════════════════════════════════════════════════════

    private void drawStatBars(float time, float dt) {
        if (!hotbarBars.getValue()) {
            return;
        }
        float maxHealth = Math.max(1.0F, mc.thePlayer.getMaxHealth());
        float hpTarget = clamp01(mc.thePlayer.getHealth() / maxHealth);
        float foodTarget = clamp01(mc.thePlayer.getFoodStats().getFoodLevel() / 20.0F);
        float armorTarget = clamp01((float) mc.thePlayer.getTotalArmorValue() / 20.0F);

        long now = System.currentTimeMillis();
        if (!barInit) {
            hpFill.snap(hpTarget);
            hpGhost.snap(hpTarget);
            foodFill.snap(foodTarget);
            foodGhost.snap(foodTarget);
            armorFill.snap(armorTarget);
            armorGhost.snap(armorTarget);
            hpGhostHoldUntil = 0L;
            foodGhostHoldUntil = 0L;
            armorGhostHoldUntil = 0L;
            barInit = true;
        }

        // Whole stat-bar cluster springs in from below with a fade.
        barReveal.set(1.0F);
        float reveal = clamp01(barReveal.step(dt, 190.0F, 19.0F));
        if (reveal <= 0.005F) {
            return;
        }

        hpFill.set(hpTarget);
        foodFill.set(foodTarget);
        armorFill.set(armorTarget);
        hpFill.step(dt, 300.0F, 20.0F);
        foodFill.step(dt, 300.0F, 20.0F);
        armorFill.step(dt, 300.0F, 20.0F);
        // Ghost tail: holds for 400 ms after damage, then springs down.
        hpGhostHoldUntil = stepGhost(hpGhost, hpTarget, hpGhostHoldUntil, now, dt);
        foodGhostHoldUntil = stepGhost(foodGhost, foodTarget, foodGhostHoldUntil, now, dt);
        armorGhostHoldUntil = stepGhost(armorGhost, armorTarget, armorGhostHoldUntil, now, dt);

        float hpFillV = clamp01(hpFill.value);
        float hpGhostV = Math.max(hpFillV, clamp01(hpGhost.value));
        float foodFillV = clamp01(foodFill.value);
        float foodGhostV = Math.max(foodFillV, clamp01(foodGhost.value));
        float armorFillV = clamp01(armorFill.value);
        float armorGhostV = Math.max(armorFillV, clamp01(armorGhost.value));

        float halfHotbar = 91.0F;
        float pad = 2.5F;
        float totalW = halfHotbar * 2.0F + pad * 2.0F;
        float left = scaledW / 2.0F - halfHotbar - pad;
        float right = left + totalW;
        float barH = 10.0F;
        float gap = 3.0F;
        float platePad = 3.0F;
        float hotbarTop = scaledH - 22.0F - pad - 3.0F;
        float row1Y = hotbarTop - barH - gap;
        float plate1Y = row1Y - platePad;
        float plate1H = barH + platePad * 2.0F;

        // Slide the whole cluster up into place while fading it in.
        float slide = (1.0F - reveal) * 10.0F;
        GL11.glPushMatrix();
        GL11.glTranslatef(0.0F, slide, 0.0F);

        updateLight(KEY_BAR_ROW1, left - 1.0F, plate1Y, totalW + 2.0F, plate1H,
                time, dt, 4.2F);
        RenderUtil.drawHudGlass(left - 1.0F, plate1Y, totalW + 2.0F, plate1H,
                plate1H / 2.0F, time, 4.2F, reveal,
                glassAngle(KEY_BAR_ROW1, wrapAngle(time * 0.55F + 4.2F)),
                0.28F + 0.72F * glassHover(KEY_BAR_ROW1));

        float innerLeft = left + 2.0F;
        float innerW = totalW - 4.0F;
        float splitGap = 5.0F;
        float halfW = (innerW - splitGap) / 2.0F;
        String hpText = hotbarBarsText.getValue()
                ? buildHpText(mc.thePlayer.getHealth(), maxHealth)
                : null;
        String foodText = hotbarBarsText.getValue()
                ? mc.thePlayer.getFoodStats().getFoodLevel() + "/20"
                : null;
        drawBar(innerLeft, row1Y, halfW, barH, hpFillV, hpGhostV,
                0xA6201214, 0xF2FF5555, 0xE6D42B2B, hpText, reveal);
        drawBar(innerLeft + halfW + splitGap, row1Y, halfW, barH, foodFillV, foodGhostV,
                0xA6241C12, 0xF2E89A45, 0xE6C97C2C, foodText, reveal);

        int armor = mc.thePlayer.getTotalArmorValue();
        if (armor > 0 || armorGhostV > 0.001F) {
            float armorH = 8.0F;
            float row2Y = row1Y - armorH - gap;
            float plate2Y = row2Y - platePad;
            float plate2H = armorH + platePad * 2.0F;
            updateLight(KEY_BAR_ROW2, left - 1.0F, plate2Y, totalW + 2.0F, plate2H,
                    time, dt, 5.1F);
            RenderUtil.drawHudGlass(left - 1.0F, plate2Y, totalW + 2.0F, plate2H,
                    plate2H / 2.0F, time, 5.1F, reveal,
                    glassAngle(KEY_BAR_ROW2, wrapAngle(time * 0.55F + 5.1F)),
                    0.28F + 0.72F * glassHover(KEY_BAR_ROW2));
            String armorText = hotbarBarsText.getValue() ? armor + "/20" : null;
            drawBar(innerLeft, row2Y, innerW, armorH, armorFillV, armorGhostV,
                    0xA60C1626, Theme.ACCENT_BRIGHT, Theme.ACCENT, armorText, reveal);
        }

        GL11.glPopMatrix();
    }

    /** Delayed-ghost spring: holds for 400 ms after damage, snaps up on heal. */
    private static long stepGhost(Spring ghost, float target, long holdUntil,
                                  long now, float dt) {
        if (target >= ghost.target) {
            ghost.set(target);
            holdUntil = 0L;
        } else {
            if (holdUntil == 0L) {
                holdUntil = now + 400L;
            }
            if (now >= holdUntil) {
                ghost.set(target);
            }
        }
        ghost.step(dt, 240.0F, 19.0F);
        return holdUntil;
    }

    private void drawBar(float x, float y, float w, float h, float fill, float ghost,
                         int bgColor, int topColor, int bottomColor, String text,
                         float alpha) {
        float frac = clamp01(fill);
        float gh = Math.max(clamp01(ghost), frac);
        float r = Math.min(h / 2.0F, 3.4F);
        RenderUtil.drawRoundedRect(x, y, w, h, r, RenderUtil.withAlpha(bgColor, alpha));
        if (gh > frac + 0.001F) {
            float gw = Math.max(r * 2.0F, Math.min(w, w * gh));
            int ghostColor = lighten(topColor, 0.55F);
            RenderUtil.drawRoundedRect(x, y, gw, h, r,
                    RenderUtil.withAlpha((ghostColor & 0x00FFFFFF) | 0xFF000000, 0.75F * alpha));
        }
        if (frac > 0.001F) {
            float fw = Math.max(r * 2.0F, Math.min(w, w * frac));
            RenderUtil.drawRoundedGradientRect(x, y, fw, h, Math.min(h / 2.0F, fw / 2.0F),
                    RenderUtil.withAlpha(topColor, alpha),
                    RenderUtil.withAlpha(bottomColor, alpha));
        }
        if (text != null && Fonts.small() != null) {
            GuiFont small = Fonts.small();
            float tw = small.getStringWidth(text);
            small.drawString(text, x + (w - tw) / 2.0F,
                    y + (h - small.getHeight()) / 2.0F + 0.4F,
                    RenderUtil.withAlpha(0xF2FFFFFF, alpha));
        }
    }

    private static String buildHpText(float hp, float maxHp) {
        int hpInt = (int) Math.ceil(hp);
        int maxInt = (int) Math.ceil(maxHp);
        return hpInt + "/" + maxInt;
    }

    private static int lighten(int color, float t) {
        float k = clamp01(t);
        int r = (int) (((color >> 16) & 0xFF) + (255 - ((color >> 16) & 0xFF)) * k);
        int g = (int) (((color >> 8) & 0xFF) + (255 - ((color >> 8) & 0xFF)) * k);
        int b = (int) (((color) & 0xFF) + (255 - ((color) & 0xFF)) * k);
        int a = (color >>> 24) & 0xFF;
        return (a << 24) | (clampByte(r) << 16) | (clampByte(g) << 8) | clampByte(b);
    }

    private static int clampByte(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Pointer-following glass light + helpers
    // ══════════════════════════════════════════════════════════════════════

    private void updateScaledMouse(ScaledResolution scaled) {
        if (mc.displayWidth <= 0 || mc.displayHeight <= 0) {
            mouseX = -1000.0F;
            mouseY = -1000.0F;
            return;
        }
        mouseX = Mouse.getX() * (float) scaled.getScaledWidth() / (float) mc.displayWidth;
        mouseY = (float) scaled.getScaledHeight() - 1.0F
                - Mouse.getY() * (float) scaled.getScaledHeight() / (float) mc.displayHeight;
    }

    private void updateLight(Object key, float x, float y, float w, float h,
                             float time, float dt, float restPhase) {
        boolean hovered = mouseX >= x - 5.0F && mouseX <= x + w + 5.0F
                && mouseY >= y - 5.0F && mouseY <= y + h + 5.0F;
        Float hoverObj = lightHovers.get(key);
        float hover = hoverObj == null ? 0.0F : hoverObj.floatValue();
        hover += ((hovered ? 1.0F : 0.0F) - hover) * Math.min(1.0F, dt * 10.0F);
        lightHovers.put(key, Float.valueOf(hover));

        float target;
        if (hovered && hover > 0.15F) {
            target = (float) Math.atan2(mouseX - (x + w * 0.5F),
                    -(mouseY - (y + h * 0.5F)));
        } else {
            target = wrapAngle(time * 0.55F + restPhase);
        }
        Float angleObj = lightAngles.get(key);
        float current = angleObj == null ? target : wrapAngle(angleObj.floatValue());
        float delta = wrapAngle(target - current);
        current = wrapAngle(current + delta * Math.min(1.0F, dt * 9.0F));
        lightAngles.put(key, Float.valueOf(current));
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
        Float v = lightAngles.get(key);
        return v == null ? fallback : v.floatValue();
    }

    private float glassHover(Object key) {
        Float v = lightHovers.get(key);
        return v == null ? 0.0F : v.floatValue();
    }

    private static float clamp01(float value) {
        return value < 0.0F ? 0.0F : (value > 1.0F ? 1.0F : value);
    }

    /** Back-out ease with configurable overshoot; used for pop-in entries. */
    private static float easeOutBack(float t, float overshoot) {
        float x = clamp01(t) - 1.0F;
        float x2 = x * x;
        return 1.0F + (overshoot + 1.0F) * x2 * x + overshoot * x2;
    }

    /** Damped spring step shared by the ArrayList animation maps. */
    private static void stepSpring(Map<Module, Float> map, Map<Module, Float> velocity,
                                   Module key, float target, float stiffness, float damping,
                                   float dt) {
        Float xObj = map.get(key);
        float x = xObj == null ? target : xObj.floatValue();
        Float vObj = velocity.get(key);
        float v = vObj == null ? 0.0F : vObj.floatValue();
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
