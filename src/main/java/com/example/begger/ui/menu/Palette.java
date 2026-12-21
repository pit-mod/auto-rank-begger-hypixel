package com.example.begger.ui.menu;

import java.util.Collections;
import java.util.List;

/**
 * The options palette. Selecting a module row in a category panel retargets this panel to
 * that module's settings, keeping the category panels themselves free of nested drawers.
 */
public class Palette {

    private static final int BODY_PAD = 4;
    private static final int DESC_GAP = 3;

    public int x, y;
    public int width = GuiTheme.PALETTE_W;
    public boolean dragging;

    private ModuleButton target;
    /**
     * Set while the panel is animating shut. {@link #target} deliberately stays put for the
     * duration: the close used to null it immediately and the renderer then bailed out before
     * drawing anything, so the fade was computed every frame and never once shown.
     */
    private boolean closing;
    private int dragOffsetX, dragOffsetY;
    private float showAnim;
    private float contentAnim;
    private float headerHover;
    private float closeHover;
    private float backHover;
    // Page push/pop transition state.
    private final java.util.ArrayList<Component> lastRendered = new java.util.ArrayList<>();
    private List<Component> outgoing = Collections.emptyList();
    private List<String> outgoingDesc = Collections.emptyList();
    private String outgoingTitle = "", lastTitle = "";
    private float outgoingScroll;
    private float navT = 1f;
    private int navDir = 1;
    private final PhysicsSpring heightSpring = new PhysicsSpring(0f, 230f, 30.4f); // critically damped: resizes never wobble
    private float visualBody, navFromBody;
    private final PhysicsSpring arrowSpring = PhysicsSpring.iOSFluid(0f);
    private boolean heightPrimed;
    /** Direction the current page slid in from: 1 forward, -1 back, 0 for a new module. */
    private int slideDir;
    /** Smoothed drag state, so the panel lifts and catches light the way a category panel does. */
    private float liftAnim;
    private float scroll, targetScroll;
    private final PhysicsSpring scrollSpring=PhysicsSpring.iOSFluid(0);
    private final GuiScrollbar scrollbar=new GuiScrollbar();

    private int bodyTop, bodyHeight, panelHeight, maxScroll;
    private List<String> descLines = Collections.emptyList();
    private int pageRevision=-1;

