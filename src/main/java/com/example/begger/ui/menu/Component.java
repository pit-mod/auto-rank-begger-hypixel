package com.example.begger.ui.menu;

import com.example.begger.settings.Setting;

public abstract class Component {
    public Setting setting;
    public int x, y, width, height;
    
    public Component(Setting setting) {
        this.setting = setting;
    }
    
    public void updatePosition(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /** Rows are one line by default; taller controls (sliders, buttons) override this. */
    public int getPreferredHeight() {
        return GuiTheme.ROW_H;
    }

    /**
     * Extra height this control claims below its base row, e.g. an open dropdown's option list.
     * Zero for everything else, so the settings panel keeps its exact spacing unless a control is
     * actively expanded. The panel adds this to the row height so following rows are pushed down.
     */
    public int getExtraHeight() {
        return 0;
    }
    
    public abstract void render(int mouseX, int mouseY);
    public abstract void mouseClicked(int mouseX, int mouseY, int mouseButton);
    public abstract void mouseReleased(int mouseX, int mouseY, int state);

    public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
    }
    public abstract void keyTyped(char typedChar, int keyCode);
    
    public boolean isHovered(int mouseX, int mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }

    protected float rowAlpha = 1f;
    protected float rowSlideOffset = 0f;

    /**
     * Click acknowledgement for a settings control, mirroring the flash a module row gives in
     * the category panels. The category rows had it and the options in the settings panel did
     * not, so a click on a toggle or slider registered with no visual echo at all.
     */
    private float press;

    /** Fired by the palette when this control is clicked. */
    public void press() {
        press = 1f;
    }

    /** Decays the flash; call once per frame with the frame delta. */
    public void tickPress(float delta) {
        if (press > 0f) {
            press = Math.max(0f, press - delta * 5.5f);
        }
    }

    /** Current flash strength, 0..1. */
    public float pressLevel() {
        return press;
    }

    public void setRowAnim(float alpha, float slideOffset) {
        this.rowAlpha = alpha;
        this.rowSlideOffset = slideOffset;
    }

    protected void drawSmartText(String text, int drawX, int drawY, int color, int reserveRightPx) {
        int available = Math.max(1, width - reserveRightPx - (drawX - x));
        GuiText.drawFit(text, drawX, drawY, available, alphaColor(color));
    }

    protected int alphaColor(int color) {
        if (rowAlpha >= 0.999f) {
            return color;
        }
        int a = (color >> 24) & 0xFF;
        a = (int) (a * rowAlpha);
        return (a << 24) | (color & 0x00FFFFFF);
    }

    // ------------------------------------------------------------ text capture
    // One control at a time may capture typed text (an InputComponent, a slider whose value is
    // being typed in). The screens route keys to the palette and suppress their own shortcuts
    // while this is set, via InputComponent.isTyping().
    private static Component textCapture;

    public static boolean capturingText() {
        return textCapture != null;
    }

    public static void beginTextCapture(Component c) {
        if (textCapture != null && textCapture != c) {
            releaseTextCapture();
        }
        textCapture = c;
    }

    /** Ends any capture, letting the owner commit what was typed. */
    public static void releaseTextCapture() {
        Component c = textCapture;
        textCapture = null;
        if (c != null) {
            c.onTextCaptureLost();
        }
    }

    protected static boolean isCapturing(Component c) {
        return textCapture == c;
    }

    /** Called when this control loses text capture; commit or discard the edit. */
    public void onTextCaptureLost() {
    }

    // ------------------------------------------------------------ quick edits
    /** Whether middle-click may reset this row to its default and it shows a modified dot. */
    public boolean resettable() {
        return setting != null;
    }

    /** Ctrl+scroll adjustment; return true when the control consumed it. */
    public boolean nudge(int direction, boolean fine) {
        return false;
    }

    private long modifiedCheckedAt = -1000L;
    private boolean modifiedFlag;
    private float modifiedAnim;

    /**
     * Whether the setting differs from its default. Encoding a setting to compare is not free,
     * so the answer is refreshed at most every quarter second rather than every frame.
     */
    public boolean isModified() {
        long now = GuiAnim.millis();
        if (now - modifiedCheckedAt > 250L) {
            modifiedCheckedAt = now;
            modifiedFlag = resettable() && SettingDefaults.modified(setting);
        }
        return modifiedFlag;
    }

    /** Eased 0..1 presence of the modified marker. */
    public float modifiedLevel(float delta) {
        modifiedAnim = GuiAnim.approach(modifiedAnim, isModified() ? 1f : 0f, 12f, delta);
        return modifiedAnim;
    }

    /** Forces the next {@link #isModified()} to re-check, e.g. right after a reset. */
    public void invalidateModified() {
        modifiedCheckedAt = -1000L;
    }

    protected String animPrefix = "";

    public void setAnimPrefix(String prefix) {
        this.animPrefix = prefix == null ? "" : prefix;
    }
}


