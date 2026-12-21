package com.example.begger.ui.menu;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The tab-bar glyphs. Painted as vectors into a mipmapped {@link IconAtlas}: the old atlas was a
 * single 96px level shrunk to ~14px with plain linear filtering, which is what made the tab icons
 * look soft and shimmer while the lens moved over them.
 *
 * <p>Index: 0 modules (app grid), 1 HUD (layout), 2 configs (sliders), 3 guilds (group),
 * 4 players (person) - the order {@link GuiChrome} maps its tabs onto.
 */
public final class NavigationIcons {
    private static final IconAtlas ATLAS = new IconAtlas(5, 128, 6, NavigationIcons::paint);

    private NavigationIcons() {
    }

    public static void preload() {
        ATLAS.preload();
    }

    public static void draw(int icon, float cx, float cy, float size, int color) {
        ATLAS.draw(icon, cx, cy, size, 0f, color);
    }

    public static void dispose() {
        ATLAS.dispose();
    }

    private static void paint(Graphics2D g, int icon, float cell) {
        float k = cell / 24f;
        g.scale(k, k);
        float w = cell <= 16 ? 2.4f : 2.0f;
        g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (icon) {
            case 0: // modules: 2x2 grid of rounded tiles
                for (int i = 0; i < 2; i++) {
                    for (int j = 0; j < 2; j++) {
                        g.fill(new RoundRectangle2D.Float(3.5f + i * 9.5f, 3.5f + j * 9.5f, 7.5f, 7.5f, 2.6f, 2.6f));
                    }
                }
                break;
            case 1: // HUD editor: a frame with a sidebar and a header split
                g.draw(new RoundRectangle2D.Float(3, 4.5f, 18, 15, 3.5f, 3.5f));
                g.draw(new Line2D.Float(9, 4.5f, 9, 19.5f));
                g.draw(new Line2D.Float(9, 10.5f, 21, 10.5f));
                break;
            case 2: // configs: three sliders
                for (int i = 0; i < 3; i++) {
                    float y = 6 + i * 6;
                    float knob = i == 1 ? 15 : (i == 0 ? 8 : 11);
                    g.draw(new Line2D.Float(3.5f, y, 20.5f, y));
                    g.fill(new Ellipse2D.Float(knob - 2.6f, y - 2.6f, 5.2f, 5.2f));
                }
                break;
            case 3: // guilds: three heads and shoulders
                g.fill(new Ellipse2D.Float(9.2f, 3, 5.6f, 5.6f));
                g.fill(new Ellipse2D.Float(3, 6.4f, 4.6f, 4.6f));
                g.fill(new Ellipse2D.Float(16.4f, 6.4f, 4.6f, 4.6f));
                g.fill(new RoundRectangle2D.Float(7.2f, 10.4f, 9.6f, 9.6f, 5.5f, 5.5f));
                g.fill(new RoundRectangle2D.Float(1.2f, 12.6f, 7, 6.4f, 4, 4));
                g.fill(new RoundRectangle2D.Float(15.8f, 12.6f, 7, 6.4f, 4, 4));
                break;
            default: // players: one person
                g.fill(new Ellipse2D.Float(8.3f, 3, 7.4f, 7.4f));
                g.fill(new RoundRectangle2D.Float(4.5f, 12.2f, 15, 8.8f, 7.5f, 7.5f));
                break;
        }
    }
}
