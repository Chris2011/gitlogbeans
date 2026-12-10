package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.branches;

import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.ThemeColors;
import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.branches.BranchTreePanel.RefNode;
import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.branches.BranchTreePanel.RefType;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;

/**
 * Cell renderer for the branch/tag tree in {@link BranchTreePanel}.
 * Shows a "●" marker for the current branch and colours by ref type.
 */
final class BranchCellRenderer extends DefaultTreeCellRenderer {

    private static final Color COLOR_LOCAL  = new Color(0x2E7D32);
    private static final Color COLOR_REMOTE = new Color(0x1565C0);
    private static final Color COLOR_TAG    = new Color(0xAD6800);

    private String currentBranch = "";

    void setCurrentBranch(String branch) {
        this.currentBranch = branch != null ? branch : "";
    }

    @Override
    public Component getTreeCellRendererComponent(JTree t, Object value,
            boolean sel, boolean expanded, boolean leaf, int row, boolean hasFocus) {
        super.getTreeCellRendererComponent(t, value, sel, expanded, leaf, row, hasFocus);
        setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        setBorder(BorderFactory.createEmptyBorder(1, 2, 1, 2));
        setIcon(null);

        if (!(value instanceof DefaultMutableTreeNode)) return this;
        Object uo = ((DefaultMutableTreeNode) value).getUserObject();

        if (uo instanceof RefNode) {
            renderRef((RefNode) uo, sel, t.getBackground());
        } else {
            setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        }
        return this;
    }

    private void renderRef(RefNode rn, boolean sel, Color background) {
        boolean isCurrent = rn.type == RefType.LOCAL && rn.display.equals(currentBranch);
        setText((isCurrent ? "● " : "  ") + rn.display);
        if (sel) return;
        if (isCurrent) {
            setForeground(ThemeColors.readable(COLOR_LOCAL, background));
            setFont(getFont().deriveFont(Font.BOLD));
            return;
        }
        Color color = rn.type == RefType.REMOTE ? COLOR_REMOTE : rn.type == RefType.TAG ? COLOR_TAG : COLOR_LOCAL;
        setForeground(ThemeColors.readable(color, background));
    }
}
