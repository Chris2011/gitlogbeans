package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.table;

import io.github.chris2011.netbeans.plugins.gitlogbeans.git.ColoredLane;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.TableCellRenderer;
import org.eclipse.jgit.revplot.PlotCommit;

/**
 * Renders the commit message column: badge pills (via {@link BadgePainter})
 * followed by the truncated commit message.
 */
final class MessageCellRenderer extends JPanel implements TableCellRenderer {

    private static final int    LEFT_PAD   = 4;

    private final Font badgeFont = new Font(Font.SANS_SERIF, Font.BOLD, 10);
    private final Font msgFont   = new Font(Font.SANS_SERIF, Font.PLAIN, 12);

    private PlotCommit<ColoredLane> commit;
    private List<Badge>             badges;
    private String                  message;
    private Color                   bgColor;
    private Color                   textColor;

    MessageCellRenderer() { setOpaque(true); }

    @Override
    @SuppressWarnings("unchecked")
    public Component getTableCellRendererComponent(JTable table, Object value,
            boolean isSelected, boolean hasFocus, int row, int col) {
        commit   = (PlotCommit<ColoredLane>) value;
        textColor = isSelected ? table.getSelectionForeground() : table.getForeground();
        bgColor  = isSelected ? table.getSelectionBackground()
                              : RendererUtils.alternateBackground(table.getBackground(), row);
        badges  = BadgePainter.badgesFor(commit);
        message = commit != null ? commit.getShortMessage() : "";
        return this;
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(bgColor);
        g.fillRect(0, 0, getWidth(), getHeight());
        if (commit == null) return;

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);

        int midY = getHeight() / 2;
        g2.setFont(badgeFont);
        int x = BadgePainter.paint(g2, badges, LEFT_PAD, midY, g2.getFontMetrics(badgeFont), bgColor);

        FontMetrics msgFm = g2.getFontMetrics(msgFont);
        g2.setFont(msgFont);
        g2.setColor(textColor);
        g2.drawString(clip(message, msgFm, getWidth() - x - LEFT_PAD),
                x, midY + msgFm.getAscent() / 2);
        g2.dispose();
    }

    private static String clip(String text, FontMetrics fm, int maxW) {
        if (text == null || maxW <= 0 || fm.stringWidth(text) <= maxW) return text != null ? text : "";
        int ellW = fm.stringWidth("…");
        StringBuilder sb = new StringBuilder(text);
        while (sb.length() > 0 && fm.stringWidth(sb.toString()) + ellW > maxW)
            sb.deleteCharAt(sb.length() - 1);
        return sb.append("…").toString();
    }
}
