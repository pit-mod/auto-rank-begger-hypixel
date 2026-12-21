package com.example.begger.ui.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.TextAttribute;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The menu font: a clean system UI typeface (Segoe UI on Windows, with fallbacks) rendered at
 * 48 px into a mipmapped glyph atlas, so it stays crisp at every GUI scale and smooth when the
 * menu scales text up or down. Advances are fractional and letter pairs are kerned; the line
 * box matches Minecraft's (9 units, baseline at 7) so existing layouts keep lining up.
 * Minecraft's section-sign colour codes are honoured. No font files are bundled.
 */
public final class SmoothGuiFont extends FontRenderer {
    private static SmoothGuiFont instance;

    private static final int PX = 48;
    private static final int PAD = 3;
    private static final int LEVELS = 6;
    /** Height of a capital letter, in GUI units (Minecraft's capitals are 7). */
    private static final float CAP_UNITS = 6.5f;
    /** Baseline offset from the top of the line box, in GUI units. */
    private static final float BASELINE = 7.0f;
    private static final String EXTRA = "·•–—…‘’“”€×÷±"
            + "→←↑↓✓✔★☆▲▼►◄«»°™≈≤≥";

    private final Map<Character, Integer> index = new HashMap<>();
    private float[] u0, v0, u1, v1, ox, oy, qw, qh, adv;
    private final float[][] kern = new float[128][128];
    private final float unit;
    private int atlasSize;
    private BufferedImage atlas;
    private int texture;
    private final int fallback;

