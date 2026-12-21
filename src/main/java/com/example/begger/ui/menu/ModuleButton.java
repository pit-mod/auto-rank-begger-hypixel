package com.example.begger.ui.menu;


import com.example.begger.system.Module;
import com.example.begger.settings.impl.*;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A single module row inside a category panel: name on the left, keybind hint and an
 * iOS-style toggle on the right. Clicking the name selects the module so its options open
 * in the palette; clicking the toggle flips it.
 */
public class ModuleButton {

    private static final int NAME_INSET = 9;
    private static final int TOGGLE_MARGIN = 8;
    private static final long TOGGLE_DEBOUNCE_MS = 120L;

    public final Module module;
    public int x, y, width, height;

    /** Built once and reused by the palette. */
    public final List<Component> components = new ArrayList<>();
    private final String animKey;
    private long lastToggleClickMs=-1000;
    public boolean settingsOnly(){return module instanceof com.example.begger.system.impl.WebhookTestModule;}
    public String pageTitle(){return module.getName();}
    public String breadcrumb(){return "";}
    public boolean hasPage(){return false;}
    public boolean backPage(){return false;}
    public int pageDirection(){return 1;}
    public int pageRevision(){return 0;}
    public void clearPages(){}
    public void refreshVisibility(){}
    private void rebuildComponents(){
        if(settingsOnly()){
            components.add(new ButtonComponent(new ButtonSetting("Send test webhook",module,module::toggle)));
            return;
        }
        if(module instanceof com.example.begger.system.impl.RankBeggerModule)
            components.add(new ButtonComponent(new ButtonSetting("Position HUD",module,()->net.minecraft.client.Minecraft.getMinecraft().displayGuiScreen(new HudPosition()))));
        for(com.example.begger.settings.Setting setting:com.example.begger.RankBegger.settingsManager.getValuesByMod(module)){
            Component c;
            if(setting instanceof BooleanSetting)c=new BooleanComponent((BooleanSetting)setting);
            else if(setting instanceof NumberSetting)c=new SliderComponent((NumberSetting)setting);
            else if(setting instanceof SimpleModeSetting)c=new ModeComponent((SimpleModeSetting)setting);
            else if(setting instanceof ButtonSetting)c=new ButtonComponent((ButtonSetting)setting);
            else if(setting instanceof InputSetting)c=new InputComponent((InputSetting)setting);
            else continue;
            c.setAnimPrefix(animKey);components.add(c);
        }
    }

    private final PhysicsSpring toggleSpring = PhysicsSpring.iOSFluid(0f);
    private final PhysicsSpring hoverSpring = PhysicsSpring.iOSFluid(0f);
    private final GuiAnim.Ripple toggleRipple = new GuiAnim.Ripple();
    private float selectAnim;

    /** Click feedback: a brief lift of the row's own highlight, nothing drawn on top of it. */
    private float press;

