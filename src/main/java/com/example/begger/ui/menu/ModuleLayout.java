package com.example.begger.ui.menu;

/** Scaled pixels. Reserve the entire inspector before distributing category columns. */
public final class ModuleLayout {
    public final int left, stripWidth, stripTop, top, settings, column, gap;
    public final boolean compact;

    public ModuleLayout(int width, int bottom, int count, int margin, int spacing, int preferred,
                 int inspector, int requestedTop, int header) {
        gap = Math.min(spacing, width/18);
        int space = width - 2*Math.min(margin,width/12);
        int side = Math.min(inspector,(space-gap)/2);
        int cell = Math.min(preferred,(space-side)/count-gap);
        compact = cell < 84;
        if (compact) {
            cell = Math.min(Math.max(208,preferred),space-gap-side);
            side = Math.min(Math.max(208,inspector),space-gap-cell);
        }
        column = cell;
        settings = side;
        stripWidth = (compact ? 1 : count)*(column+gap)+settings;
        left = compact ? (width-stripWidth)/2 : (width-space)/2;
        int offset = compact ? 26 : 0;
        stripTop = Math.min(requestedTop,bottom-header-34-offset);
        top = stripTop+offset;
    }
}
