package com.example.begger.ui.menu;


import com.example.begger.settings.impl.NumberSetting;
import org.lwjgl.input.Mouse;

/**
 * Value slider: label and a value pill on the top line, a full-width capsule track beneath.
 * The fill and the knob are spring-driven, so dragging feels weighted and releasing settles
 * rather than snapping.
 */
public class SliderComponent extends Component {

    static final int ROW_HEIGHT = 25;
    private void setRounded(double value){
        double mult=Math.pow(10,numSet.getDecimalPlaces());
        if(Double.isFinite(value))numSet.setValue(Math.round(Math.min(numSet.getMaxValue(),Math.max(numSet.getMinValue(),value))*mult)/mult);
    }
    private static final int TRACK_INSET = 7;

    private final NumberSetting numSet;
    private boolean dragging;

    private final PhysicsSpring fill = PhysicsSpring.iOSFluid(0f);
    private final PhysicsSpring knobScale = PhysicsSpring.iOSFluid(1f);
    private final PhysicsSpring hover = PhysicsSpring.iOSFluid(0f);
    private final GuiAnim.Ripple ripple = new GuiAnim.Ripple();

    private long lastTimeMs = GuiAnim.millis();
    private boolean primed;

    public SliderComponent(NumberSetting setting) {
        super(setting);
        this.numSet = setting;
    }

    @Override
    public int getPreferredHeight() {
        return ROW_HEIGHT;
    }

    private float trackX() {
        return x + TRACK_INSET;
    }

    private float trackW() {
        return Math.max(4f, width - TRACK_INSET * 2f);
    }

    private float valueRatio() {
        double span = numSet.getMaxValue() - numSet.getMinValue();
        if (span <= 0) {
            return 0f;
        }
        return (float) Math.max(0.0, Math.min(1.0, (numSet.getValue() - numSet.getMinValue()) / span));
    }

    @Override
    public void render(int mouseX, int mouseY) {
        long now = GuiAnim.millis();
        float delta = Math.min(0.1f, (now - lastTimeMs) / 1000.0f);
        lastTimeMs = now;

        if (Mouse.isCreated() && !Mouse.isButtonDown(0)) {
            dragging = false;
        }
        boolean hovered = isHovered(mouseX, mouseY);
        boolean active = hovered || dragging;

        if (!primed) {
            primed = true;
            fill.snapTo(valueRatio());
        }

        hover.setTarget(active ? 1f : 0f);
        knobScale.setTarget(dragging ? 1.45f : (hovered ? 1.2f : 1f));
        fill.setTarget(valueRatio());
        GuiMotion.animate(hover,delta);
        GuiMotion.animate(knobScale,delta);
        if (dragging) fill.snapTo(valueRatio()); else GuiMotion.animate(fill,delta);
        ripple.update(delta, 3.2f);

        float hoverT = GuiAnim.clamp01(hover.getCurrentValue());

        GuiChrome.rowHighlight(x + 1, y + 1, width - 2, height - 2, hoverT * 0.55f, rowAlpha);

        // --- Top line: label + value pill -----------------------------------
        String valStr = format(numSet.getValue());
        float pillScale = 1f + 0.12f * hoverT;
        float pillTextW = GuiDraw.textWidthScaled(valStr, 0.75f);
        float pillW = pillTextW + 9f;
        float pillH = 9f;
        float pillX = x + width - TRACK_INSET - pillW;
        float pillY = y + 3f;

        GuiDraw.textFitScaled(numSet.getName(), x + TRACK_INSET, y + 4f, 1f,
                pillX - 5f - (x + TRACK_INSET), alphaColor(GuiDraw.lerpColor(GuiTheme.SETTINGS_TEXT, GuiTheme.TEXT, hoverT * 0.6f)), false);

        editAnim = GuiAnim.approach(editAnim, editing ? 1f : 0f, 18f, delta);
        if (editing) {
            // Typing a value: the pill opens into a small field.
            float fieldW = Math.max(30f, GuiDraw.textWidthScaled(editor.getText(), 0.75f) + 12f);
            pillX = x + width - TRACK_INSET - fieldW;
            pillW = fieldW;
            pillH = 10f;
            pillY = y + 2.5f;
            GuiChrome.inputField(pillX, pillY, pillW, pillH, 0f, editAnim, rowAlpha);
            GuiDraw.pushScale(pillX + 3f, pillY + 2f, 0.75f, 0.75f);
            editor.drawWithin(GuiDraw.font(), (int) (pillX + 3f), (int) (pillY + 2f), alphaColor(GuiTheme.TEXT), true, (int) ((pillW - 6f) / 0.75f));
            GuiDraw.popMatrix();
        } else {
            GuiDraw.pushScale(pillX + pillW / 2f, pillY + pillH / 2f, pillScale, pillScale);
            boolean pillHovered = GuiChrome.inside(mouseX, mouseY, pillX - 1, pillY - 1, pillW + 2, pillH + 2);
            pillHover = GuiAnim.approach(pillHover, pillHovered ? 1f : 0f, 18f, delta);
            int pillBg = GuiDraw.lerpColor(GuiDraw.lerpColor(0x24FFFFFF, GuiTheme.ACCENT_MUTED, hoverT), GuiTheme.ACCENT, pillHover * 0.6f);
            GuiDraw.pill(pillX, pillY, pillW, pillH, alphaColor(pillBg));
            GuiDraw.textScaled(valStr, pillX + (pillW - pillTextW) / 2f, pillY + 1.5f, 0.75f,
                    alphaColor(GuiDraw.lerpColor(GuiTheme.TEXT_DIM, GuiTheme.TEXT, Math.max(hoverT, pillHover))), false);
            GuiDraw.popMatrix();
        }
        lastPillX = pillX; lastPillY = pillY; lastPillW = pillW; lastPillH = pillH;

        // --- Track ----------------------------------------------------------
        float tx = trackX();
        float tw = trackW();
        float th = 3.5f + 1.5f * hoverT;
        float ty = y + height - 7f - th / 2f;

        if (dragging) {
            updateDragValue(mouseX);
            fill.snapTo(valueRatio());
        }

        GuiDraw.pill(tx, ty, tw, th, alphaColor(GuiTheme.TRACK));

        float t = GuiAnim.clamp01(fill.getCurrentValue());
        float fillW = tw * t;
        if (fillW > 0.5f) {
            int c1 = GuiDraw.lerpColor(GuiTheme.accentDeep(), GuiTheme.ACCENT, hoverT);
            int c2 = GuiDraw.lerpColor(GuiTheme.ACCENT, GuiTheme.accentBright(), hoverT);
            GuiDraw.roundedRectGradient(tx, ty, tx + fillW, ty + th, th / 2f,
                    alphaColor(c1), alphaColor(c2));
        }

        // --- Knob -----------------------------------------------------------
        float knobX = tx + fillW;
        float knobY = ty + th / 2f;
        float knobR = 3.4f * knobScale.getCurrentValue();

        if (ripple.isActive()) {
            GuiDraw.ripple(ripple.getX(), ripple.getY(), 16f, ripple.getProgress(),
                    alphaColor(GuiTheme.ACCENT));
        }
        float halo = GuiAnim.clamp01((knobScale.getCurrentValue() - 1f) / 0.45f);
        if (halo > 0.01f) {
            GuiDraw.circle(knobX, knobY, knobR + 3.5f * halo, alphaColor(GuiDraw.withAlpha(GuiDraw.alpha(GuiTheme.ACCENT, 0x40), halo)));
        }
        GuiDraw.circle(knobX, knobY + 0.5f, knobR, alphaColor(0x55000000));
        GuiDraw.circle(knobX, knobY, knobR, alphaColor(0xFFFFFFFF));
        GuiDraw.circle(knobX, knobY, knobR * 0.42f, alphaColor(GuiTheme.ACCENT));
    }

