package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.detail;

import io.github.chris2011.netbeans.plugins.gitlogbeans.git.LogCreator;
import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.diff.DiffOpener;
import java.io.File;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.revwalk.RevCommit;
import org.openide.cookies.OpenCookie;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.loaders.DataObjectNotFoundException;
import org.openide.util.Exceptions;

/**
 * Handles file actions triggered from the commit detail panel:
 * opening a file in the editor and opening a diff in the NetBeans diff tool.
 */
final class FileActionHandler {

    private final LogCreator logCreator;

    FileActionHandler(LogCreator logCreator) {
        this.logCreator = logCreator;
    }

    /** Opens the working-copy file in the NetBeans editor. */
    void openInEditor(DiffEntry entry) {
        if (entry.getChangeType() == DiffEntry.ChangeType.DELETE) return;
        if (logCreator.getRepository() == null) return;

        File file = new File(logCreator.getRepository().getWorkTree(), entry.getNewPath());
        if (!file.exists()) return;

        org.openide.filesystems.FileObject fo = FileUtil.toFileObject(file);
        if (fo == null) return;
        try {
            DataObject dob = DataObject.find(fo);
            OpenCookie oc  = dob.getLookup().lookup(OpenCookie.class);
            if (oc != null) oc.open();
        } catch (DataObjectNotFoundException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    /** Opens the before↔after diff in the NetBeans diff tool. */
    void openInDiffTool(RevCommit commit, DiffEntry entry) {
        DiffOpener.open(commit, entry, logCreator);
    }
}
