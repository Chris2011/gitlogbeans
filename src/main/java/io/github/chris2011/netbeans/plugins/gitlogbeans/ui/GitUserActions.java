package io.github.chris2011.netbeans.plugins.gitlogbeans.ui;

import io.github.chris2011.netbeans.plugins.gitlogbeans.git.GitActions;
import io.github.chris2011.netbeans.plugins.gitlogbeans.git.LogCreator;
import java.io.IOException;
import java.util.concurrent.Callable;
import javax.swing.JCheckBox;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.libs.git.GitClient.ResetType;
import org.netbeans.libs.git.GitException;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.NbBundle.Messages;

/** Asks the user what a git action needs, then runs it with a progress bar in the status line. */
@Messages({
    "TTL_Git=Git", "TTL_Checkout=Checkout", "TTL_NewBranch=New Branch", "TTL_NewTag=New Tag",
    "TTL_DeleteBranch=Delete Branch", "TTL_CherryPick=Cherry-Pick", "TTL_Revert=Revert",
    "TTL_Reset=Reset", "TTL_Undo=Undo Commit",
    "LBL_BranchName=Branch name:", "LBL_TagName=Tag name:",
    "LBL_TagMessage=Message (optional, creates an annotated tag):",
    "LBL_CheckoutNew=Checkout the new branch", "LBL_CheckoutAsBranch=Checkout as a new branch",
    "# {0} - short commit id",
    "MSG_HardReset=Reset --hard to {0} discards all uncommitted changes and the commits after it"
        + " on the current branch. Continue?",
    "MSG_UndoPushed=The last commit is already on a remote branch."
        + " Undoing it rewrites shared history. Continue?",
    "# {0} - branch", "MSG_DeleteBranch=Delete branch {0}?",
    "# {0} - branch", "MSG_NotMerged=Branch {0} is not fully merged; its commits may be lost. Delete it anyway?"
})
final class GitUserActions {

    /** Runs an action off the EDT; its result is a note for the user or {@code null}. */
    interface Runner {
        void run(String title, Callable<String> action);
    }

    private interface GitOp {
        void run() throws Exception;
    }

    private final LogCreator creator;
    private final GitActions git;
    private final Runner runner;

    GitUserActions(LogCreator creator, Runner runner) {
        this.creator = creator;
        this.git = new GitActions(creator);
        this.runner = runner;
    }

    boolean isHead(RevCommit commit) {
        try {
            return commit.equals(git.headId());
        } catch (IOException ex) {
            return false;
        }
    }

    /** A commit or tag: detached, or as a new branch. */
    void checkoutRevision(String revision, String label) {
        NameDialog dialog = new NameDialog(Bundle.TTL_Checkout(), label, Constants.R_HEADS, creator.getAllRefs());
        JCheckBox asBranch = dialog.addCheckBox(Bundle.LBL_CheckoutAsBranch(), false);
        dialog.addName(Bundle.LBL_BranchName()).requireNameOnlyIf(asBranch);
        if (!dialog.show()) return;
        run(Bundle.TTL_Checkout(), () -> {
            if (asBranch.isSelected()) git.createBranch(dialog.name(), revision, true);
            else git.checkout(revision);
        });
    }

    void checkoutBranch(String ref) {
        run(Bundle.TTL_Checkout(), () -> git.checkout(ref));
    }

    void newBranch(String startPoint, String label) {
        NameDialog dialog = new NameDialog(Bundle.TTL_NewBranch(), label, Constants.R_HEADS, creator.getAllRefs());
        JCheckBox checkout = dialog.addName(Bundle.LBL_BranchName()).addCheckBox(Bundle.LBL_CheckoutNew(), true);
        if (!dialog.show()) return;
        run(Bundle.TTL_NewBranch(), () -> git.createBranch(dialog.name(), startPoint, checkout.isSelected()));
    }

    void newTag(String startPoint, String label) {
        NameDialog dialog = new NameDialog(Bundle.TTL_NewTag(), label, Constants.R_TAGS, creator.getAllRefs());
        JTextField message = dialog.addName(Bundle.LBL_TagName()).addField(Bundle.LBL_TagMessage());
        if (!dialog.show()) return;
        run(Bundle.TTL_NewTag(), () -> git.createTag(dialog.name(), startPoint, message.getText()));
    }

    void deleteBranch(String ref) {
        String name = Repository.shortenRefName(ref);
        if (!confirm(Bundle.MSG_DeleteBranch(name))) return;
        run(Bundle.TTL_DeleteBranch(), () -> {
            try {
                git.deleteBranch(ref, false);
            } catch (GitException.NotMergedException ex) {
                SwingUtilities.invokeLater(() -> {
                    if (confirm(Bundle.MSG_NotMerged(name))) {
                        run(Bundle.TTL_DeleteBranch(), () -> git.deleteBranch(ref, true));
                    }
                });
            }
        });
    }

    void cherryPick(RevCommit commit) {
        runWithProgress(Bundle.TTL_CherryPick(), () -> git.cherryPick(commit));
    }

    void revert(RevCommit commit) {
        runWithProgress(Bundle.TTL_Revert(), () -> git.revert(commit));
    }

    void reset(String id, String label, ResetType type) {
        if (type == ResetType.HARD && !confirm(Bundle.MSG_HardReset(label))) return;
        run(Bundle.TTL_Reset(), () -> git.reset(id, type));
    }

    void undoLastCommit() {
        boolean pushed;
        try {
            pushed = git.isHeadPushed();
        } catch (IOException ex) {
            pushed = true; // unknown: ask rather than rewrite shared history silently
        }
        if (!pushed || confirm(Bundle.MSG_UndoPushed())) run(Bundle.TTL_Undo(), git::undoLastCommit);
    }

    private void run(String title, GitOp op) {
        runWithProgress(title, () -> {
            op.run();
            return null;
        });
    }

    private void runWithProgress(String title, Callable<String> action) {
        runner.run(title, () -> {
            ProgressHandle progress = ProgressHandle.createHandle(title, () -> {
                git.cancel();
                return true;
            });
            progress.start();
            try {
                return action.call();
            } finally {
                progress.finish();
            }
        });
    }

    private static boolean confirm(String message) {
        return DialogDisplayer.getDefault().notify(new NotifyDescriptor.Confirmation(message, Bundle.TTL_Git(),
                NotifyDescriptor.YES_NO_OPTION, NotifyDescriptor.WARNING_MESSAGE)) == NotifyDescriptor.YES_OPTION;
    }
}
