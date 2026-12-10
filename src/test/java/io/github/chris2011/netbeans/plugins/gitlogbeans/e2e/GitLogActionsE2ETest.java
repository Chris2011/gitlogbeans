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
import javax.swing.JDialog;
import javax.swing.JTextArea;
import javax.swing.JTextField;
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
        Ui.choose("Revert");
        waitForRows(6);
        assertFalse(new File(dir, "side.txt").exists());
    }

    @Test
    public void undoesOnlyTheLastCommitAndKeepsItsChanges() throws Exception {
        commitMenu(base);
        assertNull(Ui.menuItem("Undo Last Commit"));
        Ui.closePopup();
        commitMenu(head);
        Ui.choose("Undo Last Commit");
        waitForRows(3);
        assertTrue(git.status().call().getChanged().contains("src/main/java/A.java"));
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
