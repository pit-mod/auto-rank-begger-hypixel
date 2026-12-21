package com.example.begger.ui.menu;


import com.example.begger.settings.impl.SimpleModeSetting;

/**
 * Mode selector pill. Cycling swaps the label with a directional slide (forward climbs up,
 * backward drops down), the pill springs to the new label's width and pops slightly, and a
 * row of dots under the pill shows where in the list the current mode sits.
 */
public class ModeComponent extends Component {

    private static final int ROW_HEIGHT = 16;
    private static final float TEXT_SCALE = 0.85f;

    private final SimpleModeSetting modeSet;

    private final PhysicsSpring hover = PhysicsSpring.iOSFluid(0f);
    private final PhysicsSpring pillWidth = PhysicsSpring.iOSFluid(0f);
    private final PhysicsSpring pop = PhysicsSpring.iOSBouncy(1f);
    private final PhysicsSpring dotPos = PhysicsSpring.iOSFluid(0f);

    private String shownMode;
    private String outgoingMode;
    private float swapProgress = 1f;
    private int direction = 1;
    private long lastTimeMs = GuiAnim.millis();
    private boolean primed;

    public ModeComponent(SimpleModeSetting setting) {
        super(setting);
        this.modeSet = setting;
        this.shownMode = setting.getSelected();
    }

    @Override
    public int getPreferredHeight() {
        return ROW_HEIGHT;
    }

    private float pillWidthFor(String text) {
        return GuiDraw.textWidthScaled(text, TEXT_SCALE) + 14f;
    }

    private void updateModeAnimation(float delta) {
        // A new selection interrupts the previous swap, including rapid clicks and config loads.
        String current = modeSet.getSelected();
        if (!current.equals(shownMode)) {
            outgoingMode = shownMode;
            shownMode = current;
            swapProgress = 0f;
            pop.setCurrent(0.9f);
            pop.setVelocity(0f);
        }
        if (swapProgress < 1f && Float.isFinite(delta) && delta > 0f) {
            swapProgress = GuiMotion.advance(swapProgress,delta,.14f);
            if (swapProgress == 1f) outgoingMode = null;
        }
    }

    @Override
    public void render(int mouseX, int mouseY) {
        long now = GuiAnim.millis();
        float delta = Math.min(0.1f, (now - lastTimeMs) / 1000.0f);
        lastTimeMs = now;

        updateModeAnimation(delta);

        if (!primed) {
            primed = true;
            pillWidth.snapTo(pillWidthFor(shownMode));
            dotPos.snapTo(modeSet.getIndex());
        }

        boolean hovered = isHovered(mouseX, mouseY);
        hover.setTarget(hovered ? 1f : 0f);
        pillWidth.setTarget(pillWidthFor(shownMode));
        pop.setTarget(1f);
        dotPos.setTarget(modeSet.getIndex());
        GuiMotion.animate(hover,delta);
        GuiMotion.animate(pillWidth,delta);
        GuiMotion.animate(pop,delta);
        GuiMotion.animate(dotPos,delta);

        float hoverT = GuiAnim.clamp01(hover.getCurrentValue());
        GuiChrome.rowHighlight(x + 1, y + 1, width - 2, height - 2, hoverT * 0.55f, rowAlpha);

        float pillW = Math.max(16f, Math.min(width * 0.6f, pillWidth.getCurrentValue()));
        float pillH = 11f;
        float pillX = x + width - 6f - pillW;
        float pillY = y + (height - pillH) / 2f - 0.5f;

        GuiDraw.textFitScaled(modeSet.getName(), x + GuiTheme.PADDING_X, y + (height - 8) / 2f + 0.5f, 1f,
                pillX - 5f - (x + GuiTheme.PADDING_X),
                GuiDraw.withAlpha(GuiDraw.lerpColor(GuiTheme.SETTINGS_TEXT, GuiTheme.TEXT, hoverT * 0.6f), rowAlpha), false);

        float scale = pop.getCurrentValue();
        GuiDraw.pushScale(pillX + pillW / 2f, pillY + pillH / 2f, scale, scale);
        GuiChrome.valuePill(pillX, pillY, pillW, pillH, hoverT, 0f, rowAlpha);

        GuiDraw.beginClip(pillX + 1, pillY, pillW - 2, pillH);
        float eased = GuiAnim.outCubic(swapProgress);
        int textColor = GuiDraw.lerpColor(GuiTheme.TEXT_DIM, GuiTheme.TEXT, hoverT);
        float travel = pillH * direction;
        if (outgoingMode != null && swapProgress < 1f) {
            float outW = GuiDraw.textWidthScaled(outgoingMode, TEXT_SCALE);
            GuiDraw.textScaled(outgoingMode, pillX + (pillW - outW) / 2f,
                    pillY + 2f - travel * eased, TEXT_SCALE,
                    GuiDraw.withAlpha(textColor, rowAlpha * (1f - eased)), false);
        }
        float inW = GuiDraw.textWidthScaled(shownMode, TEXT_SCALE);
        float fit = inW > pillW - 6f ? TEXT_SCALE * (pillW - 6f) / Math.max(1f, inW) : TEXT_SCALE;
        inW = GuiDraw.textWidthScaled(shownMode, fit);
        GuiDraw.textScaled(shownMode, pillX + (pillW - inW) / 2f,
                pillY + 2f + travel * (1f - eased), fit,
                GuiDraw.withAlpha(textColor, rowAlpha * eased), false);
        GuiDraw.endClip();
        GuiDraw.popMatrix();

        // Position dots: where the current mode sits in the list, fading in on hover.
        int n = modeSet.getOptions().length;
        if (n > 1 && n <= 12 && hoverT > 0.02f) {
            float gap = 3f;
            float total = (n - 1) * gap;
            float dx = pillX + pillW / 2f - total / 2f;
            float dy = pillY + pillH + 1.6f;
            for (int i = 0; i < n; i++) {
                GuiDraw.circle(dx + i * gap, dy, 0.6f, GuiDraw.withAlpha(GuiTheme.TEXT_FAINT, hoverT * rowAlpha));
            }
            GuiDraw.circle(dx + dotPos.getCurrentValue() * gap, dy, 0.9f,
                    GuiDraw.withAlpha(GuiTheme.ACCENT, hoverT * rowAlpha));
        }
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (!isHovered(mouseX, mouseY)) {
            return;
        }
        if (mouseButton == 0) {
            nudge(1,false);
        } else if(mouseButton==1){
            nudge(-1,false);
        }
    }

    @Override
    public boolean nudge(int direction, boolean fine) {
        int n = modeSet.getOptions().length;
        if (n < 2) return false;
        this.direction = direction;
        modeSet.setSelected(modeSet.getOptions()[Math.floorMod(modeSet.getIndex()+direction,n)]);
        return true;
    }
    @Override
    public void mouseReleased(int mouseX, int mouseY, int state) {
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
    }
}

