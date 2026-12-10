package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.table;

import java.awt.Color;

/** Shared utilities for table cell renderers. */
final class RendererUtils {

    private RendererUtils() {}

    /** Returns a very subtle stripe color for odd rows. */
    static Color alternateBackground(Color base, int row) {
        if (base == null) return row % 2 == 0 ? Color.WHITE : new Color(0xF3F7FF);
        if (row % 2 == 0) return base;
        int r = clamp(base.getRed()   - 6);
        int g = clamp(base.getGreen() - 3);
        int b = clamp(base.getBlue()  + 14);
        return new Color(r, g, b);
    }

    static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
}
