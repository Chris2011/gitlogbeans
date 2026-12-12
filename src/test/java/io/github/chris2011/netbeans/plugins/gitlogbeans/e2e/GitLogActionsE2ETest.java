package io.github.chris2011.netbeans.plugins.gitlogbeans.e2e;

import static io.github.chris2011.netbeans.plugins.gitlogbeans.e2e.Ui.edt;
import static io.github.chris2011.netbeans.plugins.gitlogbeans.e2e.Ui.find;
import static io.github.chris2011.netbeans.plugins.gitlogbeans.e2e.Ui.waitFor;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.event.KeyEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import org.eclipse.jgit.api.MergeCommand;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.revwalk.RevCommit;
import org.junit.Test;

/** What the user can do: look into commits and run git actions from the context menus. */
public class GitLogActionsE2ETest extends GitLogE2EBase {

    private ObjectId resolve(String rev) throws Exception {
        return git.getRepository().resolve(rev);
    }

    private void waitForHead(String what, ObjectId id) throws Exception {
        waitFor(what, () -> id.equals(resolve(Constants.HEAD)));
    }

    private String nextDiff() throws Exception {
        return RecordingDiffProvider.OPENED.poll(15, TimeUnit.SECONDS);
    }

    @Test
    public void commitShowsMessageAndFilesAndOpensDiff() throws Exception {
        selectCommit(head);
        int file = treeRow(files, "A.java");
        assertEquals("three", edt(() -> find(files.getParent().getParent().getParent().getParent(),
                JTextArea.class).getText()).trim());
        assertEquals(Arrays.asList("src/main/java", "A.java"), edt(() -> labels(files)));

        Ui.doubleClick(files, edt(() -> files.getRowBounds(file)));
        assertEquals("class A {}|class A { int b; }", nextDiff());
        Ui.press(files, KeyEvent.VK_ENTER);
        assertEquals("class A {}|class A { int b; }", nextDiff());
    }

    @Test
    public void rightClickOnAnUnselectedFileOpensItsMenu() throws Exception {
        selectCommit(head);
        int file = treeRow(files, "A.java");
        Ui.rightClick(files, edt(() -> files.getRowBounds(file)));
        Ui.choose("Open in Diff Tool");
        assertEquals("class A {}|class A { int b; }", nextDiff());
    }

    @Test
    public void renamedFileIsOneEntryWithItsOldContent() throws Exception {
        git.rm().addFilepattern("two.txt").call();
        RevCommit renamed = commit("rename", "renamed.txt", "two");
        waitForRows(5);
        selectCommit(renamed);
        int file = treeRow(files, "renamed.txt");
        assertEquals(1, (int) edt(files::getRowCount));
        Ui.doubleClick(files, edt(() -> files.getRowBounds(file)));
        assertEquals("two|two", nextDiff());
    }

    @Test
    public void checksOutCommitAndBranch() throws Exception {
        commitMenu(base);
        Ui.choose("Checkout Commit");
        Ui.accept(Ui.dialog("Checkout"));
        waitForHead("detached HEAD", base);
        treeRow(branches, "HEAD (detached at " + base.getName().substring(0, 8) + ")");

        refMenu("side");
        Ui.choose("Checkout side");
        waitFor("branch side", () -> "side".equals(git.getRepository().getBranch()));
    }

