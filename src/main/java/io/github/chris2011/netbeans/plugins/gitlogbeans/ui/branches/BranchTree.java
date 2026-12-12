package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.branches;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Ref;
import org.openide.util.NbBundle.Messages;

/**
 * Local branches, remote branches and tags in a tree that the filter field narrows down.
 * Selecting a branch or tag notifies the selection listener.
 */
@Messages({"LBL_LocalBranches=Local Branches", "LBL_RemoteBranches=Remote Branches", "LBL_Tags=Tags"})
final class BranchTree {

    private final DefaultMutableTreeNode rootNode = new DefaultMutableTreeNode("root");
    private final DefaultMutableTreeNode localNode = new DefaultMutableTreeNode(Bundle.LBL_LocalBranches());
    private final DefaultMutableTreeNode remoteNode = new DefaultMutableTreeNode(Bundle.LBL_RemoteBranches());
    private final DefaultMutableTreeNode tagsNode = new DefaultMutableTreeNode(Bundle.LBL_Tags());
    private final DefaultMutableTreeNode[] categories = {localNode, remoteNode, tagsNode};
    private final DefaultTreeModel model = new DefaultTreeModel(rootNode);
    private final BranchCellRenderer renderer = new BranchCellRenderer();
    private final JTree tree;
    private final JTextField filter;

    private final List<RefNode> allRefs = new ArrayList<>();
    private Consumer<Ref> selectionListener;
    private BiConsumer<JPopupMenu, Ref> menuContributor;
    private boolean restoring;

    BranchTree(JTree tree, JTextField filter) {
        this.tree = tree;
        this.filter = filter;
        for (DefaultMutableTreeNode category : categories) rootNode.add(category);
        tree.setModel(model);
        tree.setCellRenderer(renderer);
        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        tree.addTreeSelectionListener(e -> {
            if (selectionListener != null && !restoring) selectionListener.accept(selectedRef(tree.getSelectionPath()));
        });
        tree.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e)  { maybePopup(e); }
            @Override public void mouseReleased(MouseEvent e) { maybePopup(e); }
        });
        filter.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e)  { refilter(); }
            @Override public void removeUpdate(DocumentEvent e)  { refilter(); }
            @Override public void changedUpdate(DocumentEvent e) {}
        });
    }

    /** @param listener gets the selected ref, {@code null} if no branch or tag is selected */
    void setSelectionListener(Consumer<Ref> listener) {
        selectionListener = listener;
    }

    void setMenuContributor(BiConsumer<JPopupMenu, Ref> contributor) {
        menuContributor = contributor;
    }

    /** Replaces the refs and keeps the selected ref and collapsed categories. */
    void setRefs(List<Ref> refs, String currentBranch) {
        List<TreePath> collapsed = new ArrayList<>();
        for (DefaultMutableTreeNode category : categories) {
            TreePath path = new TreePath(category.getPath());
            if (category.getChildCount() > 0 && tree.isCollapsed(path)) collapsed.add(path);
        }
        renderer.setCurrentBranch(currentBranch);
        allRefs.clear();
        for (Ref ref : refs) {
            String name = ref.getName();
            if (name.equals(Constants.HEAD))
                allRefs.add(new RefNode(ref, currentBranch, RefNode.Type.LOCAL)); // detached, see LogCreator.getAllRefs
            else if (name.startsWith(Constants.R_HEADS))
                allRefs.add(new RefNode(ref, name.substring(Constants.R_HEADS.length()), RefNode.Type.LOCAL));
            else if (name.startsWith(Constants.R_REMOTES))
                allRefs.add(new RefNode(ref, name.substring(Constants.R_REMOTES.length()), RefNode.Type.REMOTE));
            else if (name.startsWith(Constants.R_TAGS))
                allRefs.add(new RefNode(ref, name.substring(Constants.R_TAGS.length()), RefNode.Type.TAG));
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
        for (DefaultMutableTreeNode category : categories) {
            for (int i = 0; i < category.getChildCount(); i++) {
                DefaultMutableTreeNode node = (DefaultMutableTreeNode) category.getChildAt(i);
                if (((RefNode) node.getUserObject()).ref.getName().equals(refName)) {
                    tree.setSelectionPath(new TreePath(node.getPath()));
                    return;
                }
            }
        }
        if (selectionListener != null) selectionListener.accept(null);
    }

    private void applyFilter() {
        String f = filter.getText().trim().toLowerCase();
        for (DefaultMutableTreeNode category : categories) category.removeAllChildren();
        for (RefNode rn : allRefs) {
            if (!f.isEmpty() && !rn.display.toLowerCase().contains(f)) continue;
            categories[rn.type.ordinal()].add(new DefaultMutableTreeNode(rn));
        }
        model.reload();
        for (DefaultMutableTreeNode category : categories) tree.expandPath(new TreePath(category.getPath()));
    }

    private void maybePopup(MouseEvent e) {
        if (!e.isPopupTrigger() || menuContributor == null) return;
        TreePath path = tree.getPathForLocation(e.getX(), e.getY());
        Ref ref = selectedRef(path);
        if (ref == null) return; // no selection: selecting would filter the log, the menu items name the ref
        JPopupMenu menu = new JPopupMenu();
        menuContributor.accept(menu, ref);
        menu.show(tree, e.getX(), e.getY());
    }

    private static Ref selectedRef(TreePath path) {
        Object uo = path == null ? null : ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
        return uo instanceof RefNode ? ((RefNode) uo).ref : null;
    }
}
