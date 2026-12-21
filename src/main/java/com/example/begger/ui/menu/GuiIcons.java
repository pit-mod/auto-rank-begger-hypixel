package com.example.begger.ui.menu;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The menu's glyph set, drawn as antialiased vectors on a 24-unit grid with round caps and
 * joins (the same construction as iOS / Lucide line icons) and cached as a mipmapped atlas.
 *
 * <p>These replace glyphs that were assembled from un-antialiased line quads (jagged chevrons,
 * crosses and the reset arrow) and a text asterisk for the risk mark.
 */
public final class GuiIcons {
    public static final int CHEVRON = 0;   // points right; rotate for other directions
    public static final int CLOSE = 1;
    public static final int RESET = 2;
    public static final int POWER = 3;
    public static final int WARNING = 4;   // outlined triangle with "!"
    public static final int SEARCH = 5;
    public static final int CHECK = 6;
    public static final int GRIP = 7;      // drag handle
    public static final int ARROW = 8;     // points up
    public static final int WARNING_FILL = 9; // solid triangle, "!" knocked out
    public static final int PLUS = 10;
    public static final int KEY = 11;
    public static final int STAR = 12;
    public static final int STAR_FILL = 13;
    private static final int COUNT = 14;

    private static final IconAtlas ATLAS = new IconAtlas(COUNT, 64, 5, GuiIcons::paint);

    private GuiIcons() {
    }

    public static void preload() {
        ATLAS.preload();
    }

    public static void dispose() {
        ATLAS.dispose();
    }

    public static void draw(int icon, float cx, float cy, float size, int color) {
        ATLAS.draw(icon, cx, cy, size, 0f, color);
    }

    public static void draw(int icon, float cx, float cy, float size, float degrees, int color) {
        ATLAS.draw(icon, cx, cy, size, degrees, color);
    }

    /** Chevron sized by its half-height, pointing right. */
    public static void chevronRight(float cx, float cy, float half, int color) {
        ATLAS.draw(CHEVRON, cx, cy, half * 3.4f, 0f, color);
    }

    /** Chevron that rotates from right (openness 0) to down (openness 1). */
    public static void chevron(float cx, float cy, float size, float openness, int color) {
        ATLAS.draw(CHEVRON, cx, cy, size * 1.9f, 90f * GuiAnim.clamp01(openness), color);
    }

    // ------------------------------------------------------------------ painter

    private static void paint(Graphics2D g, int icon, float cell) {
        float k = cell / 24f;
        g.scale(k, k);
        // Stroke width in grid units, thickened at the smallest mip so lines never vanish.
        float w = cell <= 8 ? 2.6f : cell <= 16 ? 2.3f : 2.1f;
        g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (icon) {
            case CHEVRON:
                g.draw(poly(9, 5.5f, 15.5f, 12, 9, 18.5f));
                break;
            case CLOSE:
                g.draw(new Line2D.Float(6.5f, 6.5f, 17.5f, 17.5f));
                g.draw(new Line2D.Float(17.5f, 6.5f, 6.5f, 17.5f));
                break;
            case RESET:
                g.draw(new Arc2D.Float(4.5f, 4.5f, 15, 15, 150, -300, Arc2D.OPEN));
                g.draw(poly(5, 3.5f, 5.3f, 8.6f, 10.2f, 7.9f));
                break;
            case POWER:
                g.draw(new Arc2D.Float(4.5f, 5.5f, 15, 15, 120, 300, Arc2D.OPEN));
                g.draw(new Line2D.Float(12, 3, 12, 11.5f));
                break;
            case WARNING: {
                g.draw(triangle());
                g.draw(new Line2D.Float(12, 9.5f, 12, 13.5f));
                g.fill(new Ellipse2D.Float(10.75f, 16.1f, 2.5f, 2.5f));
                break;
            }
            case WARNING_FILL: {
                GeneralPath t = triangle();
                g.fill(t);
                g.draw(t);
                g.setComposite(java.awt.AlphaComposite.Clear);
                g.draw(new Line2D.Float(12, 9.5f, 12, 13.5f));
                g.fill(new Ellipse2D.Float(10.75f, 16.1f, 2.5f, 2.5f));
                g.setComposite(java.awt.AlphaComposite.SrcOver);
                break;
            }
            case SEARCH:
                g.draw(new Ellipse2D.Float(4, 4, 13, 13));
                g.draw(new Line2D.Float(15.5f, 15.5f, 20, 20));
                break;
            case CHECK:
                g.draw(poly(5, 12.5f, 10, 17.5f, 19, 7));
                break;
            case GRIP:
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 2; c++) {
                        g.fill(new Ellipse2D.Float(7.4f + c * 6.6f, 4.4f + r * 6.6f, 2.6f, 2.6f));
                    }
                }
                break;
            case ARROW:
                g.draw(new Line2D.Float(12, 19, 12, 5.5f));
                g.draw(poly(6, 11, 12, 5, 18, 11));
                break;
            case PLUS:
                g.draw(new Line2D.Float(12, 5.5f, 12, 18.5f));
                g.draw(new Line2D.Float(5.5f, 12, 18.5f, 12));
                break;
            case KEY:
                g.draw(new RoundRectangle2D.Float(3, 6.5f, 18, 11, 3.5f, 3.5f));
                g.draw(new Line2D.Float(7, 14, 17, 14));
                g.fill(new Ellipse2D.Float(6.3f, 9, 1.6f, 1.6f));
                g.fill(new Ellipse2D.Float(9.9f, 9, 1.6f, 1.6f));
                g.fill(new Ellipse2D.Float(13.5f, 9, 1.6f, 1.6f));
                g.fill(new Ellipse2D.Float(17.1f - 1.0f, 9, 1.6f, 1.6f));
                break;
            case STAR:
            case STAR_FILL: {
                GeneralPath s = new GeneralPath();
                for (int i = 0; i < 10; i++) {
                    double a = -Math.PI / 2 + i * Math.PI / 5, r = i % 2 == 0 ? 8.6 : 3.9;
                    float px = (float) (12 + Math.cos(a) * r), py = (float) (12.8 + Math.sin(a) * r);
                    if (i == 0) s.moveTo(px, py); else s.lineTo(px, py);
                }
                s.closePath();
                if (icon == STAR_FILL) g.fill(s);
                g.draw(s);
                break;
            }
            default:
                break;
        }
    }

    private static GeneralPath triangle() {
        GeneralPath t = new GeneralPath();
        t.moveTo(12, 3.8f);
        t.lineTo(21.2f, 19.6f);
        t.lineTo(2.8f, 19.6f);
        t.closePath();
        return t;
    }

    private static GeneralPath poly(float... xy) {
        GeneralPath p = new GeneralPath();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i + 1 < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
        return p;
    }
}