    private String format(double value) {
        if (numSet.getDecimalPlaces() <= 0) {
            return String.valueOf((long) Math.round(value));
        }
        return String.format(java.util.Locale.US, "%." + numSet.getDecimalPlaces() + "f", value);
    }

    // ---------------------------------------------------------------- typed values
    private final TextInputHelper editor = new TextInputHelper();
    private boolean editing;
    private float editAnim, pillHover;
    private float lastPillX, lastPillY, lastPillW, lastPillH;

    private void beginEdit() {
        editing = true;
        editor.setText(format(numSet.getValue()));
        editor.selectAll();
        Component.beginTextCapture(this);
    }

    private void endEdit(boolean commit) {
        if (!editing) return;
        editing = false;
        if (commit) {
            try {
                String text = editor.getText().trim().replace(',', '.');
                if (!text.isEmpty()) setRounded(Double.parseDouble(text));
            } catch (RuntimeException ignored) {
                // Not a number (or out of range for the codec): keep the old value.
            }
        }
        if (isCapturing(this)) Component.releaseTextCapture();
    }

    @Override
    public void onTextCaptureLost() {
        endEdit(true);
    }

    @Override
    public boolean nudge(int direction, boolean fine) {
        double unit = Math.pow(10, -numSet.getDecimalPlaces());
        double step = fine ? unit : Math.max(unit, (numSet.getMaxValue() - numSet.getMinValue()) / 20.0);
        setRounded(numSet.getValue() + direction * step);
        return true;
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton == 0 && GuiChrome.inside(mouseX, mouseY, lastPillX - 1, lastPillY - 1, lastPillW + 2, lastPillH + 2)) {
            // Clicking the value lets you type an exact number.
            if (!editing) beginEdit();
            return;
        }
        if (editing) endEdit(true);
        if (isHovered(mouseX, mouseY) && mouseButton == 0) {
            dragging = true;
            knobScale.setVelocity(0f);
            ripple.trigger(mouseX, mouseY);
            updateDragValue(mouseX);
        }
    }

    @Override
    public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (dragging && clickedMouseButton == 0) {
            updateDragValue(mouseX);
        }
    }

    private void updateDragValue(int mouseX) {
        float tx = trackX();
        float tw = trackW();
        if (mouseX <= tx) {
            setRounded(numSet.getMinValue());
        } else if (mouseX >= tx + tw) {
            setRounded(numSet.getMaxValue());
        } else {
            double ratio = (mouseX - tx) / (double) tw;
            setRounded(numSet.getMinValue() + ratio * (numSet.getMaxValue() - numSet.getMinValue()));
        }
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int state) {
        dragging = false;
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
        if (!editing) return;
        if (keyCode == org.lwjgl.input.Keyboard.KEY_RETURN || keyCode == org.lwjgl.input.Keyboard.KEY_NUMPADENTER) {
            endEdit(true);
        } else if (keyCode == org.lwjgl.input.Keyboard.KEY_ESCAPE) {
            endEdit(false);
        } else if (typedChar < 32 || Character.isDigit(typedChar) || typedChar == '.' || typedChar == ',' || typedChar == '-') {
            editor.handleKeyTyped(typedChar, keyCode);
        }
    }
}

