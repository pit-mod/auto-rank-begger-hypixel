package com.example.begger.ui.menu;

/**
 * iOS-style toggle pill. {@code progress} drives the track colour and the knob travel, and the
 * knob stretches into a capsule mid-travel the way a real switch's thumb does, so a single
 * animated float gives the whole switch its motion.
 */
public final class IoSToggleRenderer {

    public static final int TRACK_W = 17;
    public static final int TRACK_H = 9;

    private IoSToggleRenderer() {
    }

    public static void draw(float x, float y, float progress) {
        draw(x, y, TRACK_W, TRACK_H, progress, GuiTheme.TOGGLE_ON, 1f);
    }

    public static void draw(float x, float y, float width, float height, float progress, int onColor, float alpha) {
        draw(x, y, width, height, progress, onColor, alpha, 0f);
    }

    /**
     * @param hover 0..1, adds a soft accent ring around the track
     */
    public static void draw(float x, float y, float width, float height, float progress, int onColor,
                            float alpha, float hover) {
        if (alpha <= 0.004f) {
            return;
        }
        float t = GuiDraw.clamp01(progress);

        if (hover > 0.01f) {
            GuiDraw.roundedRect(x - 1.5f, y - 1.5f, x + width + 1.5f, y + height + 1.5f, height / 2f + 1.5f,
                    GuiDraw.withAlpha(GuiDraw.alpha(t > 0.5f ? onColor : 0xFFFFFFFF, 0x26), hover * alpha));
        }

        int track = GuiDraw.lerpColor(GuiTheme.TOGGLE_OFF, onColor, t);
        GuiDraw.pill(x, y, width, height, GuiDraw.withAlpha(track, alpha));
        if (t > 0.01f) {
            // A brighter top half while on, so the lit track has some depth.
            GuiDraw.roundedRectGradientV(x, y, x + width, y + height, height / 2f,
                    GuiDraw.withAlpha(0x30FFFFFF, t * alpha), 0x00FFFFFF);
        }

        float inset = 1.5f;
        float knobD = height - inset * 2f;
        // Stretch peaks mid-travel and vanishes at either end.
        float stretch = 4f * t * (1f - t);
        float knobW = knobD * (1f + 0.55f * stretch);
        float travel = width - inset * 2f - knobW;
        float knobX = x + inset + travel * t;
        float knobY = y + inset;

        GuiDraw.roundedRect(knobX, knobY + 0.5f, knobX + knobW, knobY + knobD + 0.5f, knobD / 2f,
                GuiDraw.withAlpha(0x48000000, alpha));
        GuiDraw.roundedRect(knobX, knobY, knobX + knobW, knobY + knobD, knobD / 2f,
                GuiDraw.withAlpha(GuiTheme.TOGGLE_KNOB, alpha));
    }
}