    public ModuleButton(Module module, String frameKey, int x, int y, int width, int height) {
        this.module = module;
        this.animKey = frameKey + "/" + module.getName();
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.toggleSpring.snapTo(module.toggled ? 1f : 0f);
        rebuildComponents();
    }
    public void updatePosition(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public boolean matchesSearch(String query) {
        if (query == null || query.trim().isEmpty()) {
            return true;
        }
        // Name only: matching descriptions too surfaces confusing hits (searching "esp"
        // would pull in unrelated modules whose blurb happens to mention it).
        String q = query.toLowerCase(Locale.ROOT).trim();
        return module.getName().toLowerCase(Locale.ROOT).contains(q);
    }

    public String getAnimKey() {
        return animKey;
    }

    public int getHeight() {
        return height;
    }

    // ---------------------------------------------------------------- rendering

    private boolean primed;
    private long lastDrawnMs;

    public void render(int mouseX, int mouseY, boolean selected, boolean hoverable, float delta, float alpha) {
        boolean enabled = module.toggled;
        long frameMs = GuiAnim.millis();
        // A row scrolled out of view stops updating; if its module was switched meanwhile (the
        // config loading, another module turning it on), scrolling back to it used to play the
        // whole change at once. A row returning after a gap starts from its real state.
        if (lastDrawnMs != 0 && frameMs - lastDrawnMs > 120L) primed = false;
        lastDrawnMs = frameMs;
        if (!primed) {
            // Rows are built during loading, before the config switches modules on. A row first
            // drawn later (e.g. after scrolling to it) used to animate every switch from off to
            // on at once - the odd one-time animation. Start from the real state instead.
            primed = true;
            toggleSpring.snapTo(enabled ? 1f : 0f);
            hoverSpring.snapTo(0f);
            selectAnim = selected ? 1f : 0f;
        }
        boolean hovered = hoverable && isRowHovered(mouseX, mouseY);

        toggleSpring.setTarget(enabled ? 1f : 0f);
        hoverSpring.setTarget(hovered ? 1f : 0f);
        GuiMotion.animate(toggleSpring,delta);
        GuiMotion.animate(hoverSpring,delta);
        selectAnim = GuiAnim.approach(selectAnim, selected ? 1f : 0f, 30f, delta);
        if (!selected && selectAnim < 0.025f) selectAnim = 0f;

        float toggleAnim = toggleSpring.getCurrentValue();
        float hoverAnim = GuiAnim.clamp01(hoverSpring.getCurrentValue());
        selectAnim = GuiAnim.clamp01(selectAnim);

        press = Math.max(0f, press - delta * 5.5f);

        float bgStrength = Math.max(Math.max(hoverAnim * 0.60f, selectAnim * 0.78f), press * 0.65f);
        float squash = 1f - 0.025f * press;
        GuiDraw.pushScale(x + width / 2f, y + height / 2f, squash, squash);
        GuiChrome.rowHighlight(x + 3, y + 1, width - 6, height - 2, bgStrength, alpha);
        // Enabled modules carry a soft wash of their category colour, so on/off reads at a
        // glance down a whole panel and not only from the switches.
        float onWash = GuiAnim.clamp01(toggleSpring.getCurrentValue());
        if (onWash > 0.01f && !settingsOnly()) {
            int cat = GuiTheme.categoryColor(module.getCategory());
            GuiDraw.roundedRectGradient(x + 3, y + 1, x + 3 + (width - 6) * 0.7f, y + height - 1, 3f,
                    GuiDraw.withAlpha(GuiDraw.alpha(cat, 0x22), alpha * onWash), 0x00000000);
        }
        toggleRipple.update(delta, 1.7f);
        if (toggleRipple.isActive()) {
            // The glow is kept inside its own row. Unclipped it spilled into the rows around
            // it, and on rows near a panel's top or bottom edge the panel clip cut it off
            // part-way, so the same effect looked broken on some modules and fine on others.
            GuiDraw.beginClip(x + 3, y + 1, width - 6, height - 2);
            GuiDraw.bloom(toggleRipple.getX(), toggleRipple.getY(), width * 0.9f, toggleRipple.getProgress(),
                    GuiDraw.withAlpha(GuiTheme.TOGGLE_ON, alpha));
            GuiDraw.endClip();
        }
        // The marker is deliberately crisp. A glow bled into adjacent rows and made a
        // right-click selection look as though the row had jumped.
        GuiChrome.rowMarker(x + 4f, y + height / 2f, height - 6, GuiTheme.categoryColor(module.getCategory()),
                selectAnim, alpha * 0.92f);

        float toggleX = x + width - TOGGLE_MARGIN - IoSToggleRenderer.TRACK_W;
        float toggleY = y + (height - IoSToggleRenderer.TRACK_H) / 2f;

        float keyX = toggleX - 4f;
        int nameColor = GuiDraw.lerpColor(GuiTheme.TEXT_DIM, GuiTheme.TEXT, GuiAnim.clamp01(toggleAnim));
        nameColor = GuiDraw.lerpColor(nameColor, GuiTheme.TEXT, hoverAnim * 0.6f);
        // Keep text fixed; sliding labels during selection made palette changes look unstable.
        float nameX = x + NAME_INSET;
        float nameMax = Math.max(10f, keyX - 5f - nameX);
        GuiDraw.textFitScaled(module.getName(), nameX, y + (height - 8) / 2f + 0.5f, 1f, nameMax,
                GuiDraw.withAlpha(nameColor, alpha), false);

        if (settingsOnly()) {
            // No switch: the shared chevron, whose openness rotates it from pointing right
            // (closed, 0) to pointing down (open, 1). Driven straight off the clamped select
            // spring - no extra easing on top, which is what made the earlier caret overshoot
            // past vertical and jitter. The spring's own settle carries the motion.
            float cx = toggleX + IoSToggleRenderer.TRACK_W / 2f;
            float cy = y + height / 2f;
            int caretColor = GuiDraw.withAlpha(GuiDraw.lerpColor(
                    GuiDraw.lerpColor(GuiTheme.TEXT_MUTED, GuiTheme.TEXT_DIM, hoverAnim),
                    GuiTheme.ACCENT, selectAnim), alpha);
            GuiDraw.chevron(cx, cy, 5.0f, selectAnim, caretColor);
        } else {
            IoSToggleRenderer.draw(toggleX, toggleY, IoSToggleRenderer.TRACK_W, IoSToggleRenderer.TRACK_H,
                    toggleAnim, GuiTheme.TOGGLE_ON, alpha, hoverAnim * 0.8f);
        }
        GuiDraw.popMatrix();
    }

    /** Scrolling reveals existing rows. Never replay a hidden row's press or search fade. */
    void settleForScroll() {
        primed = false;
        press = 0f;
        toggleRipple.cancel();
        resultSlot = -1;
        resultPhase = 1f;
    }

    // A changed result fades into its final hit area without sliding over adjacent rows.
    private int resultSlot=-1;
    private float resultPhase=1;
    float resultOpacity(int slot,float dt){
        if(resultSlot>=0 && resultSlot!=slot)resultPhase=0;
        resultSlot=slot;
        resultPhase=GuiMotion.advance(resultPhase,dt,.12f);
        return 1f-.28f*(1f-GuiAnim.outCubic(resultPhase))*GuiMotion.pressStrength();
    }

    public boolean isRowHovered(int mouseX, int mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY < y + height;
    }

    /** Acknowledges a click on this row, whichever button it was. */
    public void press() {
        press = 1f;
    }


    public void toggleModule() {
        if (settingsOnly()) {
            return; // click is handled by the frame as an options-open, not a toggle.
        }
        long now = GuiAnim.millis();
        if (now - lastToggleClickMs < TOGGLE_DEBOUNCE_MS) {
            return;
        }
        lastToggleClickMs = now;
        module.toggle();
        if (module.toggled) {
            toggleRipple.trigger(x + width - TOGGLE_MARGIN - IoSToggleRenderer.TRACK_W / 2f, y + height / 2f);
        }
        // Fluid motion is interruptible but never overshoots the switch track.
        toggleSpring.setVelocity(0f);
    }

    public static String getDisplayLabel(Module module) {
        return module.getName();
    }
}