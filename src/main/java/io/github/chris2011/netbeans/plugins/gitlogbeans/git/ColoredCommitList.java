package io.github.chris2011.netbeans.plugins.gitlogbeans.git;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.Deque;
import org.eclipse.jgit.revplot.PlotCommitList;

/**
 * PlotCommitList subclass that assigns colors to lanes on creation,
 * exactly as JGit's own SwingCommitList does.
 */
public class ColoredCommitList extends PlotCommitList<ColoredLane> {

    private static final Color[] PALETTE = {
        new Color(0x1565C0), // dark blue
        new Color(0xC62828), // dark red
        new Color(0x2E7D32), // dark green
        new Color(0xE65100), // dark orange
        new Color(0x6A1B9A), // dark purple
        new Color(0x00838F), // dark cyan
        new Color(0x4527A0), // deep purple
        new Color(0x00695C), // dark teal
        new Color(0xAD1457), // dark pink
        new Color(0x558B2F), // dark lime
    };

    private final Deque<Color> colors = new ArrayDeque<>();

    public ColoredCommitList() {
        refillColors();
    }

    private void refillColors() {
        for (Color c : PALETTE) {
            colors.add(c);
        }
    }

    @Override
    protected ColoredLane createLane() {
        ColoredLane lane = new ColoredLane();
        if (colors.isEmpty()) {
            refillColors();
        }
        lane.color = colors.removeFirst();
        return lane;
    }

    @Override
    protected void recycleLane(ColoredLane lane) {
        colors.addLast(lane.color);
    }
}
