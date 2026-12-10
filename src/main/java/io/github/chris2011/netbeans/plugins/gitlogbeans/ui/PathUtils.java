package io.github.chris2011.netbeans.plugins.gitlogbeans.ui;

import org.netbeans.api.project.FileOwnerQuery;
import org.netbeans.api.project.Project;
import org.openide.filesystems.FileObject;
import org.openide.loaders.DataObject;
import org.openide.loaders.DataShadow;
import org.openide.windows.Mode;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * Resolves the active {@link Project} from the current NetBeans IDE context
 * by inspecting the activated {@link TopComponent}.
 */
public final class PathUtils {

    private PathUtils() {}

    /**
     * Returns the project owning the file active in the IDE,
     * or {@code null} if no project context can be determined.
     */
    public static Project getProject() {
        return projectOf(TopComponent.getRegistry().getActivated());
    }

    /** Returns the project of the file selected in the editor area, or {@code null}. */
    public static Project getEditorProject() {
        Mode editor = WindowManager.getDefault().findMode("editor");
        return editor != null ? projectOf(editor.getSelectedTopComponent()) : null;
    }

    private static Project projectOf(TopComponent tc) {
        FileObject fo = fileObjectFor(tc);
        return fo != null ? FileOwnerQuery.getOwner(fo) : null;
    }

    /**
     * Extracts a {@link FileObject} from a TopComponent's Lookup,
     * trying Project → DataObject → FileObject in that order.
     */
    private static FileObject fileObjectFor(TopComponent tc) {
        if (tc == null) return null;

        Project project = tc.getLookup().lookup(Project.class);
        if (project != null) return project.getProjectDirectory();

        DataObject dataObject = tc.getLookup().lookup(DataObject.class);
        if (dataObject != null) return primaryFile(dataObject);

        return tc.getLookup().lookup(FileObject.class);
    }

    /** Unwraps {@link DataShadow} shortcuts to their original file. */
    private static FileObject primaryFile(DataObject dob) {
        return dob instanceof DataShadow
                ? ((DataShadow) dob).getOriginal().getPrimaryFile()
                : dob.getPrimaryFile();
    }
}
