package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.diff;

import io.github.chris2011.netbeans.plugins.gitlogbeans.git.LogCreator;
import java.awt.BorderLayout;
import java.io.IOException;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.revwalk.RevCommit;
import org.netbeans.api.diff.DiffController;
import org.netbeans.api.diff.StreamSource;
import org.openide.util.Exceptions;
import org.openide.util.RequestProcessor;
import org.openide.windows.TopComponent;

/**
 * Opens a file diff (before/after a commit) in the NetBeans diff tool.
 * Content is loaded on a background thread; the editor tab opens immediately.
 */
public final class DiffOpener {

    private static final RequestProcessor RP =
            new RequestProcessor("GitLogBeans-Diff", 2, true);

    private DiffOpener() {}

    public static void open(RevCommit commit, DiffEntry entry, LogCreator logCreator) {
        if (commit == null || entry == null || logCreator == null) return;

        String newPath  = entry.getChangeType() == DiffEntry.ChangeType.DELETE
                ? entry.getOldPath() : entry.getNewPath();
        String oldPath  = entry.getOldPath();
        String filename = newPath.substring(newPath.lastIndexOf('/') + 1);
        String hash     = commit.getName().substring(0, 8);

        DiffTopComponent tc = new DiffTopComponent("Diff: " + filename + "  @" + hash);
        tc.open();
        tc.requestActive();

        RP.execute(() -> {
            try {
                String mime = MimeTypes.forPath(newPath);
                StreamSource base = new StringStreamSource(oldPath,
                        (entry.getChangeType() == DiffEntry.ChangeType.ADD ? "(new file)" : oldPath)
                        + "  [before " + hash + "]", mime,
                        entry.getChangeType() == DiffEntry.ChangeType.ADD
                                ? "" : logCreator.getParentFileContent(commit, oldPath));
                StreamSource mod  = new StringStreamSource(newPath,
                        newPath + "  [" + hash + "]", mime,
                        entry.getChangeType() == DiffEntry.ChangeType.DELETE
                                ? "" : logCreator.getFileContent(commit, newPath));

                DiffController ctrl = DiffController.createEnhanced(base, mod);
                SwingUtilities.invokeLater(() -> tc.setDiffView(ctrl.getJComponent()));
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
                SwingUtilities.invokeLater(() -> tc.showError("Error loading diff: " + ex.getMessage()));
            }
        });
    }

    // ---- Inner TopComponent -------------------------------------------------

    static final class DiffTopComponent extends TopComponent {

        DiffTopComponent(String title) {
            setLayout(new BorderLayout());
            setDisplayName(title);
            setName(title);
            putClientProperty("TopComponentAllowDockAnywhere", Boolean.TRUE);
        }

        void setDiffView(JComponent view) {
            removeAll();
            add(view, BorderLayout.CENTER);
            revalidate();
            repaint();
        }

        void showError(String msg) {
            removeAll();
            javax.swing.JLabel lbl = new javax.swing.JLabel(msg);
            lbl.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
            add(lbl, BorderLayout.CENTER);
            revalidate();
        }

        @Override public int getPersistenceType() { return PERSISTENCE_NEVER; }
    }
}
