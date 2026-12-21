package com.example.begger.ui.menu;

import java.util.HashMap;
import java.util.Map;

/**
 * The shared look and motion of every automation HUD (AutoGrinder, AutoContractor, Auto Sewer,
 * AutoFish and the debug readouts), so they read as one family.
 *
 * <p>All drawing is relative to the origin; callers translate (and scale) to the panel's spot.
 * Panel entrance, height and bar fills animate. Live text always uses its final baseline and color.
 */
public final class InfoPanel {
    public static final int TEXT = 0xFFF2F5FB, MUTED = 0xFF95A0B2, DIM = 0xFF667386;
    public static final int GREEN = 0xFF5FD9A4, GOLD = 0xFFF3C76B, VIOLET = 0xFFB9A2FF, BLUE = 0xFF77B9FF, RED = 0xFFF0675E;
    private static final int BODY_TOP = 0xE4141A25, BODY_BOTTOM = 0xEC0C1018, TILE = 0xB01A2232;
    public static final float RADIUS = 8f;

    private InfoPanel() {
    }

    // ------------------------------------------------------------------ state

    public static final class State {
        private float appear, height = -1f, dt;
        private long last;
        private final Map<String, Float> values = new HashMap<>();
        /** Advances the clock; call once per frame before drawing. Returns the eased entrance. */
        public float tick() {
            long now = System.nanoTime();
            dt = last == 0 ? 0f : Math.min(0.1f, (now - last) / 1_000_000_000f);
            last = now;
            appear = Math.min(1f, appear + dt * 4.5f);
            return GuiAnim.outQuint(appear);
        }

        public float dt() {
            return dt;
        }

        /** Replays the entrance next time the panel is drawn. */
        public void reset() {
            appear = 0f;
            height = -1f;
        }

        /** A smoothed height: grows and shrinks instead of jumping when content changes. */
        public float height(float target) {
            if (height < 0f) height = target;
            height = GuiAnim.approach(height, target, 12f, dt);
            if (Math.abs(height - target) < 0.05f) height = target;
            return height;
        }

        public float smooth(String key, float target, float speed) {
            Float cur = values.get(key);
            float next = cur == null ? target : GuiAnim.approach(cur, target, speed, dt);
            values.put(key, next);
            return next;
        }

    }

    private static final Map<String, State> STATES = new HashMap<>();

    public static State state(String key) {
        State s = STATES.get(key);
        if (s == null) {
            s = new State();
            STATES.put(key, s);
        }
        return s;
    }

    // ------------------------------------------------------------------ surfaces

    /** The panel body: shadow, two-tone glass, border, top sheen, accent spine and corner glow. */
    public static void panel(float w, float h, int accent, float a) {
        if (a <= 0.004f) return;
        GuiDraw.shadow(0, 1, w, h + 1, RADIUS, 7, (int) (120 * a));
        GuiDraw.roundedRectGradientV(0, 0, w, h, RADIUS, GuiDraw.withAlpha(BODY_TOP, a), GuiDraw.withAlpha(BODY_BOTTOM, a));
        GuiDraw.radialGradient(16, 10, Math.min(70f, w * 0.45f), GuiDraw.withAlpha(GuiDraw.alpha(accent, 0x26), a), 0x00000000);
        GuiDraw.roundedRectGradientV(1, 1, w - 1, Math.min(h - 1, 24), RADIUS - 1, GuiDraw.withAlpha(0x12FFFFFF, a), 0x00FFFFFF);
        GuiDraw.outline(0, 0, w, h, RADIUS, GuiDraw.withAlpha(0x2CFFFFFF, a));
        GuiDraw.roundedRectGradientV(1.6f, 7, 3.1f, h - 7, 0.75f, GuiDraw.withAlpha(accent, a), GuiDraw.withAlpha(GuiDraw.alpha(accent, 0x18), a));
    }

