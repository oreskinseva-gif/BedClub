package com.bedclub.module.modules.visual;

import com.bedclub.module.Category;
import com.bedclub.module.Module;
import com.bedclub.module.setting.BoolSetting;
import com.bedclub.module.setting.ModeSetting;
import com.bedclub.module.setting.NumberSetting;
import com.bedclub.util.Theme;
import com.bedclub.util.WorldRender;
import com.bedclub.util.WorldToScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector2f;
import org.lwjgl.util.vector.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ESP ported to BedClub from CrossSine's open-source ESP.kt (GNU GPL v3.0).
 * Modes: Box, OtherBox, 2D, Real2D, CSGO, CSGO-Old, Outline, HealthLine.
 */
public class ESP extends Module {
    private static final int[] LEGACY_COLORS = {
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
    };
    private static final int[] CORNER_SIGNS = {-1, 1};
    private static final int[] CORNER_SIGNS_Y = {-1, 1};
    private static final int[] CORNER_SIGNS_Z = {-1, 1};

    private final ModeSetting mode = add(new ModeSetting("Mode", "Outline",
            "Box", "OtherBox", "2D", "Real2D", "CSGO", "CSGO-Old", "Outline", "HealthLine"));
    private final NumberSetting outlineWidth = add(new NumberSetting("Outline Width", 3.0D, 0.5D, 5.0D, 0.5D, "", 1));
    private final BoolSetting csgoDirectLine = add(new BoolSetting("CSGO DirectLine", false));
    private final BoolSetting csgoShowHealth = add(new BoolSetting("CSGO Show Health", true));
    private final BoolSetting csgoShowHeldItem = add(new BoolSetting("CSGO Show Held Item", true));
    private final BoolSetting csgoShowName = add(new BoolSetting("CSGO Show Name", true));
    private final NumberSetting csgoWidth = add(new NumberSetting("CSGO-Old Width", 2.0D, 0.5D, 5.0D, 0.5D, "", 1));
    private final ModeSetting colorMode = add(new ModeSetting("Color Mode", "Theme",
            "Theme", "Name", "Armor", "Custom"));
    private final ModeSetting color = add(new ModeSetting("Color", "Theme",
            "Theme", "White", "Red", "Green", "Cyan", "Health", "Rainbow"));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", true));
    private final BoolSetting invisible = add(new BoolSetting("Invisible", true));
    private final NumberSetting range = add(new NumberSetting("Range", 64.0D, 8.0D, 256.0D, 8.0D));

    private static final class Target {
        EntityLivingBase entity;
        double minX;
        double minY;
        double minZ;
        double maxX;
        double maxY;
        double maxZ;
        int rgb;
    }

    private static final class Rect {
        float left;
        float top;
        float right;
        float bottom;
        Target target;
    }

    public ESP() {
        super("ESP", "CrossSine ESP: Box, 2D, CSGO, Outline, HealthLine and more.", Category.RENDER);
    }

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        if (!isEnabled() || mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        RenderManager renderManager = mc.getRenderManager();
        if (renderManager == null) {
            return;
        }
        List<Target> targets = collectTargets(event.partialTicks, renderManager);
        if (targets.isEmpty()) {
            return;
        }
        String current = mode.getValue();
        if (isScreenMode(current)) {
            drawScreenModes(targets, current, renderManager);
        } else {
            drawWorldModes(targets, current, renderManager, event.partialTicks);
        }
    }

    private boolean isScreenMode(String current) {
        return "2D".equals(current) || "Real2D".equals(current) || "CSGO".equals(current)
                || "CSGO-Old".equals(current);
    }

