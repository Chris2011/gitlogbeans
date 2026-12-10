package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.detail;

import io.github.chris2011.netbeans.plugins.gitlogbeans.git.CommitFiles;
import io.github.chris2011.netbeans.plugins.gitlogbeans.git.LogCreator;
import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.detail.FileTreeBuilder.FileNode;
import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import org.eclipse.jgit.revwalk.RevCommit;
import org.netbeans.libs.git.GitException;
import org.netbeans.libs.git.GitRevisionInfo.GitFileInfo;
import org.openide.util.RequestProcessor;

/**
 * Right panel: changed-files tree (top) and commit message + metadata (bottom).
 * Tree building is delegated to {@link FileTreeBuilder},
 * file actions to {@link FileActionHandler}.
 */
public final class CommitDetailPanel extends JPanel {

    private static final SimpleDateFormat DATE_FMT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z");

    private final DefaultMutableTreeNode root      = new DefaultMutableTreeNode("root");
    private final DefaultTreeModel       treeModel = new DefaultTreeModel(root);
    private final JTree                  fileTree  = new JTree(treeModel);
    private final FileCellRenderer       renderer  = new FileCellRenderer();

    private final JLabel    lblAuthor  = new JLabel(" ");
    private final JLabel    lblMeta    = new JLabel(" ");
    private final JTextArea txtMessage = new JTextArea();

    private volatile CommitFiles files;
    private FileActionHandler actions;
    private volatile RevCommit currentCommit;

    private final RequestProcessor.Task treeTask =
            new RequestProcessor("GitLogBeans-Detail", 1).create(this::loadTree);

    public CommitDetailPanel() {
        super(new BorderLayout(0, 0));
        add(buildSplit(), BorderLayout.CENTER);
        showEmpty();
    }

    public void setLogCreator(LogCreator lc) {
        files = new CommitFiles(lc);
        actions = new FileActionHandler(files);
    }

    // ---- Public API ---------------------------------------------------------

    public void showCommit(RevCommit commit) {
        currentCommit = commit;
        if (commit == null) { showEmpty(); return; }
        lblAuthor.setText(commit.getAuthorIdent().getName()
                + "  <" + commit.getAuthorIdent().getEmailAddress() + ">");
        lblMeta.setText(commit.getName().substring(0, 8) + "  ·  "
                + DATE_FMT.format(new Date((long) commit.getCommitTime() * 1000)));
        txtMessage.setText(commit.getFullMessage());
        txtMessage.setCaretPosition(0);
        root.removeAllChildren();
        treeModel.reload();
        treeTask.schedule(30); // coalesces fast arrow-key navigation
    }

    public void showEmpty() {
        currentCommit = null;
        renderer.clearCache();
        lblAuthor.setText("Select a commit to view details");
        lblMeta.setText("");
        txtMessage.setText("");
        root.removeAllChildren();
        treeModel.reload();
    }

    // ---- UI construction ----------------------------------------------------

    private JSplitPane buildSplit() {
        fileTree.setRootVisible(false);
        fileTree.setShowsRootHandles(true);
        fileTree.setCellRenderer(renderer);
        fileTree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        fileTree.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int row = fileTree.getRowForLocation(e.getX(), e.getY());
                if (row >= 0) fileTree.setSelectionRow(row);
                if (e.getButton() == MouseEvent.BUTTON1 && e.getClickCount() == 2) openDiff();
            }
            @Override public void mousePressed(MouseEvent e)  { maybePopup(e); }
            @Override public void mouseReleased(MouseEvent e) { maybePopup(e); }
        });
        fileTree.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) { openDiff(); e.consume(); }
            }
        });

        JLabel header = new JLabel("Changed Files");
        header.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UIManager.getColor("Separator.foreground")),
                BorderFactory.createEmptyBorder(3, 6, 3, 6)));

        JScrollPane treeScroll = new JScrollPane(fileTree);
        treeScroll.setBorder(null);
        JPanel top = new JPanel(new BorderLayout());
        top.add(header, BorderLayout.NORTH);
        top.add(treeScroll, BorderLayout.CENTER);

        lblAuthor.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        lblAuthor.setBorder(BorderFactory.createEmptyBorder(4, 6, 0, 6));
        lblMeta.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        lblMeta.setBorder(BorderFactory.createEmptyBorder(0, 6, 2, 6));

        txtMessage.setEditable(false);
        txtMessage.setLineWrap(true);
        txtMessage.setWrapStyleWord(true);
        txtMessage.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        txtMessage.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

        JPanel metaHeader = new JPanel(new BorderLayout());
        metaHeader.setOpaque(false);
        metaHeader.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0,
                UIManager.getColor("Separator.foreground")));
        metaHeader.add(lblAuthor, BorderLayout.NORTH);
        metaHeader.add(lblMeta,   BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(metaHeader,                  BorderLayout.NORTH);
        bottom.add(new JScrollPane(txtMessage), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, top, bottom);
        split.setDividerSize(5);
        split.setResizeWeight(0.60);
        split.setBorder(null);
        return split;
    }

    // ---- Tree ---------------------------------------------------------------

    private void loadTree() {
        RevCommit commit = currentCommit;
        if (commit == null || files == null) return;
        List<GitFileInfo> changed;
        try {
            changed = files.changedIn(commit);
        } catch (GitException | IOException ex) { // e.g. the project was switched meanwhile
            Logger.getLogger(CommitDetailPanel.class.getName()).log(Level.INFO, "No files of " + commit, ex);
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (commit == currentCommit) rebuildTree(changed);
        });
    }

    private void rebuildTree(List<GitFileInfo> changed) {
        FileTreeBuilder.populate(root, changed);
        treeModel.reload();
        for (int i = 0; i < root.getChildCount(); i++)
            fileTree.expandPath(new TreePath(((DefaultMutableTreeNode) root.getChildAt(i)).getPath()));
    }

    // ---- Actions ------------------------------------------------------------

    private void openDiff() {
        FileNode fn = selected();
        if (fn != null && currentCommit != null && actions != null)
            actions.openInDiffTool(currentCommit, fn.file);
    }

    private void maybePopup(MouseEvent e) {
        if (!e.isPopupTrigger()) return;
        fileTree.setSelectionPath(fileTree.getPathForLocation(e.getX(), e.getY()));
        FileNode fn = selected();
        if (fn == null) return;
        JPopupMenu menu = new JPopupMenu();
        JMenuItem openFile = new JMenuItem("Open File");
        openFile.addActionListener(a -> { if (actions != null) actions.openInEditor(fn.file); });
        menu.add(openFile);
        JMenuItem openDiff = new JMenuItem("Open in Diff Tool");
        openDiff.addActionListener(a -> openDiff());
        menu.add(openDiff);
        menu.show(fileTree, e.getX(), e.getY());
    }

    private FileNode selected() {
        TreePath path = fileTree.getSelectionPath();
        if (path == null) return null;
        Object uo = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
        return (uo instanceof FileNode) ? (FileNode) uo : null;
    }
}
