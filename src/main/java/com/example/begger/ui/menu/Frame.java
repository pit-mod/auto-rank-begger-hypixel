package com.example.begger.ui.menu;


import com.example.begger.system.Category;
import com.example.begger.system.Module;


import java.util.ArrayList;
import java.util.List;

/**
 * One category panel: a draggable header (dot, name, enabled counter) over a scrollable
 * list of module rows. The panel eases in as a unit and its rows cascade in behind it.
 */
public class Frame {

    /** Notified when a row is clicked so the owner can retarget the options palette. */
    public interface SelectionListener {
        void onModuleSelected(ModuleButton button);
    }

    private static final int ROW_PAD = 3;
    private static final int DOT_X = 9;

    public final Category category;
    public int x, y, width;
    public boolean open = true;
    public boolean dragging;

    public final List<ModuleButton> buttons = new ArrayList<>();

    private int dragOffsetX, dragOffsetY;

    private final PhysicsSpring openSpring = PhysicsSpring.iOSFluid(1f);
    private final PhysicsSpring headerHoverSpring = PhysicsSpring.iOSFluid(0f);
    private final PhysicsSpring dotSpring = PhysicsSpring.iOSFluid(1f);
    private final PhysicsSpring scrollSpring = PhysicsSpring.iOSFluid(0f);
    private final PhysicsSpring enabledSpring = PhysicsSpring.iOSFluid(0f);

    /** 0..1 cascade of the row list; reset whenever the visible set changes. */
    private float rowCascade = 0f;
    private int lastVisibleCount = -1;
    private String renderedQuery;
    private float filteredHeight=-1;
    private float targetScroll;
    private boolean scrollingRows;
    private int scrollPointerX = Integer.MIN_VALUE, scrollPointerY;
    private final GuiScrollbar scrollbar=new GuiScrollbar();
    private float liftAnim;

    // Geometry from the last render pass — input handling reuses it so hit tests can never
    // disagree with what is actually on screen.
    private int bodyTop, bodyHeight, panelHeight, maxScroll;

    /** Set for the Favourites panel, which has no category of its own. */
    private String customTitle;
    public boolean compact;
    private int customColor;

    public static Frame favourites(int x, int y, int width) {
        Frame frame = new Frame(null, x, y, width);
        frame.customTitle = "Favourites";
        frame.customColor = 0xFFF5C542;
        return frame;
    }

    public boolean isFavourites() {
        return customTitle != null;
    }

    public Frame(Category category, int x, int y, int width) {
        this.category = category;
        this.x = x;
        this.y = y;
        this.width = width;
    }

    // The visible set was recomputed (and every module name lower-cased) four or five times a
    // frame by the render, hover, tooltip and visibility passes. It only changes when the query
    // or the button list does, so it is cached against both. Callers must not mutate it.
    void invalidateRows() { cachedSize=-1; }
    private String cachedQuery;
    private int cachedSize = -1;
    private List<ModuleButton> cachedVisible = new ArrayList<>();

    public List<ModuleButton> getVisibleButtons(String query) {
        String q = query == null ? "" : query;
        if (cachedSize != buttons.size() || !q.equals(cachedQuery)) {
            List<ModuleButton> out = new ArrayList<>();
            for (ModuleButton b : buttons) {
                if (b.matchesSearch(q)) {
                    out.add(b);
                }
            }
            cachedVisible = out;
            cachedQuery = q;
            cachedSize = buttons.size();
        }
        return cachedVisible;
    }

    public boolean hasVisibleButtons(String query) {
        // An empty Favourites panel still shows (with a hint) until a search hides it.
        if (isFavourites() && buttons.isEmpty()) return query == null || query.isEmpty();
        return !getVisibleButtons(query).isEmpty();
    }

    public int getPanelHeight() {
        return panelHeight;
    }

    /** Replays the row cascade — used when the GUI reopens. */
    public void resetIntro() {
        rowCascade = 0f;
        lastVisibleCount = -1;
        filteredHeight=-1;renderedQuery=null;scrollingRows=false;
        scrollPointerX=Integer.MIN_VALUE;
    }

