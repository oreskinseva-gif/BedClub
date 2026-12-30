package com.bedclub.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import org.lwjgl.opengl.GL11;

/**
 * Lightweight world-space shape renderer shared by visual modules.
 * Uses immediate-mode GL_QUADS / GL_LINES only (no triangle fans, which are
 * unreliable on mobile GL translators) and restores every GL attribute and
 * the model-view matrix on exit.
 */
public final class WorldRender {
    private WorldRender() {
    }

    /** Starts camera-relative world rendering (world coordinates can be used directly). */
    public static void begin(boolean throughWalls, boolean smooth) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        RenderManager rm = Minecraft.getMinecraft().getRenderManager();
        GL11.glTranslated(-rm.viewerPosX, -rm.viewerPosY, -rm.viewerPosZ);
        prepare(throughWalls, smooth);
    }

    /** Starts rendering in the current camera-relative space without shifting by camera position. */
    public static void beginRaw(boolean throughWalls, boolean smooth) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        prepare(throughWalls, smooth);
    }

    private static void prepare(boolean throughWalls, boolean smooth) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        if (throughWalls) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        } else {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
        }
        GL11.glDepthMask(false);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_FOG);
        if (smooth) {
            GL11.glEnable(GL11.GL_LINE_SMOOTH);
            GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);
        } else {
            GL11.glDisable(GL11.GL_LINE_SMOOTH);
        }
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glLineWidth(1.0F);
    }

    public static void end() {
        GL11.glLineWidth(1.0F);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    public static void color(int argb) {
        float a = ((argb >>> 24) & 255) / 255.0F;
        float r = ((argb >>> 16) & 255) / 255.0F;
        float g = ((argb >>> 8) & 255) / 255.0F;
        float b = (argb & 255) / 255.0F;
        GL11.glColor4f(r, g, b, a);
    }

    public static void quad(double x1, double y1, double z1, double x2, double y2, double z2,
                            double x3, double y3, double z3, double x4, double y4, double z4,
                            int c1, int c2, int c3, int c4) {
        GL11.glBegin(GL11.GL_QUADS);
        color(c1);
        GL11.glVertex3d(x1, y1, z1);
        color(c2);
        GL11.glVertex3d(x2, y2, z2);
        color(c3);
        GL11.glVertex3d(x3, y3, z3);
        color(c4);
        GL11.glVertex3d(x4, y4, z4);
        GL11.glEnd();
    }

    public static void quad(double x1, double y1, double z1, double x2, double y2, double z2,
                            double x3, double y3, double z3, double x4, double y4, double z4,
                            int color) {
        quad(x1, y1, z1, x2, y2, z2, x3, y3, z3, x4, y4, z4, color, color, color, color);
    }

    public static void line(double x1, double y1, double z1, double x2, double y2, double z2,
                            int c1, int c2, float width) {
        GL11.glLineWidth(width);
        GL11.glBegin(GL11.GL_LINES);
        color(c1);
        GL11.glVertex3d(x1, y1, z1);
        color(c2);
        GL11.glVertex3d(x2, y2, z2);
        GL11.glEnd();
    }

    public static void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
                           int color, float width) {
        GL11.glLineWidth(width);
        GL11.glBegin(GL11.GL_LINES);
        color(color);
        edge(minX, minY, minZ, maxX, minY, minZ);
        edge(maxX, minY, minZ, maxX, minY, maxZ);
        edge(maxX, minY, maxZ, minX, minY, maxZ);
        edge(minX, minY, maxZ, minX, minY, minZ);
        edge(minX, maxY, minZ, maxX, maxY, minZ);
        edge(maxX, maxY, minZ, maxX, maxY, maxZ);
        edge(maxX, maxY, maxZ, minX, maxY, maxZ);
        edge(minX, maxY, maxZ, minX, maxY, minZ);
        edge(minX, minY, minZ, minX, maxY, minZ);
        edge(maxX, minY, minZ, maxX, maxY, minZ);
        edge(maxX, minY, maxZ, maxX, maxY, maxZ);
        edge(minX, minY, maxZ, minX, maxY, maxZ);
        GL11.glEnd();
    }

    private static void edge(double x1, double y1, double z1, double x2, double y2, double z2) {
        GL11.glVertex3d(x1, y1, z1);
        GL11.glVertex3d(x2, y2, z2);
    }

    public static void solidBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
                                int color) {
        // Bottom
        quad(minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ, color);
        // Top
        quad(minX, maxY, minZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, color);
        // North / South
        quad(minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ, maxX, minY, minZ, color);
        quad(minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ, color);
        // West / East
        quad(minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ, color);
        quad(maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, maxX, minY, maxZ, color);
    }

    /** Horizontal glowing ring. */
    public static void ring(double cx, double cy, double cz, double radius, int color, float width, int segments) {
        ringGradient(cx, cy, cz, radius, color, color, width, segments, 0.0F);
    }

    public static void ringGradient(double cx, double cy, double cz, double radius,
                                    int c1, int c2, float width, int segments, float startAngle) {
        int n = Math.max(6, segments);
        GL11.glLineWidth(width);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i < n; i++) {
            float t = (float) i / (float) n;
            double angle = startAngle + Math.PI * 2.0D * t;
            color(RenderUtil.mixColor(c1, c2, t));
            GL11.glVertex3d(cx + Math.cos(angle) * radius, cy, cz + Math.sin(angle) * radius);
        }
        GL11.glEnd();
    }

    /** Ring tilted around the X axis (tilt and spin in radians). */
    public static void tiltedRing(double cx, double cy, double cz, double radius,
                                  double tilt, double spin, int c1, int c2, float width, int segments) {
        int n = Math.max(6, segments);
        GL11.glLineWidth(width);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i < n; i++) {
            float t = (float) i / (float) n;
            double angle = Math.PI * 2.0D * t;
            double x0 = Math.cos(angle) * radius;
            double z0 = Math.sin(angle) * radius;
            double y1 = -z0 * Math.sin(tilt);
            double z1 = z0 * Math.cos(tilt);
            double x2 = x0 * Math.cos(spin) + z1 * Math.sin(spin);
            double z2 = -x0 * Math.sin(spin) + z1 * Math.cos(spin);
            color(RenderUtil.mixColor(c1, c2, t));
            GL11.glVertex3d(cx + x2, cy + y1, cz + z2);
        }
        GL11.glEnd();
    }

    /** Camera-facing square in world space. */
    public static void billboard(double x, double y, double z, float size, int color) {
        RenderManager rm = Minecraft.getMinecraft().getRenderManager();
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        GL11.glRotatef(-rm.playerViewY, 0.0F, 1.0F, 0.0F);
        GL11.glRotatef(rm.playerViewX, 1.0F, 0.0F, 0.0F);
        color(color);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex3d(-size, -size, 0.0D);
        GL11.glVertex3d(size, -size, 0.0D);
        GL11.glVertex3d(size, size, 0.0D);
        GL11.glVertex3d(-size, size, 0.0D);
        GL11.glEnd();
        GL11.glPopMatrix();
    }
}
