package io.github.chris2011.netbeans.plugins.gitlogbeans.ui;

import io.github.chris2011.netbeans.plugins.gitlogbeans.git.LogCreator;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.netbeans.libs.git.GitClient.ResetType;
import org.openide.util.NbBundle.Messages;

/** Git actions in the context menus of the commit table and the branch tree. */
@Messages({
    "# {0} - short commit id", "CTL_CheckoutCommit=Checkout Commit {0}…",
    "# {0} - tag", "CTL_CheckoutTag=Checkout {0}…",
    "# {0} - branch", "CTL_CheckoutBranch=Checkout {0}",
    "# {0} - branch, tag or commit", "CTL_NewBranch=New Branch from {0}…",
    "# {0} - branch, tag or commit", "CTL_NewTag=New Tag on {0}…",
    "# {0} - branch", "CTL_DeleteBranch=Delete Branch {0}…",
    "CTL_CherryPick=Cherry-Pick",
    "CTL_Revert=Revert This Commit",
    "CTL_UndoSoft=Undo This Commit (keep changes)",
    "CTL_UndoRevert=Undo This Commit (revert)",
    "# {0} - short commit id", "CTL_Reset=Reset Current Branch to {0}",
    "CTL_ResetSoft=Soft (keep changes staged)",
    "CTL_ResetMixed=Mixed (keep changes unstaged)",
    "CTL_ResetHard=Hard (discard changes)…"
})
final class GitActionMenus {

    private final LogCreator creator;
    private final GitUserActions actions;

    GitActionMenus(LogCreator creator, GitUserActions.Runner runner) {
        this.creator = creator;
        this.actions = new GitUserActions(creator, runner);
    }

    void addCommitItems(JPopupMenu menu, RevCommit commit) {
        String id = commit.getName();
        String shortId = id.substring(0, 8);
        boolean merge = commit.getParentCount() > 1; // would need a mainline parent
        boolean head = actions.isHead(commit);
        menu.addSeparator();
        item(menu, Bundle.CTL_CheckoutCommit(shortId), true, () -> actions.checkoutRevision(id, shortId));
        item(menu, Bundle.CTL_NewBranch(shortId), true, () -> actions.newBranch(id, shortId));
        item(menu, Bundle.CTL_NewTag(shortId), true, () -> actions.newTag(id, shortId));
        item(menu, Bundle.CTL_CherryPick(), !merge, () -> actions.cherryPick(commit));
        if (head && commit.getParentCount() > 0) {
            item(menu, Bundle.CTL_UndoSoft(), true, actions::undoLastCommit);
        }
        item(menu, head ? Bundle.CTL_Revert() : Bundle.CTL_UndoRevert(), !merge, () -> actions.revert(commit));
        JMenu reset = new JMenu(Bundle.CTL_Reset(shortId));
        item(reset, Bundle.CTL_ResetSoft(), true, () -> actions.reset(id, shortId, ResetType.SOFT));
        item(reset, Bundle.CTL_ResetMixed(), true, () -> actions.reset(id, shortId, ResetType.MIXED));
        item(reset, Bundle.CTL_ResetHard(), true, () -> actions.reset(id, shortId, ResetType.HARD));
        menu.add(reset);
    }

    void addRefItems(JPopupMenu menu, Ref ref) {
        String name = (ref.isSymbolic() ? ref.getTarget() : ref).getName();
        String shortName = Repository.shortenRefName(name);
        boolean local = name.startsWith(Constants.R_HEADS);
        boolean current = local && shortName.equals(creator.getCurrentBranch());
        if (name.startsWith(Constants.R_TAGS)) {
            item(menu, Bundle.CTL_CheckoutTag(shortName), true, () -> actions.checkoutRevision(name, shortName));
        } else if (!name.equals(Constants.HEAD)) { // a detached HEAD is checked out already
            item(menu, Bundle.CTL_CheckoutBranch(shortName), !current, () -> actions.checkoutBranch(name));
        }
        item(menu, Bundle.CTL_NewBranch(shortName), true, () -> actions.newBranch(name, shortName));
        item(menu, Bundle.CTL_NewTag(shortName), true, () -> actions.newTag(name, shortName));
        if (local) item(menu, Bundle.CTL_DeleteBranch(shortName), !current, () -> actions.deleteBranch(name));
    }

    private static void item(JComponent menu, String label, boolean enabled, Runnable action) {
        JMenuItem item = new JMenuItem(label);
        item.setEnabled(enabled);
        item.addActionListener(e -> action.run());
        menu.add(item);
    }
}
