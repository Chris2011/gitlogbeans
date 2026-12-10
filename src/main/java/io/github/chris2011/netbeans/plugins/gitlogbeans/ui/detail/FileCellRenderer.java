package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.detail;

import io.github.chris2011.netbeans.plugins.gitlogbeans.git.LogCreator;
import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.ThemeColors;
import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.detail.FileTreeBuilder.FileNode;
import java.awt.Color;
import java.awt.Component;
import java.awt.Image;
import java.beans.BeanInfo;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JTree;
import javax.swing.UIManager;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import org.eclipse.jgit.diff.DiffEntry;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.loaders.DataObjectNotFoundException;

/**
 * Tree cell renderer for the changed-files tree in {@link CommitDetailPanel}.
 * Shows coloured status prefixes and IDE file-type icons.
 */
final class FileCellRenderer extends DefaultTreeCellRenderer {

    private final Color addColor = new Color(0x2E7D32);
    private final Color delColor = new Color(0xB71C1C);
    private final Color modColor = new Color(0x1565C0);
    private final Color renColor = new Color(0xAD6800);

    private final Map<String, Icon> iconCache = new HashMap<>();
    private LogCreator logCreator;

    void setLogCreator(LogCreator lc) { this.logCreator = lc; }
    void clearCache()                 { iconCache.clear(); }

    @Override
    public Component getTreeCellRendererComponent(JTree tree, Object value,
            boolean sel, boolean expanded, boolean leaf, int row, boolean hasFocus) {
        super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus);
        setFont(tree.getFont());

        if (!(value instanceof DefaultMutableTreeNode)) return this;
        Object uo = ((DefaultMutableTreeNode) value).getUserObject();
        if (!(uo instanceof FileNode)) return this; // dir node: keep default folder icon

        FileNode fn = (FileNode) uo;
        String prefix; Color fg;
        switch (fn.entry.getChangeType()) {
            case ADD:    prefix = "[+] "; fg = addColor; break;
            case DELETE: prefix = "[-] "; fg = delColor; break;
            case RENAME: prefix = "[R] "; fg = renColor; break;
            default:     prefix = "[M] "; fg = modColor; break;
        }
        setText(prefix + fn.name);
        if (!sel) setForeground(ThemeColors.readable(fg, tree.getBackground()));
        setIcon(resolveIcon(fn));
        return this;
    }

    private Icon resolveIcon(FileNode fn) {
        String path = fn.entry.getChangeType() == DiffEntry.ChangeType.DELETE
                ? fn.entry.getOldPath() : fn.entry.getNewPath();
        Icon cached = iconCache.get(path);
        if (cached != null) return cached;

        Icon icon = null;
        if (logCreator != null && logCreator.getRepository() != null
                && fn.entry.getChangeType() != DiffEntry.ChangeType.DELETE) {
            File file = new File(logCreator.getRepository().getWorkTree(), fn.entry.getNewPath());
            org.openide.filesystems.FileObject fo = FileUtil.toFileObject(file);
            if (fo != null) {
                try {
                    Image img = DataObject.find(fo).getNodeDelegate().getIcon(BeanInfo.ICON_COLOR_16x16);
                    if (img != null) icon = new ImageIcon(img);
                } catch (DataObjectNotFoundException ignored) {}
            }
        }
        if (icon == null) icon = UIManager.getIcon("FileView.fileIcon");
        iconCache.put(path, icon);
        return icon;
    }
}
