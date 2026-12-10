package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.diff;

import io.github.chris2011.netbeans.plugins.gitlogbeans.git.CommitFiles;
import java.awt.BorderLayout;
import java.io.IOException;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import org.eclipse.jgit.revwalk.RevCommit;
import org.netbeans.api.diff.DiffController;
import org.netbeans.api.diff.StreamSource;
import org.netbeans.libs.git.GitException;
import org.netbeans.libs.git.GitRevisionInfo.GitFileInfo;
import org.netbeans.libs.git.GitRevisionInfo.GitFileInfo.Status;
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

    public static void open(RevCommit commit, GitFileInfo file, CommitFiles files) {
        String path = file.getRelativePath();
        String hash = commit.getName().substring(0, 8);

        DiffTopComponent tc = new DiffTopComponent("Diff: " + file.getFile().getName() + "  @" + hash);
        tc.open();
        tc.requestActive();

        RP.execute(() -> {
            try {
                String oldPath = file.getOriginalPath() != null ? file.getOriginalPath() : path;
                String mime = MimeTypes.forPath(path);
                StreamSource base = new StringStreamSource(oldPath,
                        (file.getStatus() == Status.ADDED ? "(new file)" : oldPath) + "  [before " + hash + "]",
                        mime, files.textBefore(commit, file));
                StreamSource mod = new StringStreamSource(path, path + "  [" + hash + "]",
                        mime, files.textAfter(commit, file));

                DiffController ctrl = DiffController.createEnhanced(base, mod);
                SwingUtilities.invokeLater(() -> tc.setDiffView(ctrl.getJComponent()));
            } catch (GitException | IOException ex) {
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
