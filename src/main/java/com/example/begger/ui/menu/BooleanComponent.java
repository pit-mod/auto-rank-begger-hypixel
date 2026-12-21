package com.example.begger.ui.menu;


import com.example.begger.settings.impl.BooleanSetting;

/** On/off setting: label on the left, the shared stretchy switch on the right. */
public class BooleanComponent extends Component {
    private final BooleanSetting boolSet;

    private final PhysicsSpring check = PhysicsSpring.iOSFluid(0f);
    private float hoverAnim = 0.0f;
    private float clickPulse = 0.0f;
    private long lastTimeMs = GuiAnim.millis();
    private boolean primed;

    public BooleanComponent(BooleanSetting setting) {
        super(setting);
        this.boolSet = setting;
        this.check.snapTo(setting.isEnabled() ? 1f : 0f);
    }

    @Override
    public void render(int mouseX, int mouseY) {
        long now = GuiAnim.millis();
        float delta = Math.min(0.1f, (now - lastTimeMs) / 1000.0f);
        lastTimeMs = now;

        boolean hovered = isHovered(mouseX, mouseY);
        if (!primed) { primed = true; check.snapTo(boolSet.isEnabled() ? 1f : 0f); } // built before the config loads
        check.setTarget(boolSet.isEnabled() ? 1f : 0f);
        GuiMotion.animate(check,delta);
        clickPulse = GuiAnim.approach(clickPulse, 0.0f, 10.0f, delta);
        hoverAnim = GuiAnim.approach(hoverAnim, hovered ? 1.0f : 0.0f, 16.0f, delta);

        GuiChrome.rowHighlight(x + 1, y + 1, width - 2, height - 2, hoverAnim * 0.55f, rowAlpha);

        int label = GuiDraw.lerpColor(GuiTheme.SETTINGS_TEXT, GuiTheme.TEXT, Math.max(hoverAnim * 0.6f, GuiAnim.clamp01(check.getCurrentValue()) * 0.4f));
        GuiDraw.textFitScaled(boolSet.getName(), x + GuiTheme.PADDING_X, y + (height - 8) / 2f + 0.5f, 1f,
                width - GuiTheme.PADDING_X - IoSToggleRenderer.TRACK_W - 14f, GuiDraw.withAlpha(label, rowAlpha), false);

        float squash = 1f + 0.10f * clickPulse;
        float trackW = IoSToggleRenderer.TRACK_W;
        float trackH = IoSToggleRenderer.TRACK_H;
        float trackX = x + width - trackW - 6;
        float trackY = y + (height - trackH) / 2.0f;
        GuiDraw.pushScale(trackX + trackW / 2f, trackY + trackH / 2f, squash, 1f / squash);
        IoSToggleRenderer.draw(trackX, trackY, trackW, trackH, check.getCurrentValue(), GuiTheme.TOGGLE_ON, rowAlpha, hoverAnim);
        GuiDraw.popMatrix();
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (isHovered(mouseX, mouseY) && mouseButton == 0) {
            boolSet.setEnabled(!boolSet.isEnabled());
            clickPulse = 1.0f;
        }
    }

    @Override
    public boolean nudge(int direction, boolean fine) {
        boolSet.setEnabled(direction > 0);
        clickPulse = 1.0f;
        return true;
    }
    @Override
    public void mouseReleased(int mouseX, int mouseY, int state) {}

    @Override
    public void keyTyped(char typedChar, int keyCode) {}
}

