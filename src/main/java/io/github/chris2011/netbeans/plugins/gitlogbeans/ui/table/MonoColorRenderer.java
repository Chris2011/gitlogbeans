package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.table;

import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.ThemeColors;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * Renders a table cell in a monospaced font with a fixed foreground color
 * and alternating row background (via {@link RendererUtils}).
 */
final class MonoColorRenderer extends DefaultTableCellRenderer {

    private final Color fgColor;

    MonoColorRenderer(Color fgColor) {
        this.fgColor = fgColor;
    }

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value,
            boolean isSelected, boolean hasFocus, int row, int col) {
        super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
        setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        if (!isSelected) {
            Color background = RendererUtils.alternateBackground(table.getBackground(), row);
            setBackground(background);
            setForeground(ThemeColors.readable(fgColor, background));
        }
        setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
        return this;
    }
}