    public Palette(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public ModuleButton getTarget() {
        // A panel on its way out is already gone as far as callers are concerned, so
        // right-clicking the same row again reopens it rather than closing it twice.
        return closing ? null : target;
    }

    public boolean isVisible() {
        return target != null || showAnim > 0.01f;
    }

    public void setTarget(ModuleButton button) {
        if (this.target == button && !closing) {
            return;
        }
        releaseInput();
        if (button != null && button != this.target) {
            // Opening a module always starts on its main page, not on whatever sub-page was
            // left open last time (which made Boxing look like it had lost its settings).
            button.clearPages();
        }
        this.closing = false;
        this.target = button;
        this.maxScroll = 0;
        scrollbar.layout(x + width, bodyTop, 0, 0, 0);
        this.scroll = 0f;
        this.targetScroll = 0f;scrollSpring.snapTo(0);
        this.contentAnim = 0f;
        this.slideDir = 0;
        this.navT = 1f;
        this.outgoing = Collections.emptyList();
        this.outgoingDesc = Collections.emptyList();
        this.lastRendered.clear();
        if (button != null) this.arrowSpring.snapTo(button.hasPage() ? 1f : 0f);
        this.pageRevision = button == null ? -1 : button.pageRevision();
        rebuildDescription();
    }

    public void close() {
        releaseInput();
        if (target != null) {
            closing = true;
        }
    }
    public boolean backPage(){if(target==null || closing || !target.hasPage())return false;releaseInput();return target.backPage();}

    private void releaseInput() {
        mouseReleased(-1,-1,0);
        InputComponent.clearFocus();
        
    }

    void rewrap() { rebuildDescription(); }

    private void rebuildDescription() {
        if (target == null) {
            descLines = Collections.emptyList();
            return;
        }
        // Inside a page the description becomes a breadcrumb, so you can always see where you are.
        String desc = target.hasPage() ? target.breadcrumb() : "";
        if (desc == null || desc.trim().isEmpty()) {
            descLines = Collections.emptyList();
            return;
        }
        // Wrapped against the pre-scale width so 0.75x text fills the body evenly.
        int wrapWidth = (int) ((width - BODY_PAD * 2 - 4) / 0.75f);
        descLines = GuiDraw.font().listFormattedStringToWidth(desc, wrapWidth);
    }

    // ---------------------------------------------------------------- rendering

    public void render(int mouseX, int mouseY, float delta, int screenBottom) {
        render(mouseX, mouseY, delta, screenBottom, 1f);
    }

    /**
     * @param exitAmount 1 while the GUI is open; falls to 0 during a dismissal, sliding the
     *                   palette back out to the right the way it came in
     */
    public void render(int mouseX, int mouseY, float delta, int screenBottom, float exitAmount) {
        boolean wanted = target != null && !closing;
        // Closing needs to finish decisively. A slow tail made a deselected row seem frozen
        // after a right-click even though the palette had no live content left.
        // Closing runs on its own fixed timeline (CLOSE_SECONDS) rather than an exponential
        // tail: the contents fade out first while the whole card shrinks toward its centre and
        // fades with it, then it is gone - decisive, but never an instant pop.
        if (wanted) {
            showAnim = GuiMotion.advance(showAnim,delta,.19f);
            closeT = 0f;
        } else {
            boolean animate = MenuStyle.animationsOn();
            closeT = animate ? Math.min(1f, closeT + delta * MenuStyle.animationSpeed() / CLOSE_SECONDS) : 1f;
            showAnim = Math.min(showAnim, 1f - closeT);
        }
        if (!wanted && closeT >= 1f) {
            closeT = 0f;
            showAnim = 0f;
            panelHeight = 0;
            target = null;
            closing = false;
            return;
        }
        if (target == null) {
            return;
        }
        y=Math.max(2,Math.min(y,screenBottom-GuiTheme.HEADER_H-24));
        float speed = MenuStyle.animationSpeed();
        boolean animate = MenuStyle.animationsOn();
        if(pageRevision!=target.pageRevision()){
            // A page change inside the same module plays a push/pop transition: the previous
            // page's live controls are kept for the length of the slide and drawn moving away.
            boolean pageNav = pageRevision >= 0 && animate && !lastRendered.isEmpty();
            if (pageNav) {
                // Every control of the old page is kept, with the place it was last drawn: a
                // control shared by both pages is drawn twice for the overlap, once where it was
                // and once where it now belongs, instead of jumping between the two.
                outgoing = new java.util.ArrayList<>(lastRendered);
                outgoingPos = new int[outgoing.size() * 4];
                for (int i = 0; i < outgoing.size(); i++) {
                    Component c = outgoing.get(i);
                    outgoingPos[i * 4] = c.x; outgoingPos[i * 4 + 1] = c.y;
                    outgoingPos[i * 4 + 2] = c.width; outgoingPos[i * 4 + 3] = c.height;
                }
                outgoingDesc = descLines;
                outgoingTitle = lastTitle;
                outgoingScroll = scroll;
                navDir = target.pageDirection() >= 0 ? 1 : -1;
                navT = 0f;
                navFromBody = heightSpring.getCurrentValue();
            }
            pageRevision=target.pageRevision();scroll=targetScroll=0;scrollSpring.snapTo(0);
            contentAnim = pageNav ? 1f : 0f;
            rebuildDescription();
        }
        target.refreshVisibility(); // live show/hide (e.g. perk boxes when Auto Perk toggles)
        if (navT < 1f) {
            navT = animate ? Math.min(1f, navT + delta * speed / NAV_SECONDS) : 1f;
            if (navT >= 1f) {
                outgoing = java.util.Collections.emptyList();
                outgoingDesc = java.util.Collections.emptyList();
            }
        }

        List<Component> components = target.components;
        int descH = descLines.isEmpty() ? 0 : Math.round(descLines.size() * 8f * 0.75f + 2f) + DESC_GAP;
        int rowsH = 0;
        for (Component comp : components) {
            rowsH += comp.getPreferredHeight() + comp.getExtraHeight();
        }
        int contentHeight = BODY_PAD + descH
                + (components.isEmpty() ? GuiTheme.ROW_H + 10 : rowsH)
                + BODY_PAD;

        float shown = GuiDraw.easeOutCubic(showAnim);

        int available = Math.max(0, screenBottom - (y + GuiTheme.HEADER_H));
        int fullBody = Math.min(contentHeight, available);
        // The panel's height springs between pages and modules instead of snapping, so the
        // card visibly grows or shrinks to fit what it now holds.
        if (!heightPrimed || showAnim < 0.05f || !animate) {
            heightSpring.snapTo(fullBody);
            heightPrimed = true;
        } else if (navT < 1f) {
            // During a page change the card eases between the two heights on one smooth S-curve
            // that starts as the old page begins to fade and lands as the new one settles.
            heightSpring.snapTo(navFromBody + (fullBody - navFromBody) * navHeight());
            heightSpring.setVelocity(0f);
        } else {
            heightSpring.setTarget(fullBody);
            heightSpring.update(delta * speed);
        }
        float animatedBody = Math.max(0f, Math.min(available, heightSpring.getCurrentValue()));
        // The body unfolds down out of the header on open and folds back into it on close.
        // Clipping carries the controls, so they never draw outside a half-open panel.
        float unfold = closing ? 1f : GuiAnim.outQuart(showAnim);
        // Drawn at sub-pixel height: rounding every frame made slow resizes visibly step.
        visualBody = unfold >= 0.999f ? animatedBody : animatedBody * unfold;
        bodyHeight = Math.round(visualBody);
        bodyTop = y + GuiTheme.HEADER_H;
        panelHeight = GuiTheme.HEADER_H + bodyHeight;

        // The reveal changes the clip and track height, never the scroll range or row width.
        maxScroll = Math.max(0, contentHeight - fullBody);
        if (maxScroll == 0) scrollSpring.snapTo(0f);
        targetScroll = Math.max(0f, Math.min(maxScroll, targetScroll));
        scrollSpring.setTarget(targetScroll);scrollSpring.update(delta);
        scroll = Math.max(0,Math.min(maxScroll,scrollSpring.getCurrentValue()));
        scrollbar.layout(x + width, bodyTop, bodyHeight, bodyHeight + maxScroll, scroll);

        float exit = GuiAnim.clamp01(exitAmount);
        float appear = shown * exit;
        float cardAppear = appear;
        if (closing) {
            cardAppear = (1f - GuiAnim.inCubic(closeT)) * exit;
            appear = (1f - GuiAnim.smoothstep(GuiAnim.clamp01(closeT / 0.6f))) * exit; // text and controls go first
        }
        contentAnim = GuiMotion.advance(contentAnim,delta,.19f);
        headerHover = GuiDraw.approach(headerHover,
                !closing && (isHeaderHovered(mouseX, mouseY) || dragging) ? 1f : 0f, 16f, delta);
        liftAnim = GuiDraw.approach(liftAnim, dragging ? 1f : 0f, 12f, delta);

        float closeScale = closing ? 1f - 0.38f * GuiAnim.inOutCubic(closeT) : 1f;
        GuiDraw.pushScale(x + width / 2f, y + (GuiTheme.HEADER_H + visualBody) / 2f, closeScale, closeScale);
        GuiChrome.card(x, y, width, GuiTheme.HEADER_H + visualBody, cardAppear, liftAnim);

        if (headerHover > 0.01f) {
            GuiDraw.roundedRect(x + 1, y + 1, x + width - 1, y + GuiTheme.HEADER_H,
                    GuiTheme.PANEL_RADIUS - 1, GuiDraw.withAlpha(GuiTheme.HEADER_BG, headerHover * appear));
        }

        // ---- header: the category dot morphs into a back arrow on a sub-page ----------------
        int dotColor = GuiTheme.categoryColor(target.module.getCategory());
        float dotY = y + GuiTheme.HEADER_H / 2f;
        float titleIn = GuiAnim.outCubic(GuiAnim.clamp01(contentAnim * 2.2f));
        arrowSpring.setTarget(target.hasPage() ? 1f : 0f);
        if (animate) arrowSpring.update(delta * speed); else arrowSpring.snapTo(arrowSpring.getTargetValue());
        float arrow = GuiAnim.clamp01(arrowSpring.getCurrentValue());
        backHover = GuiDraw.approach(backHover, target.hasPage() && mouseX >= x + 2 && mouseX < x + 18
                && isHeaderHovered(mouseX, mouseY) ? 1f : 0f, 16f, delta);
        if (arrow < 0.99f) {
            GuiChrome.dot(x + 9, dotY, dotColor, 1f - arrow, appear * (1f - arrow));
        }
        if (arrow > 0.01f) {
            GuiDraw.pushTranslate((1f - arrow) * 4f, 0f);
            GuiChrome.backArrow(x + 10, dotY, backHover, appear * arrow);
            GuiDraw.popMatrix();
        }

        float closeCx = x + width - 9f;
        float titleX = x + 16 + (1f - titleIn) * 4f;
        float titleY = y + (GuiTheme.HEADER_H - 8) / 2f + 0.5f;
        float titleMax = closeCx - 8f - titleX;
        if (navT < 1f) {
            // Titles cross-slide: the old one leaves toward where you came from, the new one
            // arrives from where you are going.
            GuiDraw.beginClip(x + 14, y, width - 30, GuiTheme.HEADER_H);
            float o = navOut(), in = navIn();
            GuiDraw.textFitScaled(outgoingTitle, titleX - navDir * 6f * GuiAnim.inCubic(o), titleY, 1f, titleMax,
                    GuiDraw.withAlpha(GuiTheme.TEXT, appear * (1f - GuiAnim.smoothstep(o))), false);
            GuiDraw.textFitScaled(target.pageTitle(), titleX + navDir * 8f * (1f - GuiAnim.outQuart(in)), titleY, 1f, titleMax,
                    GuiDraw.withAlpha(GuiTheme.TEXT, appear * GuiAnim.outCubic(in)), false);
            GuiDraw.endClip();
        } else {
            GuiDraw.textFitScaled(target.pageTitle(), titleX, titleY, 1f, titleMax,
                    GuiDraw.withAlpha(GuiTheme.TEXT, appear * titleIn), false);
        }

        closeHover = GuiDraw.approach(closeHover, isCloseHovered(mouseX, mouseY) ? 1f : 0f, 16f, delta);
        GuiChrome.closeButton(closeCx, dotY, closeHover, appear);

        if (visualBody <= 1f) {
            GuiDraw.popMatrix();
            return;
        }
        GuiChrome.separator(x, bodyTop, width, appear);

        GuiDraw.beginClip(x + 1, bodyTop + 1, width - 2, visualBody - 1);
        if (navT < 1f) {
            // Sequenced cross-fade: the old page fades out drifting a little away, then the new
            // page's rows fade in one after another drifting into place.
            float o = navOut();
            drawOutgoing(-navDir * 8f * GuiAnim.inCubic(o), appear * (1f - GuiAnim.smoothstep(o)));
            drawPage(mouseX, mouseY, delta, appear, 0f, components); // lays rows out even before they show
        } else {
            drawPage(mouseX, mouseY, delta, appear, 0f, components);
        }
        GuiDraw.endClip();

        lastRendered.clear();
        lastRendered.addAll(components);
        lastTitle = target.pageTitle();

        scrollbar.draw(mouseX,mouseY,delta,appear);
        GuiDraw.popMatrix();
    }

    private static final float CLOSE_SECONDS = 0.16f;
    private float closeT;

    private static final float NAV_SECONDS = 0.225f;
    private int[] outgoingPos = new int[0];

    /** Fade-out progress of the old page, over the first 40% of the change. */
    private float navOut() {
        return GuiAnim.clamp01(navT / 0.4f);
    }

    /** Fade-in progress of the new page, from 30% to the end (a short overlap keeps it fluid). */
    private float navIn() {
        return navT >= 1f ? 1f : GuiAnim.clamp01((navT - 0.3f) / 0.7f);
    }

    /** Height progress: one S-curve between the two heights across almost the whole change. */
    private float navHeight() {
        return GuiAnim.inOutCubic(GuiAnim.clamp01((navT - 0.05f) / 0.85f));
    }

    /** The live page: description, then each control with its press wash and modified dot. */
    private void drawPage(int mouseX, int mouseY, float delta, float appear, float offsetX, List<Component> components) {
        float cursorY = bodyTop + BODY_PAD - scroll;
        boolean nav = navT < 1f;
        float in = navIn();
        float slide = nav ? navDir * 10f * (1f - GuiAnim.outQuart(in))
                : slideDir * 18f * (1f - GuiAnim.outCubic(GuiAnim.clamp01(contentAnim * 2.0f)));
        GuiDraw.pushTranslate(offsetX + slide, 0f);
        float titleIn = nav ? GuiAnim.outCubic(GuiAnim.clamp01(in * 1.8f)) : GuiAnim.outCubic(GuiAnim.clamp01(contentAnim * 2.2f));
        for (String lineText : descLines) {
            GuiDraw.textScaled(lineText, x + BODY_PAD + 2, cursorY, 0.75f,
                    GuiDraw.withAlpha(GuiTheme.TEXT_MUTED, appear * titleIn), false);
            cursorY += 8f * 0.75f + 1f;
        }
        if (!descLines.isEmpty()) {
            cursorY += DESC_GAP;
        }
        if (components.isEmpty()) {
            GuiChrome.emptyState(x, cursorY + 12f, width, "No options for this module", appear);
        } else {
            // Rows cascade in as the palette settles on a new module.
            float reveal = nav ? in : GuiAnim.clamp01(contentAnim);
            // Page changes stagger only the first rows and cap the spread, so a long page does
            // not trickle in; module switches keep the original cascade.
            int n = nav ? Math.min(components.size(), 8) : components.size();
            for (int i = 0; i < components.size(); i++) {
                Component comp = components.get(i);
                int rowH = comp.getPreferredHeight() + comp.getExtraHeight();
                float t = GuiAnim.outCubic(GuiAnim.stagger(reveal, Math.min(i, n - 1), n, nav ? 0.6f : 0.55f));
                comp.setRowAnim(appear * t, 0f);
                comp.updatePosition(x + 2, Math.round(cursorY), width - 4 - (maxScroll > 0 ? 6 : 0), rowH);
                comp.tickPress(delta);
                if (cursorY + rowH >= bodyTop && cursorY <= bodyTop + bodyHeight && t > 0.001f) {
                    float pl = comp.pressLevel();
                    if (pl > 0.01f) {
                        GuiDraw.roundedRect(x + 3, cursorY + 1, x + width - 3, cursorY + rowH - 1, 3f,
                                GuiDraw.withAlpha(GuiDraw.lerpColor(GuiTheme.ROW_BG,
                                        GuiTheme.ROW_BG_SELECTED, pl), appear * t));
                    }
                    GuiDraw.pushTranslate(0,cursorY-Math.round(cursorY)+(nav ? 3f * (1f - t) : 0f));
                    comp.render(mouseX, mouseY);
                    // A small accent dot marks settings changed from their default
                    // (middle-click a row to reset it).
                    float mod = comp.modifiedLevel(delta);
                    if (mod > 0.01f) {
                        float cy = comp instanceof SliderComponent
                                ? comp.y + 8f : comp.y + comp.getPreferredHeight() / 2f;
                        GuiDraw.circle(x + 4.4f, cy, 1.25f * GuiAnim.outBackSoft(mod),
                                GuiDraw.withAlpha(GuiTheme.ACCENT, appear * t * mod));
                    }
                    GuiDraw.popMatrix();
                } else {
                    comp.modifiedLevel(delta);
                }
                cursorY += rowH;
            }
        }
        GuiDraw.popMatrix();
    }

    /** The page being navigated away from, drawn where it last was, inert to the pointer. */
    private void drawOutgoing(float offsetX, float alpha) {
        if (alpha <= 0.004f) return;
        GuiDraw.pushTranslate(offsetX, 0f);
        // The old page settles back very slightly as it fades, so it reads as receding.
        float sc = 1f - 0.02f * GuiAnim.inCubic(navOut());
        GuiDraw.pushScale(x + width / 2f, bodyTop + 20f, sc, sc);
        float cursorY = bodyTop + BODY_PAD - outgoingScroll;
        for (String lineText : outgoingDesc) {
            GuiDraw.textScaled(lineText, x + BODY_PAD + 2, cursorY, 0.75f,
                    GuiDraw.withAlpha(GuiTheme.TEXT_MUTED, alpha), false);
            cursorY += 8f * 0.75f + 1f;
        }
        for (int i = 0; i < outgoing.size(); i++) {
            Component comp = outgoing.get(i);
            int cy = outgoingPos[i * 4 + 1], ch = outgoingPos[i * 4 + 3];
            if (cy + ch < bodyTop || cy > bodyTop + visualBody) continue;
            comp.updatePosition(outgoingPos[i * 4], cy, outgoingPos[i * 4 + 2], ch);
            comp.setRowAnim(alpha, 0f);
            comp.render(-10000, -10000);
        }
        GuiDraw.popMatrix();
        GuiDraw.popMatrix();
    }

    // ------------------------------------------------------------------- input

    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        // A closing panel is still on screen for its dismissal but is no longer a control:
        // leaving it clickable meant the fade swallowed clicks meant for the panel behind it.
        if (target == null || closing || !isPanelHovered(mouseX, mouseY)
                && !isDropdownOptionHovered(mouseX, mouseY)) {
            return false;
        }

        if (navT<.3f && isBodyHovered(mouseX,mouseY)) return true;
        if (isCloseHovered(mouseX, mouseY) && mouseButton == 0) {
            close();
            return true;
        }
        if (mouseButton == 2 && isBodyHovered(mouseX, mouseY)) {
            // Middle-click resets the row under the pointer to its default.
            for (Component comp : target.components) {
                if (comp.resettable() && comp.isHovered(mouseX, mouseY)) {
                    SettingDefaults.reset(comp.setting);
                    comp.invalidateModified();
                    comp.press();
                    target.refreshVisibility();
                    return true;
                }
            }
        }
        if(target.hasPage() && mouseButton==0 && mouseX>=x+2 && mouseX<x+18 && isHeaderHovered(mouseX,mouseY)){
            releaseInput();target.backPage();return true;
        }

        if (isHeaderHovered(mouseX, mouseY)) {
            if (mouseButton == 0) {
                dragging = true;
                dragOffsetX = mouseX - x;
                dragOffsetY = mouseY - y;
            }
            return true;
        }

        if (!isDropdownOptionHovered(mouseX,mouseY) && scrollbar.press(mouseX,mouseY,mouseButton)) {
            scroll=targetScroll=scrollbar.position();scrollSpring.snapTo(scroll);return true;
        }

        if (isBodyHovered(mouseX, mouseY) || isDropdownOptionHovered(mouseX, mouseY)) {
            int revision=target.pageRevision();
            for (Component comp : new java.util.ArrayList<>(target.components)) {
                if (comp.isHovered(mouseX, mouseY)) {
                    comp.press();
                }
                if(comp.y+comp.height>bodyTop+1&&comp.y<bodyTop+bodyHeight)comp.mouseClicked(mouseX, mouseY, mouseButton);
                if(revision!=target.pageRevision())break;
            }
        }
        return true;
    }

