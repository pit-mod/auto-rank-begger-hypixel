package com.example.begger.ui.menu;


import com.example.begger.settings.impl.ButtonSetting;

/**
 * A real pressable button rather than a text row: rounded surface that lifts and tints on
 * hover, squashes on press, and emits a ripple from the click point.
 */
public class ButtonComponent extends Component {

    private static final int ROW_HEIGHT = 20;
    private static final int INSET = 6;

    private long confirmUntil;
    private final ButtonSetting setting;

    private final PhysicsSpring hover = PhysicsSpring.iOSFluid(0f);
    private final PhysicsSpring press = PhysicsSpring.iOSFluid(1f);
    private final GuiAnim.Ripple ripple = new GuiAnim.Ripple();

    private long lastTimeMs = GuiAnim.millis();
    private long pressedAtMs;

    public ButtonComponent(ButtonSetting setting) {
        super(setting);
        this.setting = setting;
    }

    @Override
    public int getPreferredHeight() {
        return ROW_HEIGHT;
    }

    @Override
    public void render(int mouseX, int mouseY) {
        long now = GuiAnim.millis();
        float delta = Math.min(0.1f, (now - lastTimeMs) / 1000.0f);
        lastTimeMs = now;

        boolean hovered = isHovered(mouseX, mouseY);
        boolean held = now - pressedAtMs < 120L;

        hover.setTarget(hovered ? 1f : 0f);
        press.setTarget(held ? 0.955f : 1f);
        hover.update(delta);
        press.update(delta);
        ripple.update(delta, 2.6f);

        float hoverT = GuiAnim.clamp01(hover.getCurrentValue());
        float scale = press.getCurrentValue();

        float bx = x + INSET;
        float by = y + 2.5f;
        float bw = width - INSET * 2f;
        float bh = height - 5f;
        float cx = bx + bw / 2f;
        float cy = by + bh / 2f;

        GuiDraw.pushScale(cx, cy, scale, scale);
        float flash = GuiAnim.clamp01(1f - (now - pressedAtMs) / 260f);
        GuiChrome.button(confirmUntil>GuiAnim.millis()?"Confirm clear all":setting.getName(), bx, by, bw, bh, hoverT, flash * 0.6f, GuiTheme.ACCENT, rowAlpha);
        if (ripple.isActive()) {
            GuiDraw.beginClip(bx, by, bw, bh);
            GuiDraw.ripple(ripple.getX(), ripple.getY(), bw * 0.75f, ripple.getProgress(),
                    alphaColor(GuiDraw.alpha(GuiTheme.ACCENT, 0xAA)));
            GuiDraw.endClip();
        }
        GuiDraw.popMatrix();
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton == 0 && isHovered(mouseX, mouseY)) {
            pressedAtMs = GuiAnim.millis();
            press.setVelocity(0f);
            ripple.trigger(mouseX, mouseY);
            if(setting.getName().equals("Clear All")&&GuiAnim.millis()>=confirmUntil){confirmUntil=GuiAnim.millis()+3000;return;}
            confirmUntil=0;setting.runMethod();
        }
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int state) {
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
    }

    /** Actions, not values: there is no default to return to. */
    @Override
    public boolean resettable() {
        return false;
    }
}