    @Test
    public void failedCheckoutShowsAnErrorAndKeepsLocalChanges() throws Exception {
        File file = new File(dir, "two.txt");
        Files.write(file.toPath(), "edited".getBytes(StandardCharsets.UTF_8));
        commitMenu(base);
        Ui.choose("Checkout Commit");
        Ui.accept(Ui.dialog("Checkout"));
        Ui.accept(Ui.dialog("Checkout failed"));
        assertEquals("edited", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        assertEquals("main", git.getRepository().getBranch());
    }

    @Test
    public void createsBranchAndTag() throws Exception {
        commitMenu(base);
        Ui.choose("New Branch from");
        enter(Ui.dialog("New Branch"), "feature");
        treeRow(branches, "feature");
        waitFor("branch checked out", () -> "feature".equals(git.getRepository().getBranch()));

        commitMenu(head);
        Ui.choose("New Tag on");
        enter(Ui.dialog("New Tag"), "v2");
        treeRow(branches, "v2");
        assertEquals(head, resolve("refs/tags/v2"));
    }

    @Test
    public void checksOutCommitAsNewBranch() throws Exception {
        commitMenu(base);
        Ui.choose("Checkout Commit");
        JDialog dialog = Ui.dialog("Checkout");
        edt(() -> {
            find(dialog.getRootPane(), JCheckBox.class).doClick();
            return null;
        });
        enter(dialog, "from-base");
        waitFor("branch from-base", () -> "from-base".equals(git.getRepository().getBranch()));
        assertEquals(base, resolve(Constants.HEAD));
    }

    @Test
    public void refusesInvalidAndExistingBranchNames() throws Exception {
        for (String name : new String[] {"", "side", "no spaces"}) {
            commitMenu(base);
            Ui.choose("New Branch from");
            enter(Ui.dialog("New Branch"), name);
        }
        commitMenu(base);
        Ui.choose("New Branch from");
        enter(Ui.dialog("New Branch"), "valid");
        treeRow(branches, "valid");
        assertEquals(3, git.branchList().call().size()); // main, side, valid
    }

    @Test
    public void mergeShowsWhatItBroughtIntoItsFirstParent() throws Exception {
        git.merge().include(resolve("side")).setFastForward(MergeCommand.FastForwardMode.NO_FF)
                .setMessage("merge side").call();
        waitForRows(5);
        selectCommit(git.getRepository().parseCommit(resolve(Constants.HEAD)));
        int file = treeRow(files, "side.txt");
        assertEquals(1, (int) edt(files::getRowCount));
        Ui.doubleClick(files, edt(() -> files.getRowBounds(file)));
        assertEquals("|side", nextDiff());
    }

    @Test
    public void firstCommitAndDeletedFileOpenInTheDiff() throws Exception {
        selectCommit(base);
        int added = treeRow(files, "A.java");
        Ui.doubleClick(files, edt(() -> files.getRowBounds(added)));
        assertEquals("|class A {}", nextDiff());

        git.rm().addFilepattern("two.txt").call();
        RevCommit removal = git.commit().setMessage("remove").setAuthor("Ann", "a@a").setCommitter("Ann", "a@a")
                .setSign(false).call();
        waitForRows(5);
        selectCommit(removal);
        int removed = treeRow(files, "two.txt");
        Ui.doubleClick(files, edt(() -> files.getRowBounds(removed)));
        assertEquals("two|", nextDiff());
    }

    private void enter(JDialog dialog, String text) throws Exception {
        edt(() -> {
            find(dialog.getRootPane(), JTextField.class).setText(text);
            return null;
        });
        Ui.accept(dialog);
    }

    @Test
    public void deletesUnmergedBranchOnlyAfterSecondConfirmation() throws Exception {
        refMenu("main");
        assertFalse("current branch", Ui.menuItem("Delete Branch").isEnabled());
        Ui.closePopup();
        refMenu("side");
        Ui.choose("Delete Branch side");
        JDialog first = Ui.dialog("Git");
        Ui.accept(first);
        waitFor("second confirmation", () -> !first.isShowing());
        JDialog second = Ui.dialog("Git");
        assertNotNull("not deleted yet", resolve("side"));
        Ui.accept(second);
        waitFor("branch gone", () -> !labels(branches).contains("side"));
        assertNull(resolve("side"));
    }

    @Test
    public void cherryPicksAndReverts() throws Exception {
        RevCommit side = git.getRepository().parseCommit(resolve("side"));
        commitMenu(side);
        Ui.choose("Cherry-Pick");
        waitForRows(5);
        assertTrue(new File(dir, "side.txt").exists());

        commitMenu(git.getRepository().parseCommit(resolve(Constants.HEAD)));
        Ui.choose("Revert Commit");
        waitForRows(6);
        assertFalse(new File(dir, "side.txt").exists());
    }

    @Test
    public void undoLastCommitIsOnTheCheckedOutBranchAndKeepsTheChanges() throws Exception {
        commitMenu(head);
        assertNull("not on a single commit", Ui.menuItem("Undo"));
        Ui.closePopup();
        refMenu("side");
        assertNull("not on another branch", Ui.menuItem("Undo"));
        Ui.closePopup();
        refMenu("main");
        Ui.choose("Undo Last Commit");
        waitForHead("HEAD moved back", head.getParent(0)); // right-click on main already filtered to 3 rows
        assertTrue(git.status().call().getChanged().contains("src/main/java/A.java"));
    }

    @Test
    public void revertsAnOlderCommitWithANewCommit() throws Exception {
        commitMenu(git.getRepository().parseCommit(resolve("HEAD~1")));
        Ui.choose("Revert Commit");
        waitForRows(5);
        assertFalse(new File(dir, "two.txt").exists());
        assertTrue("later commits stay", new File(dir, "src/main/java/A.java").exists());
    }

    @Test
    public void createsBranchFromAnotherBranch() throws Exception {
        refMenu("side");
        Ui.choose("New Branch from side");
        enter(Ui.dialog("New Branch"), "from-side");
        treeRow(branches, "from-side");
        assertEquals(resolve("side"), resolve("from-side"));
    }

    @Test
    public void hardResetAsksFirst() throws Exception {
        commitMenu(base);
        Ui.choose("Hard (discard changes)");
        JDialog dialog = Ui.dialog("Git");
        assertEquals(head, resolve(Constants.HEAD));
        Ui.accept(dialog);
        waitForHead("reset HEAD", base);
        assertFalse(new File(dir, "two.txt").exists());
    }
}
