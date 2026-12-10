package io.github.chris2011.netbeans.plugins.gitlogbeans.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import org.junit.Test;

public class ThemeColorsTest {

    @Test
    public void everyColorIsReadableOnEveryBackground() {
        for (int bg = 0; bg <= 0xFFFFFF; bg += 0x030507) {
            for (int fg = 0; fg <= 0xFFFFFF; fg += 0x1F2F3F) {
                Color background = new Color(bg);
                double contrast = ThemeColors.contrast(ThemeColors.readable(new Color(fg), background), background);
                assertTrue(Integer.toHexString(fg) + " on " + Integer.toHexString(bg) + ": " + contrast,
                        contrast >= ThemeColors.MIN_CONTRAST);
            }
        }
    }

    @Test
    public void readableColorIsNotChanged() {
        Color darkBlue = new Color(0x1565C0);
        assertEquals(darkBlue, ThemeColors.readable(darkBlue, Color.WHITE));
    }
}