    private SmoothGuiFont(Minecraft mc) {
        super(mc.gameSettings, new ResourceLocation("textures/font/ascii.png"), mc.getTextureManager(), false);
        FONT_HEIGHT = 9;
        Font font = pickFont();
        FontRenderContext frc = new FontRenderContext(null, true, true);
        List<Character> chars = new ArrayList<>();
        for (char c = 32; c < 127; c++) chars.add(c);
        for (char c = 160; c < 256; c++) chars.add(c);
        for (char c : EXTRA.toCharArray()) chars.add(c);

        int n = chars.size();
        u0 = new float[n]; v0 = new float[n]; u1 = new float[n]; v1 = new float[n];
        ox = new float[n]; oy = new float[n]; qw = new float[n]; qh = new float[n]; adv = new float[n];
        GlyphVector[] vectors = new GlyphVector[n];
        Rectangle[] bounds = new Rectangle[n];
        for (int i = 0; i < n; i++) {
            char c = chars.get(i);
            if (c != ' ' && !font.canDisplay(c)) continue;
            vectors[i] = font.createGlyphVector(frc, String.valueOf(c));
            bounds[i] = vectors[i].getPixelBounds(frc, 0, 0);
            index.put(c, i);
        }
        float capPx = (float) font.createGlyphVector(frc, "H").getVisualBounds().getHeight();
        unit = CAP_UNITS / Math.max(1f, capPx);

        // Pack the glyph cells row by row; grow the atlas if the first size does not fit.
        for (atlasSize = 1024; ; atlasSize *= 2) {
            if (pack(chars, vectors, bounds)) break;
        }
        atlas = new BufferedImage(atlasSize, atlasSize, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = atlas.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setColor(Color.WHITE);
        for (int i = 0; i < n; i++) {
            if (vectors[i] == null) continue;
            adv[i] = (float) vectors[i].getGlyphMetrics(0).getAdvance() * unit;
            Rectangle b = bounds[i];
            if (b.width <= 0 || b.height <= 0) { qw[i] = 0; continue; }
            float cellX = u0[i] * atlasSize, cellY = v0[i] * atlasSize;
            g.drawGlyphVector(vectors[i], cellX + PAD - b.x, cellY + PAD - b.y);
            ox[i] = (b.x - PAD) * unit;
            oy[i] = (b.y - PAD) * unit;
            qw[i] = (b.width + PAD * 2) * unit;
            qh[i] = (b.height + PAD * 2) * unit;
        }
        g.dispose();

        // Pair kerning for plain ASCII, measured with kerning switched on.
        Map<TextAttribute, Object> attrs = new HashMap<>();
        attrs.put(TextAttribute.KERNING, TextAttribute.KERNING_ON);
        Font kerned = font.deriveFont(attrs);
        for (char a = 33; a < 127; a++) {
            Integer ia = index.get(a);
            if (ia == null) continue;
            for (char b = 33; b < 127; b++) {
                Integer ib = index.get(b);
                if (ib == null) continue;
                float pair = (float) kerned.getStringBounds(new char[]{a, b}, 0, 2, frc).getWidth() * unit;
                float k = pair - adv[ia] - adv[ib];
                if (Math.abs(k) > 0.02f) kern[a][b] = k;
            }
        }
        Integer q = index.get('?');
        fallback = q == null ? 0 : q;
    }

    private static Font pickFont() {
        String[] wanted = {"Segoe UI Variable Text", "Segoe UI", "Inter", "SF Pro Text", "Helvetica Neue", "Roboto", "Arial"};
        java.util.Set<String> have = new java.util.HashSet<>();
        try {
            for (String f : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()) have.add(f);
        } catch (Throwable ignored) {
            // Headless or broken font config: the logical font below always exists.
        }
        for (String name : wanted) {
            if (have.contains(name)) return new Font(name, Font.PLAIN, PX);
        }
        return new Font(Font.SANS_SERIF, Font.PLAIN, PX);
    }

    private boolean pack(List<Character> chars, GlyphVector[] vectors, Rectangle[] bounds) {
        int x = 1, y = 1, row = 0;
        for (int i = 0; i < chars.size(); i++) {
            if (vectors[i] == null) continue;
            int w = Math.max(1, bounds[i].width) + PAD * 2, h = Math.max(1, bounds[i].height) + PAD * 2;
            // Cells sit on a 2-pixel gutter, so mip levels never bleed one glyph into the next.
            if (x + w + 2 > atlasSize) { x = 1; y += row + 4; row = 0; }
            if (y + h + 2 > atlasSize) return false;
            u0[i] = x / (float) atlasSize; v0[i] = y / (float) atlasSize;
            u1[i] = (x + w) / (float) atlasSize; v1[i] = (y + h) / (float) atlasSize;
            x += w + 4;
            row = Math.max(row, h);
        }
        return true;
    }

    public static FontRenderer get() {
        Minecraft mc = Minecraft.getMinecraft();
        // Offscreen fixtures and unavailable contexts keep their own renderer.
        if (!org.lwjgl.opengl.Display.isCreated() || mc.gameSettings == null) return mc.fontRendererObj;
        if (instance == null) instance = new SmoothGuiFont(mc);
        return instance;
    }

    public static void preload() {
        // The loading driver already owns a current GL context and ready client resources.
        if (instance == null) instance = new SmoothGuiFont(Minecraft.getMinecraft());
        instance.upload();
    }

    public static void dispose() {
        if (instance != null && instance.texture != 0) GL11.glDeleteTextures(instance.texture);
        instance = null;
    }

    // ------------------------------------------------------------------ metrics

    private int glyph(char c) {
        Integer i = index.get(c);
        return i == null ? fallback : i;
    }

    /** Exact width in GUI units, colour codes skipped and pairs kerned. */
    public float widthF(String text) {
        if (text == null) return 0f;
        float w = 0f;
        boolean bold = false;
        char prev = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                char f = Character.toLowerCase(text.charAt(++i));
                if (f == 'l') bold = true;
                else if (f == 'r' || "0123456789abcdef".indexOf(f) >= 0) bold = false;
                prev = 0;
                continue;
            }
            if (prev < 128 && c < 128) w += kern[prev][c];
            w += adv[glyph(c)] + (bold ? 0.45f : 0f);
            prev = c;
        }
        return w;
    }

    @Override
    public int getCharWidth(char c) {
        return c == '§' ? -1 : Math.round(adv[glyph(c)]);
    }

    @Override
    public int getStringWidth(String text) {
        return Math.round(widthF(text));
    }

    @Override
    public List<String> listFormattedStringToWidth(String text, int limit) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = line.length() == 0 ? word : line + " " + word;
            if (widthF(next) > limit && line.length() > 0) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0) lines.add(line.toString());
        return lines;
    }

    @Override
    public String trimStringToWidth(String text, int width) {
        return trimStringToWidth(text, width, false);
    }

    @Override
    public String trimStringToWidth(String text, int width, boolean reverse) {
        int length = 0;
        while (length < text.length() && widthF(reverse ? text.substring(text.length() - length - 1)
                : text.substring(0, length + 1)) <= width) length++;
        return reverse ? text.substring(text.length() - length) : text.substring(0, length);
    }

    // ------------------------------------------------------------------ texture

    private void upload() {
        if (texture != 0) return;
        texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        BufferedImage level = atlas;
        int levels = 0;
        for (int l = 0; l < LEVELS && level.getWidth() >= 1; l++) {
            int size = level.getWidth();
            ByteBuffer bytes = BufferUtils.createByteBuffer(size * size * 4);
            int[] argb = level.getRGB(0, 0, size, size, null, 0, size);
            for (int p : argb) {
                int a = p >>> 24;
                // Smaller levels get a gentle alpha lift so thin strokes keep their weight
                // when text is drawn small, instead of washing out to grey.
                if (l > 0 && a > 0) a = Math.min(255, (int) (255 * Math.pow(a / 255.0, 0.82)));
                bytes.put((byte) 255).put((byte) 255).put((byte) 255).put((byte) a);
            }
            bytes.flip();
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, l, GL11.GL_RGBA8, size, size, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, bytes);
            levels = l;
            if (size == 1) break;
            BufferedImage half = new BufferedImage(size / 2, size / 2, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = half.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(level, 0, 0, size / 2, size / 2, null);
            g.dispose();
            level = half;
        }
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, 0x813D /* GL_TEXTURE_MAX_LEVEL */, levels);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, 0x812F /* CLAMP_TO_EDGE */);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, 0x812F);
        // A slight negative LOD bias keeps small text sharp without shimmering.
        GL11.glTexParameterf(GL11.GL_TEXTURE_2D, 0x8501 /* GL_TEXTURE_LOD_BIAS */, -0.35f);
        atlas = null; // uploaded; the image is no longer needed
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public int drawStringWithShadow(String text, float x, float y, int color) {
        return drawString(text, x, y, color, true);
    }

    @Override
    public int drawString(String text, int x, int y, int color) {
        return drawString(text, x, y, color, false);
    }

    @Override
    public int drawString(String text, float x, float y, int color, boolean shadow) {
        if (text == null) return 0;
        if ((color & 0xFC000000) == 0) color |= 0xFF000000; // vanilla treats alpha 0 as opaque
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            upload();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            org.lwjgl.opengl.GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glBegin(GL11.GL_QUADS);
            if (shadow) {
                int a = color >>> 24;
                render(text, x + 0.5f, y + 0.5f, ((int) (a * 0.55f) << 24) | 0x0A0B10, true);
            }
            float end = render(text, x, y, color, false);
            GL11.glEnd();
            return (int) Math.ceil(end);
        } finally {
            GL11.glPopAttrib();
            GuiDraw.markDirty();
            net.minecraft.client.renderer.GlStateManager.bindTexture(0);
            net.minecraft.client.renderer.GlStateManager.color(1f, 1f, 1f, 1f);
        }
    }

    private float render(String text, float x, float y, int base, boolean shadow) {
        int color = base;
        boolean bold = false;
        float baseline = y + BASELINE;
        char prev = 0;
        setColor(color);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                char f = Character.toLowerCase(text.charAt(++i));
                int code = "0123456789abcdef".indexOf(f);
                if (f == 'l') bold = true;
                else if (f == 'r') { color = base; bold = false; setColor(color); }
                else if (code >= 0) {
                    bold = false;
                    if (!shadow) { color = (base & 0xFF000000) | formatColor(code); setColor(color); }
                }
                prev = 0;
                continue;
            }
            if (prev < 128 && c < 128) x += kern[prev][c];
            int g = glyph(c);
            if (qw[g] > 0f) {
                quad(g, x, baseline);
                if (bold) quad(g, x + 0.45f, baseline);
            }
            x += adv[g] + (bold ? 0.45f : 0f);
            prev = c;
        }
        return x;
    }

    private static void setColor(int color) {
        GL11.glColor4f(((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
    }

    private void quad(int g, float penX, float baseline) {
        float x1 = penX + ox[g], y1 = baseline + oy[g], x2 = x1 + qw[g], y2 = y1 + qh[g];
        GL11.glTexCoord2f(u0[g], v0[g]); GL11.glVertex2f(x1, y1);
        GL11.glTexCoord2f(u0[g], v1[g]); GL11.glVertex2f(x1, y2);
        GL11.glTexCoord2f(u1[g], v1[g]); GL11.glVertex2f(x2, y2);
        GL11.glTexCoord2f(u1[g], v0[g]); GL11.glVertex2f(x2, y1);
    }

    /** Minecraft's sixteen chat colours. */
    private static int formatColor(int code) {
        int bright = (code & 8) != 0 ? 85 : 0;
        int r = (code & 4) != 0 ? 170 + bright : bright;
        int g = (code & 2) != 0 ? 170 + bright : bright;
        int b = (code & 1) != 0 ? 170 + bright : bright;
        if (code == 6) r += 85;
        return (Math.min(255, r) << 16) | (g << 8) | b;
    }
}
