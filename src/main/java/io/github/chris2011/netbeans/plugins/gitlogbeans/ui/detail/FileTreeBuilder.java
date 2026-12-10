package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.detail;

import java.util.List;
import javax.swing.tree.DefaultMutableTreeNode;
import org.eclipse.jgit.diff.DiffEntry;

/**
 * Builds and compacts a {@link DefaultMutableTreeNode} tree from a list of
 * changed files, grouping them by directory path.
 *
 * <p>Compact rule: a directory node with exactly one child that is also a
 * directory (and has no sibling files) is merged — "src" + "main" → "src/main".
 */
final class FileTreeBuilder {

    private FileTreeBuilder() {}

    static void populate(DefaultMutableTreeNode root, List<DiffEntry> entries) {
        root.removeAllChildren();
        for (DiffEntry entry : entries) {
            String path = entry.getChangeType() == DiffEntry.ChangeType.DELETE
                    ? entry.getOldPath() : entry.getNewPath();
            insertPath(root, path, entry);
        }
        compactDirs(root);
    }

    private static void insertPath(DefaultMutableTreeNode root, String fullPath, DiffEntry entry) {
        String[] parts = fullPath.split("/");
        DefaultMutableTreeNode cur = root;
        for (int i = 0; i < parts.length - 1; i++) cur = findOrCreateDir(cur, parts[i]);
        cur.add(new DefaultMutableTreeNode(new FileNode(parts[parts.length - 1], entry)));
    }

    private static DefaultMutableTreeNode findOrCreateDir(DefaultMutableTreeNode parent, String name) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            DefaultMutableTreeNode child = (DefaultMutableTreeNode) parent.getChildAt(i);
            if (child.getUserObject().equals(name)) return child;
        }
        DefaultMutableTreeNode dir = new DefaultMutableTreeNode(name);
        parent.add(dir);
        return dir;
    }

    /** Recursively merges single-child directory chains (like IntelliJ compact packages). */
    private static void compactDirs(DefaultMutableTreeNode node) {
        for (int i = 0; i < node.getChildCount(); i++) {
            DefaultMutableTreeNode child = (DefaultMutableTreeNode) node.getChildAt(i);
            if (child.getUserObject() instanceof FileNode) continue;
            compactDirs(child);
            while (isDirNode(child) && child.getChildCount() == 1
                    && isDirNode((DefaultMutableTreeNode) child.getChildAt(0))) {
                DefaultMutableTreeNode only = (DefaultMutableTreeNode) child.getChildAt(0);
                child.setUserObject(child.getUserObject() + "/" + only.getUserObject());
                child.removeAllChildren();
                while (only.getChildCount() > 0) // add() moves the node out of "only"
                    child.add((DefaultMutableTreeNode) only.getChildAt(0));
            }
        }
    }

    private static boolean isDirNode(DefaultMutableTreeNode n) {
        return n.getUserObject() instanceof String;
    }

    // ---- Data class ---------------------------------------------------------

    static final class FileNode {
        final String    name;
        final DiffEntry entry;

        FileNode(String name, DiffEntry entry) { this.name = name; this.entry = entry; }

        @Override public String toString() { return name; }
    }
}
