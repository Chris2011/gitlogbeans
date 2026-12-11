package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.detail;

import io.github.chris2011.netbeans.plugins.gitlogbeans.git.CommitFiles;
import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.detail.FileTreeBuilder.FileNode;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import org.eclipse.jgit.revwalk.RevCommit;
import org.netbeans.libs.git.GitException;
import org.netbeans.libs.git.GitRevisionInfo.GitFileInfo;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;

/**
 * Fills the changed-files tree of a commit in the background and opens a file
 * (double-click or Enter: diff; context menu: editor or diff).
 */
@Messages({"CTL_OpenFile=Open File", "CTL_OpenDiff=Open in Diff Tool"})
final class ChangedFilesTree {

    private final JTree tree;
    private final DefaultMutableTreeNode root = new DefaultMutableTreeNode("root");
    private final DefaultTreeModel model = new DefaultTreeModel(root);
    private final FileCellRenderer renderer = new FileCellRenderer();
    private final RequestProcessor.Task loadTask =
            new RequestProcessor("GitLogBeans-Detail", 1).create(this::load);

    private volatile CommitFiles files;
    private FileActionHandler actions;
    private volatile RevCommit commit;

    ChangedFilesTree(JTree tree) {
        this.tree = tree;
        tree.setModel(model);
        tree.setCellRenderer(renderer);
        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        tree.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int row = tree.getRowForLocation(e.getX(), e.getY());
                if (row >= 0) tree.setSelectionRow(row);
                if (e.getButton() == MouseEvent.BUTTON1 && e.getClickCount() == 2) openDiff();
            }
            @Override public void mousePressed(MouseEvent e)  { maybePopup(e); }
            @Override public void mouseReleased(MouseEvent e) { maybePopup(e); }
        });
        tree.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) { openDiff(); e.consume(); }
            }
        });
    }

    void setFiles(CommitFiles files) {
        this.files = files;
        actions = new FileActionHandler(files);
    }

    /** Shows the files of {@code commit}, or nothing for {@code null}. */
    void show(RevCommit commit) {
        this.commit = commit;
        if (commit == null) renderer.clearCache();
        root.removeAllChildren();
        model.reload();
        if (commit != null) loadTask.schedule(30); // coalesces fast arrow-key navigation
    }

    private void load() {
        RevCommit current = commit;
        if (current == null || files == null) return;
        List<GitFileInfo> changed;
        try {
            changed = files.changedIn(current);
        } catch (GitException | IOException ex) { // e.g. the project was switched meanwhile
            Logger.getLogger(ChangedFilesTree.class.getName()).log(Level.INFO, "No files of " + current, ex);
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (current == commit) rebuild(changed);
        });
    }

    private void rebuild(List<GitFileInfo> changed) {
        FileTreeBuilder.populate(root, changed);
        model.reload();
        for (int i = 0; i < root.getChildCount(); i++)
            tree.expandPath(new TreePath(((DefaultMutableTreeNode) root.getChildAt(i)).getPath()));
    }

    private void openDiff() {
        FileNode fn = selected();
        if (fn != null && commit != null && actions != null) actions.openInDiffTool(commit, fn.file);
    }

    private void maybePopup(MouseEvent e) {
        if (!e.isPopupTrigger()) return;
        tree.setSelectionPath(tree.getPathForLocation(e.getX(), e.getY()));
        FileNode fn = selected();
        if (fn == null) return;
        JPopupMenu menu = new JPopupMenu();
        JMenuItem openFile = new JMenuItem(Bundle.CTL_OpenFile());
        openFile.addActionListener(a -> { if (actions != null) actions.openInEditor(fn.file); });
        menu.add(openFile);
        JMenuItem openDiff = new JMenuItem(Bundle.CTL_OpenDiff());
        openDiff.addActionListener(a -> openDiff());
        menu.add(openDiff);
        menu.show(tree, e.getX(), e.getY());
    }

    private FileNode selected() {
        TreePath path = tree.getSelectionPath();
        if (path == null) return null;
        Object uo = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
        return uo instanceof FileNode ? (FileNode) uo : null;
    }
}
