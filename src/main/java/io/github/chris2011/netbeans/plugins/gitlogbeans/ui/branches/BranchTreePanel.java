package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.branches;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Ref;

/**
 * Left sidebar showing Local Branches, Remote Branches and Tags as a filterable
 * JTree. Selecting a leaf node notifies the {@link BranchSelectionListener}.
 */
public final class BranchTreePanel extends JPanel {

    public interface BranchSelectionListener {
        /** @param ref the selected ref, {@code null} if no branch or tag is selected */
        void onBranchSelected(Ref ref);
    }

    enum RefType { LOCAL, REMOTE, TAG }

    static final class RefNode {
        final Ref ref; final String display; final RefType type;
        RefNode(Ref ref, String display, RefType type) { this.ref = ref; this.display = display; this.type = type; }
        @Override public String toString() { return display; }
    }

    private final DefaultMutableTreeNode rootNode   = new DefaultMutableTreeNode("root");
    private final DefaultMutableTreeNode localNode  = new DefaultMutableTreeNode("Local Branches");
    private final DefaultMutableTreeNode remoteNode = new DefaultMutableTreeNode("Remote Branches");
    private final DefaultMutableTreeNode tagsNode   = new DefaultMutableTreeNode("Tags");
    private final DefaultTreeModel       treeModel  = new DefaultTreeModel(rootNode);
    private final BranchCellRenderer     renderer   = new BranchCellRenderer();
    private final JTree                  tree       = new JTree(treeModel);
    private final JTextField             txtFilter  = new JTextField();

    private final List<RefNode> allRefs = new ArrayList<>();
    private BranchSelectionListener selectionListener;
    private boolean                 restoring;
    private BiConsumer<JPopupMenu, Ref> menuContributor;

    public BranchTreePanel() {
        super(new BorderLayout(0, 0));
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, UIManager.getColor("Separator.foreground")));

        rootNode.add(localNode);
        rootNode.add(remoteNode);
        rootNode.add(tagsNode);

        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setCellRenderer(renderer);
        tree.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        tree.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        tree.addTreeSelectionListener(e -> {
            TreePath path = tree.getSelectionPath();
            if (selectionListener == null || restoring) return;
            selectionListener.onBranchSelected(selectedRef(path));
        });

        txtFilter.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        txtFilter.putClientProperty("JTextField.placeholderText", "Filter…");
        txtFilter.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UIManager.getColor("Separator.foreground")),
                BorderFactory.createEmptyBorder(3, 6, 3, 6)));
        txtFilter.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e)  { refilter(); }
            @Override public void removeUpdate(DocumentEvent e)  { refilter(); }
            @Override public void changedUpdate(DocumentEvent e) {}
        });

        tree.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e)  { maybePopup(e); }
            @Override public void mouseReleased(MouseEvent e) { maybePopup(e); }
        });

        JScrollPane scroll = new JScrollPane(tree);
        scroll.setBorder(null);
        add(txtFilter, BorderLayout.NORTH);
        add(scroll,    BorderLayout.CENTER);
    }

    public void setSelectionListener(BranchSelectionListener l) { selectionListener = l; }

    /** Fills the context menu of a branch or tag (the git actions). */
    public void setMenuContributor(BiConsumer<JPopupMenu, Ref> contributor) { menuContributor = contributor; }

    private void maybePopup(MouseEvent e) {
        if (!e.isPopupTrigger() || menuContributor == null) return;
        TreePath path = tree.getPathForLocation(e.getX(), e.getY());
        Ref ref = selectedRef(path);
        if (ref == null) return;
        tree.setSelectionPath(path);
        JPopupMenu menu = new JPopupMenu();
        menuContributor.accept(menu, ref);
        menu.show(tree, e.getX(), e.getY());
    }

    private static Ref selectedRef(TreePath path) {
        Object uo = path == null ? null
                : ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
        return uo instanceof RefNode ? ((RefNode) uo).ref : null;
    }

    /** Replaces the refs and keeps the selected ref and collapsed categories. */
    public void setRefs(List<Ref> refs, String currentBranch) {
        List<TreePath> collapsed = new ArrayList<>();
        for (DefaultMutableTreeNode category : new DefaultMutableTreeNode[] {localNode, remoteNode, tagsNode}) {
            TreePath path = new TreePath(category.getPath());
            if (category.getChildCount() > 0 && tree.isCollapsed(path)) collapsed.add(path);
        }
        renderer.setCurrentBranch(currentBranch);
        allRefs.clear();
        for (Ref ref : refs) {
            String name = ref.getName();
            if (name.equals(Constants.HEAD))
                allRefs.add(new RefNode(ref, currentBranch, RefType.LOCAL)); // detached, see LogCreator.getAllRefs
            else if (name.startsWith(Constants.R_HEADS))
                allRefs.add(new RefNode(ref, name.substring(Constants.R_HEADS.length()), RefType.LOCAL));
            else if (name.startsWith(Constants.R_REMOTES))
                allRefs.add(new RefNode(ref, name.substring(Constants.R_REMOTES.length()), RefType.REMOTE));
            else if (name.startsWith(Constants.R_TAGS))
                allRefs.add(new RefNode(ref, name.substring(Constants.R_TAGS.length()), RefType.TAG));
        }
        refilter();
        collapsed.forEach(tree::collapsePath);
    }

    private void refilter() {
        Ref selected = selectedRef(tree.getSelectionPath());
        restoring = true;
        applyFilter();
        restoring = false;
        if (selected != null) reselect(selected.getName());
    }

    /** Fires the listener either way: the commits of the ref may have changed too. */
    private void reselect(String refName) {
        for (DefaultMutableTreeNode category : new DefaultMutableTreeNode[] {localNode, remoteNode, tagsNode}) {
            for (int i = 0; i < category.getChildCount(); i++) {
                DefaultMutableTreeNode node = (DefaultMutableTreeNode) category.getChildAt(i);
                if (((RefNode) node.getUserObject()).ref.getName().equals(refName)) {
                    tree.setSelectionPath(new TreePath(node.getPath()));
                    return;
                }
            }
        }
        if (selectionListener != null) selectionListener.onBranchSelected(null);
    }

    private void applyFilter() {
        String f = txtFilter.getText().trim().toLowerCase();
        localNode.removeAllChildren();
        remoteNode.removeAllChildren();
        tagsNode.removeAllChildren();
        for (RefNode rn : allRefs) {
            if (!f.isEmpty() && !rn.display.toLowerCase().contains(f)) continue;
            DefaultMutableTreeNode node = new DefaultMutableTreeNode(rn);
            switch (rn.type) {
                case LOCAL:  localNode.add(node);  break;
                case REMOTE: remoteNode.add(node); break;
                case TAG:    tagsNode.add(node);   break;
            }
        }
        treeModel.reload();
        tree.expandPath(new TreePath(new Object[]{rootNode, localNode}));
        tree.expandPath(new TreePath(new Object[]{rootNode, remoteNode}));
        tree.expandPath(new TreePath(new Object[]{rootNode, tagsNode}));
    }
}