    // ---------------------------------------------------------------- rendering

    public void render(int mouseX, int mouseY, String query, float delta, int screenBottom,
                       Module selected, float reveal) {
        render(mouseX, mouseY, query, delta, screenBottom, selected, reveal, false);
    }

    /**
     * @param reveal  0..1 entrance progress, or — when {@code exiting} — 1..0 dismissal
     *                progress, which may briefly exceed 1 to give the collapse its
     *                anticipation pop
     * @param exiting true while the panel is being dismissed: it lifts toward its own header
     *                and shrinks, rather than replaying the entrance backwards
     */
    public void render(int mouseX, int mouseY, String query, float delta, int screenBottom,
                       Module selected, float reveal, boolean exiting) {
        List<ModuleButton> visible = getVisibleButtons(query);

        if (visible.size() != lastVisibleCount) {
            // Only replay the cascade when rows first appear; a search reflow glides instead.
            if (lastVisibleCount < 0) {
                rowCascade = 0f;
            }
            lastVisibleCount = visible.size();
        }
        rowCascade = GuiMotion.advance(rowCascade,delta,.235f);

        int contentHeight = Math.max(visible.isEmpty() && isFavourites() ? 1 : 0, visible.size()) * GuiTheme.ROW_H + ROW_PAD * 2;
        int available = Math.max(0, screenBottom - (y + GuiTheme.HEADER_H));
        // Measured from the content alone. This used to collapse to zero the instant the
        // panel was closed, which meant the open spring was multiplied by nothing on the very
        // first frame of the collapse: the body vanished in one frame and no amount of easing
        // downstream could have shown it, because there was never anything left to ease.
        int fullBody;
        if (contentHeight <= available) {
            fullBody = contentHeight;
        } else {
            // Clip on a row boundary so the list never ends on a half-drawn row.
            int rows = Math.max(1, (available - ROW_PAD * 2) / GuiTheme.ROW_H);
            fullBody = rows * GuiTheme.ROW_H + ROW_PAD * 2;
        }

        openSpring.setTarget(open ? 1f : 0f);
        GuiMotion.animate(openSpring,delta);
        float openT = GuiAnim.clamp01(openSpring.getCurrentValue());

        if(renderedQuery!=null && !renderedQuery.equals(query)){
            targetScroll=0;scrollSpring.snapTo(0);scrollbar.release();scrollingRows=false;
        }
        renderedQuery=query;
        if(filteredHeight<0 || !MenuStyle.navigationAnimations() || MenuStyle.reducedNavigation())
            filteredHeight=fullBody;
        else filteredHeight=GuiMotion.approach(filteredHeight,fullBody,28f,delta);
        filteredHeight=Math.min(filteredHeight,Math.max(fullBody,available));
        if(Math.abs(filteredHeight-fullBody)<.05f)filteredHeight=fullBody;
        bodyHeight = Math.round(filteredHeight * openT);
        bodyTop = y + GuiTheme.HEADER_H;
        panelHeight = GuiTheme.HEADER_H + bodyHeight;

        // The reveal changes the clip and track height, never the scroll range or row width.
        maxScroll = Math.max(0, contentHeight - fullBody);
        if (maxScroll == 0) scrollSpring.snapTo(0f);
        targetScroll = Math.max(0f, Math.min(maxScroll, targetScroll));
        scrollSpring.setTarget(targetScroll);
        GuiMotion.animate(scrollSpring,delta);
        float scroll = Math.max(0,Math.min(maxScroll,scrollSpring.getCurrentValue()));
        scrollbar.layout(x + width, bodyTop, bodyHeight, bodyHeight + maxScroll, scroll);
        if (scrollingRows && !scrollbar.captured() && Math.abs(scroll-targetScroll)<.05f
                && Math.abs(scrollSpring.getVelocity())<1f) scrollingRows=false;

        boolean headerHovered = isHeaderHovered(mouseX, mouseY);
        headerHoverSpring.setTarget(headerHovered || dragging ? 1f : 0f);
        GuiMotion.animate(headerHoverSpring,delta);
        float headerHover = GuiAnim.clamp01(headerHoverSpring.getCurrentValue());

        dotSpring.setTarget(headerHovered ? 1.12f : 1f);
        GuiMotion.animate(dotSpring,delta);

        // Dragging lifts the panel: bigger shadow, slight scale.
        liftAnim = GuiDraw.approach(liftAnim, dragging ? 1f : 0f, 12f, delta);

        // --- Panel entrance / dismissal ---------------------------------------
        // The shared entrance (rise + scale about the panel's own centre) and its dismissal.
        float appear;
        float pivotY = y + Math.min(panelHeight, 120) / 2f;
        if (exiting) {
            appear = (float) Math.pow(GuiAnim.clamp01(reveal), 0.75);
            if (appear <= 0.001f) {
                return;
            }
            GuiIntro.pushExit(1f - GuiAnim.clamp01(reveal), x + width / 2f, pivotY);
        } else {
            appear = GuiAnim.clamp01(reveal);
            if (appear <= 0.001f) {
                return;
            }
            GuiIntro.push(reveal, x + width / 2f, pivotY);
        }
        if (liftAnim > 0.01f) {
            float s = 1f + 0.015f * liftAnim;
            GuiDraw.pushScale(x + width / 2f, y + panelHeight / 2f, s, s);
        } else {
            GuiDraw.pushScale(0, 0, 1f, 1f);
        }

        // Panel surface. Routed through the shared card so a category panel is built from the
        // same parts as every other surface in the mod; drawing its own fill here is what kept
        // the panels flat while the top bar had already moved to glass.
        GuiChrome.card(x, y, width, panelHeight, appear, liftAnim);

        if (headerHover > 0.01f) {
            GuiDraw.roundedRect(x + 1, y + 1, x + width - 1, y + GuiTheme.HEADER_H,
                    GuiTheme.PANEL_RADIUS - 1,
                    GuiDraw.withAlpha(GuiTheme.HEADER_BG, headerHover * appear));
        }

        // Header: haloed category dot + name + enabled counter, as on every card.
        int dotColor = isFavourites() ? customColor : GuiTheme.categoryColor(category);
        float dotY = y + GuiTheme.HEADER_H / 2f;
        float dotScale = dotSpring.getCurrentValue();
        GuiChrome.dot(x + DOT_X, dotY, dotColor, dotScale, appear);

        String title = compact?"Modules":isFavourites() ? customTitle : toTitleCase(category.name());
        GuiDraw.textScaled(title, x + DOT_X + 7, y + (GuiTheme.HEADER_H - 8) / 2f + 0.5f, 1f,
                GuiDraw.withAlpha(GuiDraw.lerpColor(GuiTheme.TEXT_DIM, GuiTheme.TEXT, 0.7f + 0.3f * headerHover), appear), false);

        int enabledCount = countEnabled();
        String counter = enabledCount + "/" + buttons.size();
        float counterScale = 0.75f;
        float counterW = GuiDraw.textWidthScaled(counter, counterScale);
        GuiChrome.badge(counter, x + width - 9 - counterW, y + (GuiTheme.HEADER_H - 8f * counterScale) / 2f,
                open ? (enabledCount > 0 ? GuiDraw.lerpColor(GuiTheme.TEXT_MUTED, dotColor, 0.55f) : GuiTheme.TEXT_FAINT) : dotColor,
                appear, !open || enabledCount > 0);
        // Collapse chevron: points down when open, right when collapsed; shows on hover.
        if (headerHover > 0.02f || !open) {
            GuiDraw.chevron(x + width - 18 - counterW, y + GuiTheme.HEADER_H / 2f, 4.5f, openT,
                    GuiDraw.withAlpha(GuiTheme.TEXT_MUTED, appear * Math.max(headerHover, open ? 0f : 0.7f)));
        }
        // Enabled-modules meter along the header edge, springing as modules are toggled.
        enabledSpring.setTarget(buttons.isEmpty() ? 0f : enabledCount / (float) buttons.size());
        GuiMotion.animate(enabledSpring,delta);
        float meter = GuiAnim.clamp01(enabledSpring.getCurrentValue());
        if (meter > 0.005f) {
            float mx1 = x + 4f, mx2 = x + 4f + (width - 8f) * meter, my = y + GuiTheme.HEADER_H - 1f;
            GuiDraw.roundedRectGradient(mx1, my, mx2, my + 1.4f, 0.7f,
                    GuiDraw.withAlpha(GuiDraw.alpha(dotColor, 0x30), appear), GuiDraw.withAlpha(dotColor, appear * 0.9f));
        }

        if (bodyHeight <= 1) {
            GuiDraw.popMatrix();
            GuiDraw.popMatrix();
            GuiDraw.popMatrix();
            return;
        }
        GuiChrome.separator(x, bodyTop, width, appear);

        // --- Rows -------------------------------------------------------------
        GuiDraw.beginClip(x + 1, bodyTop + 1, width - 2, bodyHeight - 1);
        float rowY = bodyTop + ROW_PAD - scroll;
        for (int i = 0; i < visible.size(); i++) {
            ModuleButton button = visible.get(i);
            int ry = Math.round(rowY);
            button.updatePosition(x, ry, width - (maxScroll > 0 ? 6 : 0), GuiTheme.ROW_H);
            rowY += GuiTheme.ROW_H;
            if (ry + GuiTheme.ROW_H < bodyTop || ry > bodyTop + bodyHeight) {
                continue; // off-screen inside the clip window
            }
            // Opening cascades the rows in from the top; collapsing plays the same stagger
            // backwards from the bottom, so the list peels away instead of simply being
            // clipped off as the body shrinks past it.
            int n = Math.max(1, visible.size());
            float rowT;
            if (open) {
                rowT = GuiAnim.outCubic(GuiAnim.stagger(rowCascade, i, n, 0.45f));
            } else {
                rowT = 1f - GuiAnim.inCubic(GuiAnim.stagger(1f - openT, n - 1 - i, n, 0.45f));
            }
            if (rowT <= 0.001f) {
                continue;
            }
            boolean hoverable = !scrollingRows && !scrollbar.hit(mouseX, mouseY) && isBodyHovered(mouseX, mouseY);
            float opacity=button.resultOpacity(i,delta);
            GuiDraw.pushTranslate(-(1f - rowT) * 10f, rowY - GuiTheme.ROW_H - ry);
            button.render(mouseX, mouseY, selected == button.module, hoverable, delta, appear * rowT * opacity);
            GuiDraw.popMatrix();
        }
        if (visible.isEmpty() && isFavourites()) {
            float hy = bodyTop + ROW_PAD + (GuiTheme.ROW_H - 8f * 0.68f) / 2f;
            GuiIcons.draw(GuiIcons.STAR, x + 11f, hy + 2.7f, 8f, GuiDraw.withAlpha(GuiTheme.TEXT_FAINT, appear * openT));
            GuiDraw.textFitScaled("Middle-click a module to pin it", x + 18f, hy, 0.68f, width - 24f,
                    GuiDraw.withAlpha(GuiTheme.TEXT_FAINT, appear * openT), false);
        }
        GuiDraw.endClip();

        scrollbar.draw(mouseX,mouseY,delta,appear);

        GuiDraw.popMatrix();
        GuiDraw.popMatrix();
        GuiDraw.popMatrix();
    }

