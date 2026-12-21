package com.example.begger.ui.menu;

/**
 * The one entrance every Nezur screen plays.
 *
 * <p>Each tab used to arrive differently (cascade, rise, sweep, bloom), which made the tabs read
 * as separate programs instead of one menu. Every surface now arrives the same way: it rises a
 * short distance while scaling up from 97.5% about its <em>own</em> centre and fading in, on an
 * out-quint curve. Screens with several surfaces stagger them through {@link #reveal}, so the
 * Modules panels, the Players cards and the HUD elements all fan in with the same rhythm.
 *
 * <p>The enum is kept so existing callers compile; every value now resolves to the same motion.
 */
public final class GuiIntro {

    private GuiIntro() {
    }

    public enum Style {
        CASCADE,
        RISE,
        SWEEP,
        BLOOM
    }

    /** Distance a surface rises from, in GUI pixels. */
    public static final float RISE_PX = 14f;
    /** Scale a surface grows from. */
    public static final float FROM_SCALE = 0.975f;
    /** Share of the timeline one item takes in a staggered reveal. */
    public static final float STAGGER = 0.62f;

    public static Style forTab(GuiChrome.Tab tab) {
        return Style.RISE;
    }

    /** The shared entrance curve. */
    public static float ease(Style style, float appear) {
        return GuiAnim.outQuint(GuiAnim.clamp01(appear));
    }

    public static float ease(float appear) {
        return ease(Style.RISE, appear);
    }

    /** Eased progress of item {@code index} of {@code count} in a staggered entrance. */
    public static float reveal(float content, int index, int count) {
        return ease(GuiAnim.stagger(content, index, Math.max(1, count), STAGGER));
    }

    /**
     * Pushes the entrance transform for one surface. Always pushes exactly two matrices so
     * {@link #end()} can pop blindly.
     *
     * @param appear raw (un-eased) 0..1 progress
     */
    public static void begin(Style style, float appear, float pivotX, float pivotY) {
        push(ease(appear), pivotX, pivotY);
    }

    /** As {@link #begin} but takes an already eased value, e.g. from {@link #reveal}. */
    public static void push(float eased, float pivotX, float pivotY) {
        float e = Math.max(0f, eased);
        float sc = FROM_SCALE + (1f - FROM_SCALE) * Math.min(1f, e);
        GuiDraw.pushTranslate(0f, (1f - Math.min(1f, e)) * RISE_PX);
        GuiDraw.pushScale(pivotX, pivotY, sc, sc);
    }

    /**
     * The dismissal counterpart: the surface sinks back and shrinks slightly as it fades.
     *
     * @param out 0 fully present, 1 gone
     */
    public static void pushExit(float out, float pivotX, float pivotY) {
        float o = GuiAnim.clamp01(out);
        float sc = 1f - 0.05f * o;
        GuiDraw.pushTranslate(0f, -o * 10f);
        GuiDraw.pushScale(pivotX, pivotY, sc, sc);
    }

    public static void end() {
        GuiDraw.popMatrix();
        GuiDraw.popMatrix();
    }

    /** The top bar's small entrance offset, {x, y}. */
    public static float[] barOffset(Style style, float appear) {
        float out = 1f - ease(appear);
        return new float[]{0f, -out * 8f};
    }
}
