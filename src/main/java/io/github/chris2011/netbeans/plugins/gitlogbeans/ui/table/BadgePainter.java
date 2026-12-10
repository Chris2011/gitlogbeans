package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.table;

import io.github.chris2011.netbeans.plugins.gitlogbeans.git.ColoredLane;
import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.ThemeColors;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.revplot.PlotCommit;

/**
 * Builds and paints branch/tag badge pills for the message column renderer.
 */
final class BadgePainter {

    private static final Color BRANCH  = new Color(0x2E7D32);
    private static final Color REMOTE  = new Color(0x1565C0);
    private static final Color TAG     = new Color(0x8B6914);
    private static final Color HEAD    = new Color(0xC62828);

    private static final int ARC  = 10;
    private static final int PADH = 5;
    private static final int PADV = 2;
    private static final int GAP  = 4;

    private BadgePainter() {}

    static List<Badge> badgesFor(PlotCommit<ColoredLane> commit) {
        List<Badge> list = new ArrayList<>();
        if (commit == null) return list;
        for (int i = 0; i < commit.getRefCount(); i++) list.add(toBadge(commit.getRef(i)));
        return list;
    }

    /**
     * Paints badge pills starting at {@code x}, centred on {@code midY}.
     * Returns the x coordinate after the last badge.
     */
    static int paint(Graphics2D g, List<Badge> badges, int x, int midY,
            FontMetrics fm, Color bg) {
        int badgeH = fm.getAscent() + fm.getDescent() + PADV * 2;
        int badgeY = midY - badgeH / 2;
        for (Badge b : badges) {
            int w = fm.stringWidth(b.label) + PADH * 2;
            Color fill = ThemeColors.blend(b.color, bg, 0.15f);
            g.setColor(fill);
            g.fillRoundRect(x, badgeY, w, badgeH, ARC, ARC);
            g.setColor(ThemeColors.readable(b.color, fill));
            g.drawRoundRect(x, badgeY, w, badgeH, ARC, ARC);
            g.drawString(b.label, x + PADH, badgeY + PADV + fm.getAscent());
            x += w + GAP;
        }
        return x;
    }

    private static Badge toBadge(Ref ref) {
        String name = ref.getName();
        if (name.equals(Constants.HEAD))
            return new Badge("HEAD", HEAD);
        if (name.startsWith(Constants.R_HEADS))
            return new Badge(name.substring(Constants.R_HEADS.length()), BRANCH);
        if (name.startsWith(Constants.R_REMOTES))
            return new Badge(name.substring(Constants.R_REMOTES.length()), REMOTE);
        if (name.startsWith(Constants.R_TAGS))
            return new Badge("⚑ " + name.substring(Constants.R_TAGS.length()), TAG);
        return new Badge(name, BRANCH);
    }

}
