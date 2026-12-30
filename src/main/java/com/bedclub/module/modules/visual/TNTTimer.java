package com.bedclub.module.modules.visual;

import com.bedclub.module.Category;
import com.bedclub.module.Module;
import com.bedclub.module.setting.BoolSetting;
import com.bedclub.module.setting.NumberSetting;
import com.bedclub.util.Fonts;
import com.bedclub.util.GuiFont;
import com.bedclub.util.RenderUtil;
import com.bedclub.util.Theme;
import com.bedclub.util.WorldRender;
import com.bedclub.util.WorldToScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityTNTPrimed;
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
 * TNT Timer — shows a box around every primed TNT entity and its remaining
 * fuse time above it. Made for BedClub (not ported from another client).
 */
public class TNTTimer extends Module {
    /** Vanilla TNT fuse length in ticks (4 seconds). */
    private static final int MAX_FUSE_TICKS = 80;

    private final NumberSetting range = add(new NumberSetting("Range", 64.0D, 8.0D, 160.0D, 8.0D));
    private final BoolSetting box = add(new BoolSetting("Box", true));
    private final BoolSetting fill = add(new BoolSetting("Fill", true));
    private final BoolSetting timer = add(new BoolSetting("Timer", true));

    private static final class Marker {
        double x;
        double y;
        double z;
        float seconds;
        boolean urgent;
    }

    private static final class Label {
        float x;
        float y;
        String text;
        boolean urgent;
    }

    public TNTTimer() {
        super("TNT Timer", "Shows primed TNT boxes and their fuse countdown.", Category.RENDER);
    }

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        if (!isEnabled() || mc.theWorld == null || mc.thePlayer == null) {
            return;
        }
        RenderManager renderManager = mc.getRenderManager();
        if (renderManager == null) {
            return;
        }
        List<Marker> markers = collect(event.partialTicks);
        if (markers.isEmpty()) {
            return;
        }

        long time = System.currentTimeMillis();
        boolean flashOn = ((time / 110L) & 1L) == 0L;

        if (box.getValue()) {
            float width = 1.8F;
            WorldRender.begin(true, true);
            try {
                for (Marker marker : markers) {
                    int rgb = marker.urgent
                            ? (flashOn ? 0xFF4D4D : 0xFFFFFF)
                            : 0xFFFFFF;
                    int outline = 0xE6000000 | rgb;
                    int fillColor = (marker.urgent ? (flashOn ? 60 : 40) : 48) << 24 | rgb;
                    double half = 0.49D;
                    if (fill.getValue()) {
                        WorldRender.solidBox(marker.x - half, marker.y, marker.z - half,
                                marker.x + half, marker.y + 0.98D, marker.z + half, fillColor);
                    }
                    WorldRender.box(marker.x - half, marker.y, marker.z - half,
                            marker.x + half, marker.y + 0.98D, marker.z + half, outline, width);
                }
            } finally {
                WorldRender.end();
            }
        }

        if (timer.getValue()) {
            drawLabels(markers, renderManager);
        }
    }

    private List<Marker> collect(float partialTicks) {
        List<Marker> markers = new ArrayList<Marker>();
        double maxDistance = range.getValue();
        double maxDistanceSq = maxDistance * maxDistance;
        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityTNTPrimed)) {
                continue;
            }
            EntityTNTPrimed tnt = (EntityTNTPrimed) entity;
            if (tnt.isDead) {
                continue;
            }
            if (mc.thePlayer.getDistanceSqToEntity(tnt) > maxDistanceSq) {
                continue;
            }
            Marker marker = new Marker();
            marker.x = tnt.lastTickPosX + (tnt.posX - tnt.lastTickPosX) * partialTicks;
            marker.y = tnt.lastTickPosY + (tnt.posY - tnt.lastTickPosY) * partialTicks;
            marker.z = tnt.lastTickPosZ + (tnt.posZ - tnt.lastTickPosZ) * partialTicks;
            int remainingTicks = Math.max(0, MAX_FUSE_TICKS - tnt.ticksExisted);
            marker.seconds = remainingTicks / 20.0F;
            marker.urgent = marker.seconds <= 1.5F;
            markers.add(marker);
        }
        return markers;
    }

    private void drawLabels(List<Marker> markers, RenderManager renderManager) {
        Matrix4f view = WorldToScreen.getMatrix(GL11.GL_MODELVIEW_MATRIX);
        Matrix4f projection = WorldToScreen.getMatrix(GL11.GL_PROJECTION_MATRIX);
        ScaledResolution resolution = new ScaledResolution(mc);
        float factor = (float) resolution.getScaleFactor();
        float screenW = resolution.getScaledWidth();
        float screenH = resolution.getScaledHeight();
        int displayWidth = mc.displayWidth;
        int displayHeight = mc.displayHeight;
        double viewerX = renderManager.viewerPosX;
        double viewerY = renderManager.viewerPosY;
        double viewerZ = renderManager.viewerPosZ;

        List<Label> labels = new ArrayList<Label>();
        for (Marker marker : markers) {
            Vector2f point = WorldToScreen.worldToScreen(
                    new Vector3f((float) (marker.x - viewerX),
                            (float) (marker.y + 1.25D - viewerY),
                            (float) (marker.z - viewerZ)),
                    view, projection, displayWidth, displayHeight);
            if (point == null) {
                continue;
            }
            float guiX = point.x / factor;
            float guiY = point.y / factor;
            if (guiX < -80.0F || guiX > screenW + 80.0F
                    || guiY < -40.0F || guiY > screenH + 80.0F) {
                continue;
            }
            Label label = new Label();
            label.x = guiX;
            label.y = guiY;
            label.text = String.format(Locale.ROOT, "TNT %.1fs", Math.max(0.0F, marker.seconds));
            label.urgent = marker.urgent;
            labels.add(label);
        }
        if (labels.isEmpty()) {
            return;
        }

        Fonts.init(mc.fontRendererObj);
        GuiFont font = Fonts.semibold();
        if (font == null) {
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
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);

            long time = System.currentTimeMillis();
            boolean flashOn = ((time / 110L) & 1L) == 0L;
            for (Label label : labels) {
                float textW = font.getStringWidth(label.text);
                float boxW = textW + 12.0F;
                float boxH = font.getHeight() + 5.0F;
                float bx = RenderUtil.clamp(label.x - boxW / 2.0F, 2.0F, screenW - boxW - 2.0F);
                float by = label.y - boxH - 3.0F;
                if (by < 2.0F) {
                    by = label.y + 4.0F;
                }
                int rgb = label.urgent
                        ? (flashOn ? 0xFF4D4D : 0xFFFFFF)
                        : 0xFFFFFF;
                RenderUtil.drawRoundedGradientRect(bx, by, boxW, boxH, 5.0F,
                        0xE02A2E34, 0xE00E1014);
                RenderUtil.drawRoundedRect(bx + 2.0F, by + 2.0F, 2.0F, boxH - 4.0F, 1.0F, 0xFF000000 | rgb);
                RenderUtil.drawRoundedOutline(bx + 0.5F, by + 0.5F, boxW - 1.0F, boxH - 1.0F,
                        3.5F, 0x99000000 | rgb, 1.0F);
                font.drawString(label.text, bx + 7.0F,
                        by + (boxH - font.getHeight()) / 2.0F + 0.5F, 0xFF000000 | rgb);
            }
        } finally {
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }
}
