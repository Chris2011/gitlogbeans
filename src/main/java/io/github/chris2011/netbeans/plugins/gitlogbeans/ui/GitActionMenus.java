package io.github.chris2011.netbeans.plugins.gitlogbeans.ui;

import io.github.chris2011.netbeans.plugins.gitlogbeans.git.GitActions;
import io.github.chris2011.netbeans.plugins.gitlogbeans.git.LogCreator;
import java.awt.Component;
import java.awt.GridLayout;
import java.io.IOException;
import java.util.concurrent.Callable;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.netbeans.libs.git.GitClient.ResetType;
import org.netbeans.libs.git.GitException;

/** Git actions in the context menus of the commit table and the branch tree. */
final class GitActionMenus {

    /** Runs an action off the EDT; its result is a note for the user or {@code null}. */
    interface Runner {
        void run(String title, Callable<String> action);
    }

    private interface GitOp {
        void run() throws Exception;
    }

    private final Component parent;
    private final LogCreator creator;
    private final GitActions git;
    private final Runner runner;

    GitActionMenus(Component parent, LogCreator creator, Runner runner) {
        this.parent = parent;
        this.creator = creator;
        this.git = new GitActions(creator);
        this.runner = runner;
    }

    void addCommitItems(JPopupMenu menu, RevCommit commit) {
        String id = commit.getName();
        String shortId = id.substring(0, 8);
        boolean merge = commit.getParentCount() > 1; // would need a mainline parent
        menu.addSeparator();
        item(menu, "Checkout Commit " + shortId, true, () -> run("Checkout", () -> git.checkout(id)));
        item(menu, "New Branch from " + shortId + "…", true, () -> newBranch(id));
        item(menu, "New Tag on " + shortId + "…", true, () -> newTag(id));
        item(menu, "Cherry-Pick", !merge, () -> runner.run("Cherry-Pick", () -> git.cherryPick(commit)));
        item(menu, "Revert", !merge, () -> runner.run("Revert", () -> git.revert(commit)));
        JMenu reset = new JMenu("Reset Current Branch to " + shortId);
        item(reset, "Soft (keep changes staged)", true, () -> run("Reset", () -> git.reset(id, ResetType.SOFT)));
        item(reset, "Mixed (keep changes unstaged)", true, () -> run("Reset", () -> git.reset(id, ResetType.MIXED)));
        item(reset, "Hard (discard changes)…", true, () -> {
            if (confirm("Reset --hard to " + shortId + " discards all uncommitted changes"
                    + " and the commits after it on the current branch. Continue?")) {
                run("Reset", () -> git.reset(id, ResetType.HARD));
            }
        });
        menu.add(reset);
        if (commit.getParentCount() > 0 && commit.equals(headId())) {
            item(menu, "Undo Last Commit", true, this::undoLastCommit);
        }
    }

    void addRefItems(JPopupMenu menu, Ref ref) {
        String name = (ref.isSymbolic() ? ref.getTarget() : ref).getName();
        String shortName = Repository.shortenRefName(name);
        boolean local = name.startsWith(Constants.R_HEADS);
        boolean current = local && shortName.equals(creator.getCurrentBranch());
        if (!name.equals(Constants.HEAD)) { // a detached HEAD is checked out already
            item(menu, "Checkout " + shortName, !current, () -> run("Checkout", () -> git.checkout(name)));
        }
        item(menu, "New Branch from " + shortName + "…", true, () -> newBranch(name));
        item(menu, "New Tag on " + shortName + "…", true, () -> newTag(name));
        if (local) item(menu, "Delete Branch " + shortName + "…", !current, () -> deleteBranch(name, shortName));
    }

    private void undoLastCommit() {
        boolean pushed;
        try {
            pushed = git.isHeadPushed();
        } catch (IOException ex) {
            pushed = true; // unknown: ask rather than rewrite shared history silently
        }
        if (pushed && !confirm("The last commit is already on a remote branch."
                + " Undoing it rewrites shared history. Continue?")) {
            return;
        }
        run("Undo Last Commit", git::undoLastCommit);
    }

    private void newBranch(String startPoint) {
        JTextField name = new JTextField(24);
        JCheckBox checkout = new JCheckBox("Checkout the new branch", true);
        if (!ask("New Branch", new JLabel("Branch name:"), name, checkout) || name.getText().trim().isEmpty()) return;
        String branch = name.getText().trim();
        run("New Branch", () -> git.createBranch(branch, startPoint, checkout.isSelected()));
    }

    private void newTag(String startPoint) {
        JTextField name = new JTextField(24);
        JTextField message = new JTextField(24);
        if (!ask("New Tag", new JLabel("Tag name:"), name,
                new JLabel("Message (optional, creates an annotated tag):"), message)
                || name.getText().trim().isEmpty()) {
            return;
        }
        String tag = name.getText().trim();
        String text = message.getText();
        run("New Tag", () -> git.createTag(tag, startPoint, text));
    }

    private void deleteBranch(String name, String shortName) {
        if (!confirm("Delete branch " + shortName + "?")) return;
        runner.run("Delete Branch", () -> {
            try {
                git.deleteBranch(name, false);
            } catch (GitException.NotMergedException ex) {
                SwingUtilities.invokeLater(() -> {
                    if (confirm("Branch " + shortName + " is not fully merged; its commits may be lost."
                            + " Delete it anyway?")) {
                        run("Delete Branch", () -> git.deleteBranch(name, true));
                    }
                });
            }
            return null;
        });
    }

    private Object headId() {
        try {
            return git.headId();
        } catch (IOException ex) {
            return null;
        }
    }

    private void run(String title, GitOp op) {
        runner.run(title, () -> {
            op.run();
            return null;
        });
    }

    private boolean confirm(String message) {
        return JOptionPane.showConfirmDialog(parent, message, "Git", JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private boolean ask(String title, JComponent... fields) {
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 4));
        for (JComponent field : fields) panel.add(field);
        return JOptionPane.showConfirmDialog(parent, panel, title, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION;
    }

    private static void item(JComponent menu, String label, boolean enabled, Runnable action) {
        JMenuItem item = new JMenuItem(label);
        item.setEnabled(enabled);
        item.addActionListener(e -> action.run());
        menu.add(item);
    }
}