    /**
     * Title row: a breathing status dot, the title, an optional subtitle beneath, and a status
     * badge on the right.
     *
     * @return the height used (18 without subtitle, 30 with)
     */
    public static float header(float w, String title, String subtitle, String badge, int badgeColor, int accent, float a) {
        float pulse = 0.5f + 0.5f * GuiAnim.smoothstep(GuiAnim.pulse(1.6f));
        GuiDraw.radialGradient(11, 11, 7f + 2f * pulse, GuiDraw.withAlpha(GuiDraw.alpha(accent, 0x55), a * (0.5f + 0.5f * pulse)), 0x00000000);
        GuiDraw.circle(11, 11, 2.4f, GuiDraw.withAlpha(accent, a));
        float badgeW = 0f;
        if (badge != null && !badge.isEmpty()) {
            float s = 0.62f;
            badgeW = Math.min(w * 0.45f, GuiDraw.textWidthScaled(badge, s) + 12f);
            float bx = w - 8 - badgeW, by = 5;
            GuiDraw.roundedRect(bx, by, bx + badgeW, by + 13, 6.5f,
                    GuiDraw.withAlpha(GuiDraw.alpha(badgeColor, 0x2E), a), GuiDraw.withAlpha(GuiDraw.alpha(badgeColor, 0x90), a));
            String fit = fit(badge, badgeW - 10, s);
            GuiDraw.textScaled(fit, bx + (badgeW - GuiDraw.textWidthScaled(fit, s)) / 2f, by + (13 - 8 * s) / 2f + 0.4f, s,
                    GuiDraw.withAlpha(GuiDraw.lerpColor(badgeColor, 0xFFFFFFFF, 0.3f), a), false);
        }
        float titleMax = w - 26 - badgeW - 6;
        String t = fit(title, titleMax, 0.92f);
        GuiDraw.textScaled(t, 18, 7.2f, 0.92f, GuiDraw.withAlpha(TEXT, a), false);
        GuiDraw.textScaled(t, 18.3f, 7.2f, 0.92f, GuiDraw.withAlpha(TEXT, a * 0.45f), false);
        if (subtitle != null && !subtitle.isEmpty()) {
            text(subtitle, 18, 18.5f, 0.6f, w - 26, MUTED, a);
            return 30f;
        }
        return 20f;
    }

    /** Hairline that fades out at both ends. */
    public static void divider(float x1, float y, float x2, float a) {
        float fade = Math.min(16f, (x2 - x1) / 4f);
        int c = GuiDraw.withAlpha(0x1EFFFFFF, a);
        GuiDraw.roundedRectGradient(x1, y, x1 + fade, y + 0.6f, 0, 0x00FFFFFF, c);
        GuiDraw.rect(x1 + fade, y, x2 - fade, y + 0.6f, c);
        GuiDraw.roundedRectGradient(x2 - fade, y, x2, y + 0.6f, 0, c, 0x00FFFFFF);
    }

    /** A metric tile: small-caps label, a fixed-baseline value, and a detail line. */
    public static void tile(float x, float y, float w, float h, String label, String value, String detail, int color, float a) {
        GuiDraw.roundedRect(x, y, x + w, y + h, 5f, GuiDraw.withAlpha(TILE, a), GuiDraw.withAlpha(0x1CFFFFFF, a));
        GuiDraw.roundedRectGradientV(x + 1, y + 1, x + w - 1, y + h * 0.5f, 4f, GuiDraw.withAlpha(GuiDraw.alpha(color, 0x14), a), 0x00000000);
        text(label, x + 5, y + 4, 0.56f, w - 10, MUTED, a);
        text(value, x + 5, y + 12, 1.05f, w - 10, color, a);
        text(detail, x + 5, y + h - 9, 0.56f, w - 10, DIM, a);
    }

