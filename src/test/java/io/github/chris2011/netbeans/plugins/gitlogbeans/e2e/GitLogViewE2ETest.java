package io.github.chris2011.netbeans.plugins.gitlogbeans.e2e;

import static io.github.chris2011.netbeans.plugins.gitlogbeans.e2e.Ui.edt;
import static io.github.chris2011.netbeans.plugins.gitlogbeans.e2e.Ui.find;
import static io.github.chris2011.netbeans.plugins.gitlogbeans.e2e.Ui.waitFor;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.event.KeyEvent;
import java.io.File;
import java.util.Arrays;
import javax.swing.JCheckBox;
import javax.swing.JToolBar;
import javax.swing.JViewport;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.ResetCommand;
import org.eclipse.jgit.revwalk.RevCommit;
import org.junit.Test;

/** What the window shows, and when it updates. */
public class GitLogViewE2ETest extends GitLogE2EBase {

    private void type(String text) throws Exception {
        edt(() -> {
            search.setText(text);
            return null;
        });
    }

    @Test
    public void showsHistoryBranchesAndTitle() throws Exception {
        waitForStatus("4 commits  |  demo");
        assertEquals("Git log for demo", window.getDisplayName());
        assertEquals(Arrays.asList("Local Branches", "main", "side", "Remote Branches", "Tags", "v1"),
                edt(() -> labels(branches)));
    }

    @Test
    public void columnsFillTheTableExactly() throws Exception {
        waitFor("columns as wide as the table", () ->
                table.getColumnModel().getTotalColumnWidth() == ((JViewport) table.getParent()).getWidth());
    }

    @Test
    public void selectedBranchOrTagShowsOnlyItsHistory() throws Exception {
        clickRef("side");
        waitForRows(2);
        assertEquals("a branch is not a search", "", edt(search::getText));
        clickRef("v1");
        waitFor("history of v1", () -> table.getRowCount() == 2 && rowText(0).equals("two"));
        clickRef("Local Branches");
        waitForRows(4);
    }

    private String rowText(int row) {
        return ((RevCommit) table.getValueAt(row, 0)).getShortMessage();
    }

    @Test
    public void rightClickOnABranchOnlyOpensItsMenu() throws Exception {
        clickRef("side");
        waitForRows(2);
        refMenu("main");
        assertTrue(Ui.menuItem("New Branch from main").isEnabled());
        Ui.closePopup();
        assertEquals("side", edt(() -> String.valueOf(branches.getSelectionPath().getLastPathComponent())));
        Thread.sleep(500);
        assertEquals(2, (int) edt(table::getRowCount));
    }

    @Test
    public void filteringTheTreeKeepsTheSelectedBranch() throws Exception {
        clickRef("side");
        waitForRows(2);
        edt(() -> {
            find(branches.getParent().getParent().getParent(), javax.swing.JTextField.class).setText("sid");
            return null;
        });
        assertEquals("side", edt(() -> String.valueOf(branches.getSelectionPath().getLastPathComponent())));
        Thread.sleep(500);
        assertEquals(2, (int) edt(table::getRowCount));
    }

    @Test
    public void searchFiltersAndEscapeClears() throws Exception {
        type("SIDE");
        waitForStatus("1 of 4 commits");
        type(base.getName().substring(0, 10));
        waitFor("commit found by hash", () -> table.getRowCount() == 1 && rowText(0).equals("base"));
        Ui.press(search, KeyEvent.VK_ESCAPE);
        waitForRows(4);
    }

    @Test
    public void activeSearchIsStillCountedAfterSwitchingProject() throws Exception {
        type("three");
        waitForStatus("1 of 4 commits");
        File other = tmp.newFolder("other");
        try (Git g = Git.init().setDirectory(other).call()) {
            g.commit().setMessage("unrelated").setAllowEmpty(true).setAuthor("t", "t@t").setCommitter("t", "t@t")
                    .setSign(false).call();
        }
        select(other);
        waitForStatus("0 of 1 commits");
    }

    @Test
    public void reflogIsOffUntilChecked() throws Exception {
        git.reset().setMode(ResetCommand.ResetType.HARD).setRef("HEAD~1").call();
        waitForRows(3);
        edt(() -> {
            find(find(window, JToolBar.class), JCheckBox.class).doClick();
            return null;
        });
        waitForRows(4); // the dropped commit is still in the reflog
    }

    @Test
    public void newCommitAppearsAndSelectionStays() throws Exception {
        selectCommit(base);
        RevCommit added = commit("four", "four.txt", "four");
        waitForRows(5);
        assertEquals(0, rowOf(added));
        assertEquals(rowOf(base), (int) edt(table::getSelectedRow));
    }

    @Test
    public void detachedHeadIsListed() throws Exception {
        git.checkout().setName(base.getName()).call();
        treeRow(branches, "HEAD (detached at " + base.getName().substring(0, 8) + ")");
    }

    @Test
    public void followsTheSelectedProject() throws Exception {
        select(tmp.newFolder("plain"));
        waitForStatus("No Git repository in plain");
        assertEquals(0, (int) edt(table::getRowCount));
        assertEquals("Git log for plain", window.getDisplayName());

        File empty = tmp.newFolder("empty");
        Git.init().setDirectory(empty).call().close();
        select(empty);
        waitForStatus("0 commits  |  empty");

        select(dir);
        waitForStatus("4 commits  |  demo");
    }

    @Test
    public void projectInASubfolderUsesTheSurroundingRepository() throws Exception {
        select(tmp.newFolder("plain"));
        waitForStatus("No Git repository in plain");
        select(new File(dir, "src"));
        waitForStatus("4 commits  |  demo");
        assertTrue(edt(() -> labels(branches)).contains("main"));
    }
}
