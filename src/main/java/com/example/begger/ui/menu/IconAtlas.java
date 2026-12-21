package com.example.begger.ui.menu;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;

/**
 * A strip of vector icons rasterised into a mipmapped texture.
 *
 * <p>Every mip level is painted natively at its own size by Java2D rather than downsampled
 * from the top level, so a glyph drawn at 8px is a real 8px rendering with clean antialiasing,
 * not a blurred or shimmering shrink of a 96px one. That is what makes small icons look crisp.
 */
public final class IconAtlas {

    /** Paints one icon into a {@code cell}-sized square at the origin, in white. */
    public interface Painter {
        void paint(Graphics2D g, int icon, float cell);
    }

    private final int count;
    private final int baseCell;
    private final int levels;
    private final Painter painter;
    private int texture;

    public IconAtlas(int count, int baseCell, int levels, Painter painter) {
        this.count = count;
        this.baseCell = baseCell;
        this.levels = levels;
        this.painter = painter;
    }

    private void upload() {
        if (texture != 0) return;
        texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        for (int level = 0; level < levels; level++) {
            int cell = Math.max(1, baseCell >> level);
            int w = count * cell, h = cell;
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(Color.WHITE);
            for (int i = 0; i < count; i++) {
                Graphics2D cellG = (Graphics2D) g.create(i * cell, 0, cell, cell);
                painter.paint(cellG, i, cell);
                cellG.dispose();
            }
            g.dispose();
            ByteBuffer bytes = BufferUtils.createByteBuffer(w * h * 4);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int a = img.getRGB(x, y) >>> 24;
                    bytes.put((byte) 255).put((byte) 255).put((byte) 255).put((byte) a);
                }
            }
            bytes.flip();
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, bytes);
        }
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels - 1);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    public void preload() {
        upload();
    }

    /**
     * Draws icon {@code index} centred on (cx, cy), {@code size} GUI units square, rotated by
     * {@code degrees} clockwise, tinted {@code color} (ARGB).
     */
    public void draw(int index, float cx, float cy, float size, float degrees, int color) {
        if ((color >>> 24) == 0 || size <= 0f) return;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            upload();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
            float u0 = index / (float) count, u1 = (index + 1) / (float) count;
            float r = size / 2f;
            double rad = Math.toRadians(degrees);
            float c = (float) Math.cos(rad), s = (float) Math.sin(rad);
            float[][] corners = {{-r, -r}, {r, -r}, {r, r}, {-r, r}};
            float[][] uv = {{u0, 0}, {u1, 0}, {u1, 1}, {u0, 1}};
            GL11.glBegin(GL11.GL_QUADS);
            for (int i = 0; i < 4; i++) {
                float px = corners[i][0] * c - corners[i][1] * s;
                float py = corners[i][0] * s + corners[i][1] * c;
                GL11.glTexCoord2f(uv[i][0], uv[i][1]);
                GL11.glVertex2f(cx + px, cy + py);
            }
            GL11.glEnd();
        } finally {
            GL11.glPopAttrib();
            GuiDraw.markDirty();
            net.minecraft.client.renderer.GlStateManager.color(1f, 1f, 1f, 1f);
        }
    }

    public void dispose() {
        if (texture != 0) GL11.glDeleteTextures(texture);
        texture = 0;
    }
}