    private List<Target> collectTargets(float partialTicks, RenderManager renderManager) {
        List<Target> targets = new ArrayList<Target>();
        double maxDistance = range.getValue();
        double maxDistanceSq = maxDistance * maxDistance;
        long now = System.currentTimeMillis();
        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase)) {
                continue;
            }
            EntityLivingBase living = (EntityLivingBase) entity;
            if (living == mc.thePlayer || living == mc.getRenderViewEntity()
                    || living.isDead || living.getHealth() <= 0.0F) {
                continue;
            }
            if (living instanceof EntityPlayer) {
                if (!players.getValue()) {
                    continue;
                }
            } else if (!mobs.getValue()) {
                continue;
            }
            if (living.isInvisible() && !invisible.getValue()) {
                continue;
            }
            double distanceSq = mc.thePlayer.getDistanceSqToEntity(living);
            if (distanceSq > maxDistanceSq) {
                continue;
            }

            double x = interpolate(living.lastTickPosX, living.posX, partialTicks);
            double y = interpolate(living.lastTickPosY, living.posY, partialTicks);
            double z = interpolate(living.lastTickPosZ, living.posZ, partialTicks);
            double offsetX = x - living.posX;
            double offsetY = y - living.posY;
            double offsetZ = z - living.posZ;

            Target target = new Target();
            target.entity = living;
            target.minX = living.getEntityBoundingBox().minX + offsetX - 0.05D;
            target.minY = living.getEntityBoundingBox().minY + offsetY;
            target.minZ = living.getEntityBoundingBox().minZ + offsetZ - 0.05D;
            target.maxX = living.getEntityBoundingBox().maxX + offsetX + 0.05D;
            target.maxY = living.getEntityBoundingBox().maxY + offsetY + 0.15D;
            target.maxZ = living.getEntityBoundingBox().maxZ + offsetZ + 0.05D;
            target.rgb = resolveColor(living, now, entity.getEntityId());
            targets.add(target);
        }
        return targets;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  3D modes: Box, OtherBox, Outline, HealthLine
    // ══════════════════════════════════════════════════════════════════════

    private void drawWorldModes(List<Target> targets, String current, RenderManager renderManager,
                                float partialTicks) {
        if ("HealthLine".equals(current)) {
            drawHealthLines(targets, renderManager, partialTicks);
            return;
        }

        float width = (float) outlineWidth.getValue();
        WorldRender.begin(true, true);
        try {
            for (Target target : targets) {
                int outline = 0xFF000000 | target.rgb;
                if ("Box".equals(current)) {
                    int fill = (34 << 24) | target.rgb;
                    drawBoxRotated(target, outline, fill, width, true, true);
                } else if ("OtherBox".equals(current)) {
                    int fill = (60 << 24) | target.rgb;
                    drawBoxRotated(target, outline, fill, width, false, true);
                } else if ("Outline".equals(current)) {
                    drawBoxRotated(target, outline, 0, width, true, false);
                }
            }
        } finally {
            WorldRender.end();
        }
    }

    private void drawBoxRotated(Target target, int outlineColor, int fillColor, float width,
                                boolean outline, boolean fill) {
        GL11.glPushMatrix();
        if (target.entity != null) {
            double x = (target.minX + target.maxX) * 0.5D;
            double z = (target.minZ + target.maxZ) * 0.5D;
            // Rotate the box around the entity, like CrossSine does.
            GL11.glTranslated(x, target.minY, z);
            GL11.glRotated(-target.entity.rotationYaw, 0.0D, 1.0D, 0.0D);
            GL11.glTranslated(-x, -target.minY, -z);
        }
        if (fill && fillColor != 0) {
            WorldRender.solidBox(target.minX, target.minY, target.minZ,
                    target.maxX, target.maxY, target.maxZ, fillColor);
        }
        if (outline) {
            WorldRender.box(target.minX, target.minY, target.minZ,
                    target.maxX, target.maxY, target.maxZ, outlineColor, width);
        }
        GL11.glPopMatrix();
    }

    private void drawHealthLines(List<Target> targets, RenderManager renderManager, float partialTicks) {
        double cameraX = renderManager.viewerPosX;
        double cameraY = renderManager.viewerPosY;
        double cameraZ = renderManager.viewerPosZ;
        double viewYaw = renderManager.playerViewY;

        WorldRender.beginRaw(true, false);
        try {
            for (Target target : targets) {
                EntityLivingBase entity = target.entity;
                if (entity == null) {
                    continue;
                }
                double x = interpolate(entity.lastTickPosX, entity.posX, partialTicks) - cameraX;
                double y = interpolate(entity.lastTickPosY, entity.posY, partialTicks) - cameraY - 0.2D;
                double z = interpolate(entity.lastTickPosZ, entity.posZ, partialTicks) - cameraZ;
                float ratio = clamp(entity.getHealth() / Math.max(1.0F, entity.getMaxHealth()), 0.0F, 1.0F);
                int healthColor = healthColor(ratio);

                GL11.glPushMatrix();
                GL11.glTranslated(x, y, z);
                GL11.glRotated(-viewYaw, 0.0D, 1.0D, 0.0D);
                GL11.glScalef(0.03F, 0.03F, 0.03F);
                // Black frame, gray background, colored health fill (same proportions as CrossSine).
                WorldRender.quad(21.0D, -1.0D, 0.0D, 26.0D, -1.0D, 0.0D,
                        26.0D, 75.0D, 0.0D, 21.0D, 75.0D, 0.0D, 0xFF000000);
                WorldRender.quad(22.0D, 0.0D, 0.0D, 25.0D, 0.0D, 0.0D,
                        25.0D, 74.0D, 0.0D, 22.0D, 74.0D, 0.0D, 0xFF404040);
                if (ratio > 0.0F) {
                    double top = 74.0D * ratio;
                    WorldRender.quad(22.0D, 0.0D, 0.0D, 25.0D, 0.0D, 0.0D,
                            25.0D, top, 0.0D, 22.0D, top, 0.0D, healthColor);
                }
                GL11.glPopMatrix();
            }
        } finally {
            WorldRender.end();
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Screen-space modes: 2D, Real2D, CSGO, CSGO-Old
    // ══════════════════════════════════════════════════════════════════════

    private void drawScreenModes(List<Target> targets, String current, RenderManager renderManager) {
        Matrix4f view = WorldToScreen.getMatrix(GL11.GL_MODELVIEW_MATRIX);
        Matrix4f projection = WorldToScreen.getMatrix(GL11.GL_PROJECTION_MATRIX);
        int displayWidth = mc.displayWidth;
        int displayHeight = mc.displayHeight;
        ScaledResolution resolution = new ScaledResolution(mc);
        float factor = (float) resolution.getScaleFactor();
        float screenW = resolution.getScaledWidth();
        float screenH = resolution.getScaledHeight();

        List<Rect> rects = new ArrayList<Rect>();
        for (Target target : targets) {
            float minX = Float.MAX_VALUE;
            float minY = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE;
            float maxY = -Float.MAX_VALUE;
            int projected = 0;
            for (int ix = 0; ix < 2; ix++) {
                double px = (ix == 0 ? target.minX : target.maxX) - renderManager.viewerPosX;
                for (int iy = 0; iy < 2; iy++) {
                    double py = (iy == 0 ? target.minY : target.maxY) - renderManager.viewerPosY;
                    for (int iz = 0; iz < 2; iz++) {
                        double pz = (iz == 0 ? target.minZ : target.maxZ) - renderManager.viewerPosZ;
                        Vector2f point = WorldToScreen.worldToScreen(
                                new Vector3f((float) px, (float) py, (float) pz),
                                view, projection, displayWidth, displayHeight);
                        if (point == null) {
                            continue;
                        }
                        projected++;
                        minX = Math.min(minX, point.x);
                        minY = Math.min(minY, point.y);
                        maxX = Math.max(maxX, point.x);
                        maxY = Math.max(maxY, point.y);
                    }
                }
            }
            if (projected < 2 || maxX < 0.0F || maxY < 0.0F || minX > displayWidth || minY > displayHeight) {
                continue;
            }
            Rect rect = new Rect();
            rect.left = minX / factor;
            rect.top = minY / factor;
            rect.right = maxX / factor;
            rect.bottom = maxY / factor;
            rect.target = target;
            // Clamp only to sane bounds; the OpenGL viewport clips the rest.
            if (rect.right - rect.left < 1.0F || rect.bottom - rect.top < 2.0F) {
                continue;
            }
            rects.add(rect);
        }
        if (rects.isEmpty()) {
            return;
        }

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glOrtho(0.0D, screenW, screenH, 0.0D, -1.0D, 1.0D);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_LIGHTING);
        try {
            for (Rect rect : rects) {
                if ("Real2D".equals(current)) {
                    drawReal2D(rect);
                } else if ("CSGO".equals(current)) {
                    drawCsgo(rect);
                } else if ("CSGO-Old".equals(current)) {
                    drawCsgoOld(rect);
                } else {
                    draw2D(rect);
                }
            }
        } finally {
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private void drawReal2D(Rect rect) {
        int color = 0xFF000000 | rect.target.rgb;
        fillRect(rect.left - 1.0F, rect.top - 1.0F, rect.left, rect.bottom, color);
        fillRect(rect.right, rect.top - 1.0F, rect.right + 1.0F, rect.bottom + 1.0F, color);
        fillRect(rect.left - 1.0F, rect.bottom, rect.right, rect.bottom + 1.0F, color);
        fillRect(rect.left - 1.0F, rect.top - 1.0F, rect.right, rect.top, color);
    }

    private void draw2D(Rect rect) {
        int color = 0xFF000000 | rect.target.rgb;
        float w = rect.right - rect.left;
        float h = rect.bottom - rect.top;
        fillRect(rect.left, rect.top, rect.right, rect.bottom, (30 << 24) | rect.target.rgb);

        float lenX = Math.max(2.0F, w * 0.22F);
        float lenY = Math.max(2.0F, h * 0.22F);
        float thickness = 1.2F;
        // Four corner brackets.
        lineRect(rect.left, rect.top, rect.left + lenX, rect.top + thickness, color);
        lineRect(rect.left, rect.top, rect.left + thickness, rect.top + lenY, color);
        lineRect(rect.right - lenX, rect.top, rect.right, rect.top + thickness, color);
        lineRect(rect.right - thickness, rect.top, rect.right, rect.top + lenY, color);
        lineRect(rect.left, rect.bottom - thickness, rect.left + lenX, rect.bottom, color);
        lineRect(rect.left, rect.bottom - lenY, rect.left + thickness, rect.bottom, color);
        lineRect(rect.right - lenX, rect.bottom - thickness, rect.right, rect.bottom, color);
        lineRect(rect.right - thickness, rect.bottom - lenY, rect.right, rect.bottom, color);

        // Health bar under the box.
        float ratio = healthRatio(rect.target.entity);
        float barTop = rect.bottom + 2.0F;
        fillRect(rect.left, barTop, rect.right, barTop + 2.0F, 0xB0000000);
        fillRect(rect.left, barTop, rect.left + w * ratio, barTop + 2.0F, 0xFF000000 | healthColor(ratio));
    }

    private void drawCsgo(Rect rect) {
        int color = 0xFF000000 | rect.target.rgb;
        float w = rect.right - rect.left;
        float h = rect.bottom - rect.top;
        if (csgoDirectLine.getValue()) {
            fillRect(rect.left, rect.top, rect.left + 1.0F, rect.bottom, color);
            fillRect(rect.right - 1.0F, rect.top, rect.right, rect.bottom, color);
            fillRect(rect.left, rect.top, rect.right, rect.top + 1.0F, color);
            fillRect(rect.left, rect.bottom - 1.0F, rect.right, rect.bottom, color);
        } else {
            float distX = w / 3.0F;
            float distY = h / 3.0F;
            float t = 1.2F;
            // Top-left bracket.
            fillRect(rect.left, rect.top, rect.left + t, rect.top + distY, color);
            fillRect(rect.left, rect.top, rect.left + distX, rect.top + t, color);
            // Bottom-left bracket.
            fillRect(rect.left, rect.bottom - distY, rect.left + t, rect.bottom, color);
            fillRect(rect.left, rect.bottom - t, rect.left + distX, rect.bottom, color);
            // Top-right bracket.
            fillRect(rect.right - t, rect.top, rect.right, rect.top + distY, color);
            fillRect(rect.right - distX, rect.top, rect.right, rect.top + t, color);
            // Bottom-right bracket.
            fillRect(rect.right - t, rect.bottom - distY, rect.right, rect.bottom, color);
            fillRect(rect.right - distX, rect.bottom - t, rect.right, rect.bottom, color);
        }

        float ratio = healthRatio(rect.target.entity);
        if (csgoShowHealth.getValue()) {
            float barHeight = h * ratio;
            fillRect(rect.right + 2.0F, rect.top, rect.right + 4.0F, rect.bottom, 0xA0000000);
            fillRect(rect.right + 2.0F, rect.bottom - barHeight, rect.right + 4.0F, rect.bottom,
                    0xFF000000 | healthColor(ratio));
            String healthText = String.format(Locale.ROOT, "%.1f", rect.target.entity.getHealth());
            drawText(healthText, rect.right + 5.0F, rect.bottom - barHeight, 0xFFFFFF, false);
        }
        EntityLivingBase entity = rect.target.entity;
        if (csgoShowHeldItem.getValue() && entity.getHeldItem() != null) {
            String heldName = entity.getHeldItem().getDisplayName();
            drawText(heldName, (rect.left + rect.right) * 0.5F, rect.bottom + 2.0F, 0xFFFFFF, true);
        }
        if (csgoShowName.getValue()) {
            String name = entity.getDisplayName().getFormattedText();
            drawText(name, (rect.left + rect.right) * 0.5F, rect.top - 12.0F, 0xFFFFFF, true);
        }
    }

    private void drawCsgoOld(Rect rect) {
        int color = 0xFF000000 | rect.target.rgb;
        float h = rect.bottom - rect.top;
        float width = (float) csgoWidth.getValue() * Math.max(1.0F, h / 50.0F);
        // Four border strips (CrossSine CSGO-Old style).
        fillRect(rect.left - width, rect.top - width, rect.left, rect.bottom, color);
        fillRect(rect.right, rect.top - width, rect.right + width, rect.bottom + width, color);
        fillRect(rect.left - width, rect.bottom, rect.right, rect.bottom + width, color);
        fillRect(rect.left - width, rect.top - width, rect.right, rect.top, color);

        float ratio = healthRatio(rect.target.entity);
        float innerTop = rect.top;
        float innerBottom = rect.bottom + width;
        float innerHeight = innerBottom - innerTop;
        float barLeft = rect.left - width * 3.0F;
        float barRight = rect.left - width * 2.0F;
        fillRect(barLeft, innerTop, barRight, innerBottom, 0xFF808080);
        float hpHeight = innerHeight * ratio;
        fillRect(barLeft, innerBottom - hpHeight, barRight, innerBottom, 0xFF000000 | healthColor(ratio));
    }

    private void drawText(String text, float x, float y, int rgb, boolean centered) {
        if (text == null || text.isEmpty()) {
            return;
        }
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        float drawX = centered ? x - mc.fontRendererObj.getStringWidth(text) / 2.0F : x;
        mc.fontRendererObj.drawStringWithShadow(text, drawX, y, 0xFF000000 | (rgb & 0xFFFFFF));
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void fillRect(float left, float top, float right, float bottom, int argb) {
        if (right <= left || bottom <= top) {
            return;
        }
        float a = ((argb >>> 24) & 255) / 255.0F;
        float r = ((argb >>> 16) & 255) / 255.0F;
        float g = ((argb >>> 8) & 255) / 255.0F;
        float b = (argb & 255) / 255.0F;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(r, g, b, a);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(left, bottom);
        GL11.glVertex2f(right, bottom);
        GL11.glVertex2f(right, top);
        GL11.glVertex2f(left, top);
        GL11.glEnd();
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void lineRect(float left, float top, float right, float bottom, int argb) {
        fillRect(left, top, right, bottom, argb);
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Colours
    // ══════════════════════════════════════════════════════════════════════

    private int resolveColor(EntityLivingBase entity, long now, int entityId) {
        if (entity.hurtTime > 0) {
            return 0xFF3030;
        }
        String modeName = colorMode.getValue();
        if ("Name".equals(modeName)) {
            int named = colorFromName(entity);
            if (named >= 0) {
                return named;
            }
            return customColor(entity, now, entityId);
        }
        if ("Armor".equals(modeName)) {
            if (entity instanceof EntityPlayer) {
                ItemStack head = ((EntityPlayer) entity).inventory.armorInventory[3];
                if (head != null && head.getItem() instanceof ItemArmor) {
                    int armorColor = ((ItemArmor) head.getItem()).getColor(head);
                    if (armorColor >= 0) {
                        return armorColor & 0xFFFFFF;
                    }
                }
            }
            return customColor(entity, now, entityId);
        }
        if ("Custom".equals(modeName)) {
            return customColor(entity, now, entityId);
        }
        // Theme: neutral white glass, matching the menu.
        return 0xFFFFFF;
    }

    private int customColor(EntityLivingBase entity, long now, int entityId) {
        String colorName = color.getValue();
        if ("White".equals(colorName)) {
            return 0xFFFFFF;
        }
        if ("Red".equals(colorName)) {
            return 0xFF4848;
        }
        if ("Green".equals(colorName)) {
            return 0x56F080;
        }
        if ("Cyan".equals(colorName)) {
            return 0x46DCFF;
        }
        if ("Health".equals(colorName)) {
            return healthColor(healthRatio(entity)) & 0xFFFFFF;
        }
        if ("Rainbow".equals(colorName)) {
            float hue = ((now % 3600L) / 3600.0F + (float) (entityId & 15) * 0.0625F) % 1.0F;
            return hsvToRgb(hue, 0.72F, 1.0F);
        }
        return 0xFFFFFF;
    }

    private int colorFromName(EntityLivingBase entity) {
        if (entity.getDisplayName() == null) {
            return -1;
        }
        String text = entity.getDisplayName().getFormattedText();
        for (int i = 0; i + 1 < text.length(); i++) {
            if (text.charAt(i) != '\u00a7') {
                continue;
            }
            char code = Character.toLowerCase(text.charAt(i + 1));
            if (code >= '0' && code <= '9') {
                return LEGACY_COLORS[code - '0'];
            }
            if (code >= 'a' && code <= 'f') {
                return LEGACY_COLORS[10 + (code - 'a')];
            }
        }
        return -1;
    }

    private float healthRatio(EntityLivingBase entity) {
        if (entity == null) {
            return 1.0F;
        }
        return clamp(entity.getHealth() / Math.max(1.0F, entity.getMaxHealth()), 0.0F, 1.0F);
    }

    private int healthColor(float ratio) {
        float r = clamp(ratio, 0.0F, 1.0F);
        int red = (int) (255.0F * (1.0F - r));
        int green = (int) (255.0F * r);
        return (red << 16) | (green << 8);
    }

    private static int hsvToRgb(float hue, float saturation, float value) {
        float h = (hue % 1.0F + 1.0F) % 1.0F * 6.0F;
        int sector = (int) Math.floor(h);
        float f = h - sector;
        float p = value * (1.0F - saturation);
        float q = value * (1.0F - saturation * f);
        float t = value * (1.0F - saturation * (1.0F - f));
        switch (sector % 6) {
            case 0:
                return rgbInt(value, t, p);
            case 1:
                return rgbInt(q, value, p);
            case 2:
                return rgbInt(p, value, t);
            case 3:
                return rgbInt(p, q, value);
            case 4:
                return rgbInt(t, p, value);
            default:
                return rgbInt(value, p, q);
        }
    }

    private static int rgbInt(float r, float g, float b) {
        int rr = Math.min(255, Math.max(0, (int) (r * 255.0F)));
        int gg = Math.min(255, Math.max(0, (int) (g * 255.0F)));
        int bb = Math.min(255, Math.max(0, (int) (b * 255.0F)));
        return (rr << 16) | (gg << 8) | bb;
    }

    private static float clamp(float value, float min, float max) {
        return value < min ? min : (value > max ? max : value);
    }

    private static double interpolate(double previous, double current, float partialTicks) {
        return previous + (current - previous) * (double) partialTicks;
    }
}