    public void mouseReleased(int mouseX, int mouseY, int state) {
        if (state == 0) {
            dragging = false;
            scrollbar.release();
        }
        if (target != null) {
            for (Component comp : target.components) {
                comp.mouseReleased(mouseX, mouseY, state);
            }
        }
    }

    public void mouseClickMove(int mouseX, int mouseY, int button, long timeSinceLastClick) {
        if (closing) {
            return;
        }
        if (target == null) {
            return;
        }
        if (scrollbar.captured() && button == 0) {
            scroll=targetScroll=scrollbar.drag(mouseY);scrollSpring.snapTo(scroll);
            return;
        }
        for (Component comp : target.components) {
            comp.mouseClickMove(mouseX, mouseY, button, timeSinceLastClick);
        }
    }

    public void keyTyped(char typedChar, int keyCode) {
        if (target == null) {
            return;
        }
        for (Component comp : target.components) {
            comp.keyTyped(typedChar, keyCode);
        }
    }

    public void updateDrag(int mouseX, int mouseY, int screenWidth, int screenHeight) {
        if (scrollbar.captured() && org.lwjgl.input.Mouse.isButtonDown(0)) {
            scroll = targetScroll = scrollbar.drag(mouseY);
            scrollSpring.snapTo(scroll);
        }
        if (!dragging) {
            return;
        }
        x = Math.max(2, Math.min(screenWidth - width - 2, mouseX - dragOffsetX));
        y = Math.max(2, Math.min(screenHeight - GuiTheme.HEADER_H - 2, mouseY - dragOffsetY));
    }

