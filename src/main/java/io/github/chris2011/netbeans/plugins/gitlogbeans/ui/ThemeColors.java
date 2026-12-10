package io.github.chris2011.netbeans.plugins.gitlogbeans.ui;

import java.awt.Color;

/** Keeps fixed accent colors readable on light and dark look and feels. */
public final class ThemeColors {

    /** WCAG AA for normal text; black or white always reaches it on any background. */
    static final double MIN_CONTRAST = 4.5;
    /** WCAG AA for graphics: lower, so graph lanes stay colorful and distinguishable. */
    public static final double MIN_GRAPHICS_CONTRAST = 3.0;

    private ThemeColors() {}

    /** Returns {@code color}, shifted towards black or white until it contrasts with {@code background}. */
    public static Color readable(Color color, Color background) {
        return readable(color, background, MIN_CONTRAST);
    }

    /** @see #readable(Color, Color) */
    public static Color readable(Color color, Color background, double minContrast) {
        if (contrast(color, background) >= minContrast) return color;
        Color target = contrast(Color.WHITE, background) >= contrast(Color.BLACK, background)
                ? Color.WHITE : Color.BLACK;
        for (float t = 0.1f; t < 1f; t += 0.1f) {
            Color shifted = blend(target, color, t);
            if (contrast(shifted, background) >= minContrast) return shifted;
        }
        return target;
    }

    /** Mixes two colors: {@code t=0} gives {@code bg}, {@code t=1} gives {@code color}. */
    public static Color blend(Color color, Color bg, float t) {
        return new Color(
                Math.round(bg.getRed()   * (1 - t) + color.getRed()   * t),
                Math.round(bg.getGreen() * (1 - t) + color.getGreen() * t),
                Math.round(bg.getBlue()  * (1 - t) + color.getBlue()  * t));
    }

    static double contrast(Color a, Color b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(Color c) {
        return 0.2126 * linear(c.getRed()) + 0.7152 * linear(c.getGreen()) + 0.0722 * linear(c.getBlue());
    }

    private static double linear(int channel) {
        double v = channel / 255.0;
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }
}
