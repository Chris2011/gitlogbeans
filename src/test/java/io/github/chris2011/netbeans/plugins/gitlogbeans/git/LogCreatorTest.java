package io.github.chris2011.netbeans.plugins.gitlogbeans.git;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.table.CommitTablePanel;
import java.io.File;
import java.util.List;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.revwalk.RevCommit;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class LogCreatorTest {

    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private final LogCreator creator = new LogCreator();
    private File dir;
    private Git git;
    private RevCommit first;

    @Before
    public void createRepository() throws Exception {
        dir = tmp.newFolder("repo");
        git = Git.init().setDirectory(dir).setInitialBranch("main").call();
        first = commit("one");
        commit("two");
        git.tag().setName("annotated").setMessage("tag").call();
        git.tag().setName("light").setAnnotated(false).call();
        commit("three");
    }

    @After
    public void closeRepository() {
        creator.close();
        git.close();
    }

    private RevCommit commit(String message) throws Exception {
        return git.commit().setMessage(message).setAuthor("t", "t@t").setCommitter("t", "t@t")
                .setAllowEmpty(true).setSign(false).call();
    }

    private Ref ref(String name) {
        return creator.getAllRefs().stream().filter(r -> r.getName().equals(name)).findFirst().get();
    }

    /** Selecting a ref must show its whole history, not only the commit it points to. */
    @Test
    public void selectingRefShowsItsHistory() throws Exception {
        CommitTablePanel table = new CommitTablePanel();
        table.setCommitList(creator.loadCommits(dir, false));
        assertEquals(3, table.getVisibleRowCount());
        assertEquals(3, creator.loadCommits(dir, false, Constants.R_HEADS + "main").size());
        assertEquals(2, creator.loadCommits(dir, false, Constants.R_TAGS + "annotated").size());
        assertEquals(2, creator.loadCommits(dir, false, Constants.R_TAGS + "light").size());
        assertEquals(3, creator.loadCommits(dir, false, Constants.R_HEADS + "deleted").size());
    }

    /** The graph of a selected ref is built for its history alone, so no lane is cut off. */
    @Test
    public void selectedRefGetsItsOwnGraph() throws Exception {
        git.checkout().setCreateBranch(true).setName("side").setStartPoint(first).call();
        commit("side work");
        git.checkout().setName("main").call();

        ColoredCommitList all = creator.loadCommits(dir, false);
        assertEquals(4, all.size());
        assertTrue(all.stream().anyMatch(c -> c.getLane().getPosition() > 0));

        ColoredCommitList main = creator.loadCommits(dir, false, Constants.R_HEADS + "main");
        assertEquals(3, main.size());
        assertTrue(main.stream().allMatch(c -> c.getLane().getPosition() == 0));
    }

    @Test
    public void attachedHeadIsNotListedAsRef() throws Exception {
        creator.loadCommits(dir, false);
        assertEquals("main", creator.getCurrentBranch());
        assertFalse(creator.getAllRefs().stream().anyMatch(r -> r.getName().equals(Constants.HEAD)));
    }

    @Test
    public void detachedHeadIsShownWithItsOwnCommits() throws Exception {
        creator.loadCommits(dir, false);
        git.checkout().setName(first.getName()).call();
        assertTrue(creator.refsChanged());
        RevCommit detachedOnly = commit("only on detached HEAD");

        ColoredCommitList list = creator.loadCommits(dir, false);
        assertEquals(4, list.size());
        assertEquals(detachedOnly, list.get(0));
        assertEquals("HEAD (detached at " + detachedOnly.getName().substring(0, 8) + ")",
                creator.getCurrentBranch());

        List<Ref> refs = creator.getAllRefs();
        assertEquals(Constants.HEAD, refs.get(0).getName());
        assertEquals(2, creator.loadCommits(dir, false, refs.get(0).getName()).size());
    }

    @Test
    public void linkedWorktreeShowsTheHistory() throws Exception {
        File tree = new File(tmp.getRoot(), "linked");
        // JGit cannot create linked worktrees
        Process process = new ProcessBuilder("git", "worktree", "add", "-b", "linked", tree.getPath())
                .directory(dir).redirectErrorStream(true).redirectOutput(tmp.newFile()).start();
        assertEquals(0, process.waitFor());
        assertEquals(3, creator.loadCommits(tree, false).size());
        assertEquals("linked", creator.getCurrentBranch());
        assertEquals("linked", creator.getRepoName());
    }
}