    /** Keep the right edge fixed when the number of digits changes. */
    public static void row(float x, float y, float w, String label, String value, int color, float a) {
        float labelW = Math.min(GuiDraw.textWidthScaled(label == null ? "" : label, 0.66f), w * 0.48f);
        text(label, x, y, 0.66f, w * 0.48f, MUTED, a);
        right(value, x + w, y, 0.68f, w - labelW - 6, color, a);
    }

    /** A progress track whose fill glides to its value, with a soft glow at the leading edge. */
    public static void bar(State st, String key, float x, float y, float w, float fraction, int color, float a) {
        float f = st.smooth(key, GuiAnim.clamp01(fraction), 7f);
        GuiDraw.roundedRect(x, y, x + w, y + 2.4f, 1.2f, GuiDraw.withAlpha(0x22FFFFFF, a));
        float fill = f * w;
        if (fill > 0.6f) {
            GuiDraw.roundedRectGradient(x, y, x + fill, y + 2.4f, 1.2f,
                    GuiDraw.withAlpha(GuiDraw.lerpColor(color, 0xFF000000, 0.25f), a), GuiDraw.withAlpha(GuiDraw.lerpColor(color, 0xFFFFFFFF, 0.2f), a));
            GuiDraw.radialGradient(x + fill, y + 1.2f, 4.5f, GuiDraw.withAlpha(GuiDraw.alpha(color, 0x70), a), 0x00000000);
        }
    }

    /** An inset section with a coloured spine, small-caps title and a right-aligned tag. */
    public static void section(float x, float y, float w, float h, String title, String tag, int color, float a) {
        GuiDraw.roundedRect(x, y, x + w, y + h, 5f, GuiDraw.withAlpha(0x8C151C29, a), GuiDraw.withAlpha(0x16FFFFFF, a));
        GuiDraw.roundedRectGradientV(x + 1.5f, y + 4, x + 3f, y + h - 4, 0.75f, GuiDraw.withAlpha(color, a), GuiDraw.withAlpha(GuiDraw.alpha(color, 0x30), a));
        text(title == null ? "" : title.toUpperCase(java.util.Locale.ROOT), x + 8, y + 5.5f, 0.6f, w * 0.6f, color, a);
        if (tag != null && !tag.isEmpty()) {
            float s = 0.55f, tw = Math.min(w * 0.35f, GuiDraw.textWidthScaled(tag, s) + 8f);
            GuiDraw.roundedRect(x + w - 6 - tw, y + 4, x + w - 6, y + 12, 4f, GuiDraw.withAlpha(GuiDraw.alpha(color, 0x22), a));
            String f = fit(tag, tw - 6, s);
            GuiDraw.textScaled(f, x + w - 6 - tw + (tw - GuiDraw.textWidthScaled(f, s)) / 2f, y + 5.6f, s, GuiDraw.withAlpha(GuiDraw.lerpColor(color, 0xFFFFFFFF, 0.3f), a), false);
        }
    }

    // ------------------------------------------------------------------ text

    public static String fit(String value, float width, float scale) {
        String s = value == null ? "" : value;
        if (s.indexOf('§') >= 0) s = s.replaceAll("§.", "");
        if (s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) s = s.replace('\n', ' ').replace('\r', ' ');
        if (GuiDraw.textWidthScaled(s, scale) <= width) return s;
        while (!s.isEmpty() && GuiDraw.textWidthScaled(s + "...", scale) > width) s = s.substring(0, s.offsetByCodePoints(s.length(), -1));
        return s + "...";
    }

    public static void text(String s, float x, float y, float scale, float width, int color, float a) {
        GuiDraw.textScaled(fit(s, width, scale), x, y, scale, GuiDraw.withAlpha(color, a), false);
    }

    public static void right(String s, float right, float y, float scale, float width, int color, float a) {
        String v = fit(s, width, scale);
        GuiDraw.textScaled(v, right - GuiDraw.textWidthScaled(v, scale), y, scale, GuiDraw.withAlpha(color, a), false);
    }
}