    private int countEnabled() {
        int n = 0;
        for (ModuleButton b : buttons) {
            if (b.module.toggled) {
                n++;
            }
        }
        return n;
    }

    private static String toTitleCase(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        return input.substring(0, 1).toUpperCase() + input.substring(1).toLowerCase();
    }

    // ------------------------------------------------------------------- input

    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton, String query, SelectionListener listener) {
        if (!isPanelHovered(mouseX, mouseY)) {
            return false;
        }

        if (isHeaderHovered(mouseX, mouseY)) {
            if (mouseButton == 0) {
                dragging = true;
                dragOffsetX = mouseX - x;
                dragOffsetY = mouseY - y;
            } else if (mouseButton == 1) {
                open = !open;
                openSpring.setVelocity(open ? 4f : -4f);
                if (open) {
                    rowCascade = 0f;
                }
            }
            return true;
        }

        if (scrollbar.press(mouseX, mouseY, mouseButton)) {
            beginScroll();
            targetScroll = scrollbar.position();
            scrollSpring.snapTo(targetScroll);
            return true;
        }
        if (bodyHeight > 1 && isBodyHovered(mouseX, mouseY)) {
            for (ModuleButton button : getVisibleButtons(query)) {
                if (!button.isRowHovered(mouseX, mouseY)) {
                    continue;
                }
                button.press();
                if (button.settingsOnly()) {
                    // A settings-only row has nothing to toggle: either click opens its options.
                    if (listener != null) {
                        listener.onModuleSelected(button);
                    }
                } else if (mouseButton == 0) {
                    // Left-click anywhere on the row toggles the module, including the pill.
                    button.toggleModule();
                } else if (mouseButton == 1) {
                    // Right-click opens the module's options in the palette.
                    if (listener != null) {
                        listener.onModuleSelected(button);
                    }
                }
                return true;
            }
        }
        return true; // swallow clicks that land on the panel but miss a row
    }

    public void mouseReleased(int mouseX, int mouseY, int state) {
        if (state == 0) {
            dragging = false;scrollbar.release();
        }
    }

    public void updateDrag(int mouseX, int mouseY, int screenWidth, int screenHeight) {
        if(scrollbar.captured()){targetScroll=scrollbar.drag(mouseY);scrollSpring.snapTo(targetScroll);}
        if (!dragging) {
            return;
        }
        x = Math.max(2, Math.min(screenWidth - width - 2, mouseX - dragOffsetX));
        y = Math.max(GuiChrome.contentTop(), Math.min(screenHeight - GuiTheme.FOOTER_H - GuiTheme.HEADER_H - GuiTheme.ROW_H - 10, mouseY - dragOffsetY));
    }

    public boolean isScrolling(){return scrollbar.captured();}

    private void beginScroll() {
        if (scrollingRows) return;
        scrollingRows = true;
        rowCascade = 1f;
        for (ModuleButton button : buttons) button.settleForScroll();
    }

    public boolean scroll(int mouseX, int mouseY, float amount) {
        if (!isBodyHovered(mouseX, mouseY) || maxScroll == 0) {
            return false;
        }
        float next = Math.max(0f, Math.min(maxScroll, targetScroll + amount));
        if (next != targetScroll) {
            beginScroll();
            scrollPointerX=mouseX;
            scrollPointerY=mouseY;
        }
        targetScroll = next;
        return true;
    }

    public boolean isHeaderHovered(int mouseX, int mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY < y + GuiTheme.HEADER_H;
    }

    public boolean isBodyHovered(int mouseX, int mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= bodyTop && mouseY < bodyTop + bodyHeight;
    }

    public boolean isPanelHovered(int mouseX, int mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY < y + panelHeight;
    }

    public ModuleButton getHoveredModuleButton(int mouseX, int mouseY, String query) {
        // A row passing under a stationary cursor is not a request for its tooltip.
        if (scrollingRows) {
            scrollPointerX=mouseX;
            scrollPointerY=mouseY;
            return null;
        }
        if (mouseX==scrollPointerX && mouseY==scrollPointerY) return null;
        scrollPointerX=Integer.MIN_VALUE;
        if (scrollbar.hit(mouseX,mouseY) || bodyHeight <= 1 || !isBodyHovered(mouseX, mouseY)) {
            return null;
        }
        for (ModuleButton button : getVisibleButtons(query)) {
            if (button.isRowHovered(mouseX, mouseY)) {
                return button;
            }
        }
        return null;
    }
}
