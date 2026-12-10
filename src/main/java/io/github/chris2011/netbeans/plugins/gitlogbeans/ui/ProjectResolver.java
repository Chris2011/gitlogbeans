package io.github.chris2011.netbeans.plugins.gitlogbeans.ui;

import org.netbeans.api.project.FileOwnerQuery;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ui.OpenProjects;
import org.openide.filesystems.FileObject;
import org.openide.loaders.DataObject;
import org.openide.nodes.Node;
import org.openide.windows.TopComponent;

/**
 * Resolves the currently active {@link Project} by inspecting selected IDE nodes
 * (Projects/Files panel) and falling back to the active editor.
 */
final class ProjectResolver {

    private ProjectResolver() {}

    /**
     * Returns the project that owns the current IDE selection,
     * or {@code null} if none can be determined.
     */
    static Project resolve() {
        Node[] nodes = TopComponent.getRegistry().getCurrentNodes();
        if (nodes != null) {
            for (Node n : nodes) {
                Project p = fromNode(n);
                if (p != null) return p;
            }
        }
        // Focus on a window without nodes (like this one): use the last real selection.
        Node[] last = TopComponent.getRegistry().getActivatedNodes();
        if (last != null) {
            for (Node n : last) {
                Project p = fromNode(n);
                if (p != null) return p;
            }
        }
        return PathUtils.getProject();
    }

    /** For a window opened with no selection yet: open editor, main project, first open project. */
    static Project resolveDefault() {
        Project p = PathUtils.getEditorProject();
        if (p == null) p = OpenProjects.getDefault().getMainProject();
        Project[] open = OpenProjects.getDefault().getOpenProjects();
        return p != null || open.length == 0 ? p : open[0];
    }

    static boolean sameDirectory(Project a, Project b) {
        return a.getProjectDirectory().getPath()
                 .equals(b.getProjectDirectory().getPath());
    }

    private static Project fromNode(Node n) {
        Project p = n.getLookup().lookup(Project.class);
        if (p != null) return p;

        FileObject fo = n.getLookup().lookup(FileObject.class);
        if (fo != null) { p = FileOwnerQuery.getOwner(fo); if (p != null) return p; }

        DataObject dob = n.getLookup().lookup(DataObject.class);
        if (dob != null) return FileOwnerQuery.getOwner(dob.getPrimaryFile());

        return null;
    }
}
