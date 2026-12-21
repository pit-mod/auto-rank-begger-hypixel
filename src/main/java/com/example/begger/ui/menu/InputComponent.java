package com.example.begger.ui.menu;

import com.example.begger.settings.impl.InputSetting;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.input.Keyboard;

public class InputComponent extends Component {
    private static InputComponent active;

    private final InputSetting input;
    private final TextInputHelper editor = new TextInputHelper();
    private boolean typing;

    public InputComponent(InputSetting setting) {
        super(setting);
        this.input = setting;
        editor.setText(setting.getContent());
    }

    public static void clearFocus() {
        Component.releaseTextCapture();
        if (active != null) {
            active.syncToSetting();
            active.typing = false;
            active = null;
        }
    }

    /** True while any control captures typed text (this field, or a slider value being typed). */
    public static boolean isTyping() {
        return active != null && active.typing || Component.capturingText();
    }

    public static void tickRepeatKeys() {
        if (active != null && active.typing) {
            active.editor.tickRepeatKeys();
            active.syncToSetting();
        }
    }

    private void syncToSetting() {
        input.setContent(editor.getText());
    }

    private void syncFromSetting() {
        editor.setText(input.getContent());
    }

    @Override
    public void render(int mouseX, int mouseY) {
        long now = GuiAnim.millis();
        float delta = Math.min(0.1f, (now - lastTimeMs) / 1000.0f);
        lastTimeMs = now;
        boolean hovered = isHovered(mouseX, mouseY);
        FontRenderer fr = com.example.begger.ui.menu.GuiDraw.font();
        boolean focused = typing && active == this;
        hoverAnim = GuiAnim.approach(hoverAnim, hovered ? 1f : 0f, 16f, delta);
        focusAnim = GuiAnim.approach(focusAnim, focused ? 1f : 0f, 16f, delta);

        GuiChrome.rowHighlight(x + 1, y + 1, width - 2, height - 2, hoverAnim * 0.55f, rowAlpha);

        int boxW = Math.min(80,Math.max(24,width/2));
        int boxH = 11;
        int boxX = x + width - boxW - 5;
        int boxY = y + (height - boxH) / 2;

        GuiDraw.textFitScaled(input.getName().equals("Notification endpoint")?"Webhook":input.getName(), x + GuiTheme.PADDING_X, y + (height - 8) / 2f + 0.5f, 1f,
                boxX - 5f - (x + GuiTheme.PADDING_X),
                GuiDraw.withAlpha(GuiDraw.lerpColor(GuiTheme.SETTINGS_TEXT, GuiTheme.TEXT, Math.max(hoverAnim * 0.6f, focusAnim)), rowAlpha), false);

        GuiChrome.inputField(boxX, boxY, boxW, boxH, hoverAnim, focusAnim, rowAlpha);

        if(input.getName().equals("Notification endpoint")){
            GuiDraw.textFitScaled(input.getContent().isEmpty()?"Paste URL":focused?"Hidden":"Saved",boxX+4,boxY+2,1,boxW-8,alphaColor(GuiTheme.TEXT_DIM),false);return;
        }
        if (focused) {
            String settingValue = input.getContent();
            if (settingValue == null) settingValue = "";
            if (!settingValue.equals(editor.getText())) editor.setText(settingValue);
            editor.drawWithin(fr, boxX + 4, boxY + 2, alphaColor(GuiTheme.TEXT), false, boxW-8);
        } else {
            String text = input.getContent();
            boolean empty = text == null || text.isEmpty();
            GuiDraw.textFitScaled(empty ? "Type..." : fr.trimStringToWidth(text, boxW - 8), boxX + 4, boxY + 2f, 1f, boxW - 8,
                    GuiDraw.withAlpha(empty ? GuiTheme.TEXT_FAINT : GuiTheme.TEXT_DIM, rowAlpha), false);
        }
    }

    private long lastTimeMs = GuiAnim.millis();
    private float hoverAnim, focusAnim;

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (!isHovered(mouseX, mouseY) || mouseButton != 0) {
            return;
        }

        FontRenderer fr = com.example.begger.ui.menu.GuiDraw.font();
        int boxW = Math.min(80,Math.max(24,width/2));
        int boxX = x + width - boxW - 5;

        if (active != this) {
            clearFocus();
            active = this;
            typing = true;
            syncFromSetting();
        }

        if (mouseX >= boxX) {
            editor.beginMouseSelection(mouseX, boxX + 4, fr);
        } else {
            editor.selectAll();
            editor.endMouseSelection();
        }
    }

    @Override
    public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (!typing || active != this || clickedMouseButton != 0) {
            return;
        }
        FontRenderer fr = com.example.begger.ui.menu.GuiDraw.font();
        int boxW = Math.min(80,Math.max(24,width/2));
        int boxX = x + width - boxW - 5;
        editor.updateMouseSelection(mouseX, boxX + 4, fr);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int state) {
        if (typing && active == this) {
            editor.endMouseSelection();
        }
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
        if (!typing || active != this) {
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_ESCAPE) {
            clearFocus();
            return;
        }
        if (editor.handleKeyTyped(typedChar, keyCode)) {
            syncToSetting();
        }
    }
}

