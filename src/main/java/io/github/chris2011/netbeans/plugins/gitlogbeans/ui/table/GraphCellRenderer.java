package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.table;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.TableCellRenderer;
import io.github.chris2011.netbeans.plugins.gitlogbeans.git.ColoredLane;
import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.ThemeColors;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.revplot.AbstractPlotRenderer;
import org.eclipse.jgit.revplot.PlotCommit;

/**
 * TableCellRenderer for the graph column.
 *
 * Uses JGit's AbstractPlotRenderer which handles all lane geometry internally.
 * Colors come from ColoredLane.color — assigned by ColoredCommitList — so no
 * reflection is needed. This is the same approach as JGit's own AWTPlotRenderer
 * / SwingCommitList in the org.eclipse.jgit.ui artifact.
 */
public class GraphCellRenderer extends JPanel implements TableCellRenderer {

    private PlotCommit<ColoredLane> commit;
    private Color bgColor;
    private boolean linesVisible = true;

    private final RowRenderer rowRenderer = new RowRenderer();

    // AbstractPlotRenderer constants (package-private there, mirrored here)
    static final int LANE_WIDTH = 14;
    static final int LEFT_PAD   = 2;

    /**
     * Computes the pixel width required to draw the graph for a commit at the
     * given lane position.  Formula mirrors AbstractPlotRenderer.laneC():
     *   center(pos) = LEFT_PAD + LANE_WIDTH*pos + LANE_WIDTH/2
     * We add one extra LANE_WIDTH as right-padding so the dot isn't clipped.
     */
    static int widthForLanePos(int lanePos) {
        return LEFT_PAD + LANE_WIDTH * (lanePos + 1) + LANE_WIDTH;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Component getTableCellRendererComponent(JTable table, Object value,
            boolean isSelected, boolean hasFocus, int row, int column) {

        this.commit  = (PlotCommit<ColoredLane>) value;
        this.bgColor = isSelected
                ? table.getSelectionBackground()
                : RendererUtils.alternateBackground(table.getBackground(), row);

        // Compute the correct width for this row from the lane position
        int lanePos = commit != null && commit.getLane() != null
                ? commit.getLane().getPosition() : 0;
        setPreferredSize(new Dimension(widthForLanePos(lanePos), table.getRowHeight()));
        return this;
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(bgColor != null ? bgColor : getBackground());
        g.fillRect(0, 0, getWidth(), getHeight());

        if (commit == null) return;

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,   RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING,      RenderingHints.VALUE_RENDER_QUALITY);

        rowRenderer.paint(g2, commit, bgColor, getHeight());

        g2.dispose();
    }

    // -------------------------------------------------------------------------
    // AbstractPlotRenderer — five primitive draw methods, Color from ColoredLane
    // -------------------------------------------------------------------------

    /** Lanes need every row of the history: hide them while rows are filtered out. */
    void setLinesVisible(boolean visible) {
        linesVisible = visible;
    }

    private class RowRenderer extends AbstractPlotRenderer<ColoredLane, Color> {

        private Graphics2D g2;
        private Color bg;

        /** Called from paintComponent — paintCommit is protected so we wrap it here. */
        void paint(Graphics2D graphics, PlotCommit<ColoredLane> c, Color background, int height) {
            this.g2 = graphics;
            this.bg = background;
            paintCommit(c, height);   // protected call — legal from within the subclass
        }

        @Override
        protected Color laneColor(ColoredLane lane) {
            return ThemeColors.readable(lane != null && lane.color != null ? lane.color : Color.GRAY, bg,
                    ThemeColors.MIN_GRAPHICS_CONTRAST);
        }

        @Override
        protected void drawLine(Color color, int x1, int y1, int x2, int y2, int width) {
            if (!linesVisible) return;
            g2.setColor(color);
            g2.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(x1, y1, x2, y2);
        }

        @Override
        protected void drawCommitDot(int x, int y, int w, int h) {
            ColoredLane lane = commit.getLane();
            Color col = laneColor(lane);

            // Halo erases crossing lane lines behind the dot
            g2.setColor(bg != null ? bg : getBackground());
            g2.fillOval(x - 1, y - 1, w + 2, h + 2);

            g2.setColor(col);
            g2.fillOval(x, y, w, h);

            g2.setColor(col.darker());
            g2.setStroke(new BasicStroke(1.0f));
            g2.drawOval(x, y, w, h);
        }

        @Override
        protected void drawBoundaryDot(int x, int y, int w, int h) {
            g2.setColor(bg != null ? bg : getBackground());
            g2.fillOval(x - 1, y - 1, w + 2, h + 2);
            g2.setColor(ThemeColors.readable(Color.GRAY, bg, ThemeColors.MIN_GRAPHICS_CONTRAST));
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawOval(x, y, w, h);
        }

        @Override
        protected void drawText(String msg, int x, int y) {
            // Message is in its own table column — nothing to draw here
        }

        @Override
        protected int drawLabel(int x, int y, Ref ref) {
            // Branch/tag badges are drawn by MessageCellRenderer
            return 0;
        }
    }
}