    public boolean isScrolling(){return scrollbar.captured();}

    /** Ctrl+scroll over a slider, mode or switch adjusts it in place; Shift makes it fine. */
    public boolean nudge(int mouseX, int mouseY, int direction, boolean fine) {
        if (target == null || closing || !isBodyHovered(mouseX, mouseY)) return false;
        for (Component comp : target.components) {
            if (comp.isHovered(mouseX, mouseY) && comp.nudge(direction, fine)) {
                comp.press();
                return true;
            }
        }
        return false;
    }

    public boolean scroll(int mouseX, int mouseY, float amount) {
        if (closing) {
            return false;
        }
        if (target == null || !isBodyHovered(mouseX, mouseY) || maxScroll == 0) {
            return false;
        }
        targetScroll = Math.max(0f, Math.min(maxScroll, targetScroll + amount));
        return true;
    }

    /** False while dismissing, so nothing outside treats a fading panel as live. */
    public boolean isClosing() {
        return closing;
    }

    public boolean isHeaderHovered(int mouseX, int mouseY) {
        return target != null && mouseX >= x && mouseX <= x + width
                && mouseY >= y && mouseY < y + GuiTheme.HEADER_H;
    }

    public boolean isBodyHovered(int mouseX, int mouseY) {
        return target != null && mouseX >= x && mouseX <= x + width
                && mouseY >= bodyTop && mouseY < bodyTop + bodyHeight;
    }

    public boolean isPanelHovered(int mouseX, int mouseY) {
        return target != null && mouseX >= x && mouseX <= x + width
                && mouseY >= y && mouseY < y + panelHeight;
    }

    private boolean isDropdownOptionHovered(int mouseX, int mouseY) {
        return false;
    }

    private boolean isCloseHovered(int mouseX, int mouseY) {
        float cx = x + width - 9f;
        float cy = y + GuiTheme.HEADER_H / 2f;
        return Math.abs(mouseX + 0.5f - cx) <= 5f && Math.abs(mouseY + 0.5f - cy) <= 5f;
    }
}
