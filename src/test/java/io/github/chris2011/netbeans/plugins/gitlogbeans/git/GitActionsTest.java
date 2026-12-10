package io.github.chris2011.netbeans.plugins.gitlogbeans.git;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.revwalk.RevCommit;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.netbeans.libs.git.GitClient.ResetType;
import org.netbeans.libs.git.GitException;

public class GitActionsTest {

    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private final LogCreator creator = new LogCreator();
    private final GitActions actions = new GitActions(creator);
    private File dir;
    private Git git;
    private RevCommit base;

    @Before
    public void createRepository() throws Exception {
        dir = tmp.newFolder("repo");
        git = Git.init().setDirectory(dir).setInitialBranch("main").call();
        base = commitFile("a.txt", "base");
        creator.loadCommits(dir, false);
    }

    @After
    public void closeRepository() {
        creator.close();
        git.close();
    }

    private RevCommit commitFile(String file, String content) throws Exception {
        write(file, content);
        git.add().addFilepattern(file).call();
        return git.commit().setMessage(file + "=" + content).setAuthor("t", "t@t").setCommitter("t", "t@t")
                .setSign(false).call();
    }

    private void write(String file, String content) throws Exception {
        Files.write(new File(dir, file).toPath(), content.getBytes(StandardCharsets.UTF_8));
    }

    private String read(String file) throws Exception {
        return new String(Files.readAllBytes(new File(dir, file).toPath()), StandardCharsets.UTF_8);
    }

    private String branch() throws Exception {
        return git.getRepository().getBranch();
    }

    @Test
    public void checksOutBranchTagAndCommit() throws Exception {
        git.branchCreate().setName("feature").call();
        actions.checkout(Constants.R_HEADS + "feature");
        assertEquals("feature", branch());

        git.tag().setName("v1").setMessage("annotated").call();
        actions.checkout(Constants.R_TAGS + "v1");
        assertEquals(base.getName(), branch()); // detached

        actions.checkout(Constants.R_HEADS + "main");
        actions.checkout(base.getName());
        assertEquals(base.getName(), branch());
    }

    @Test
    public void checkingOutRemoteBranchCreatesLocalBranch() throws Exception {
        RefUpdate update = git.getRepository().updateRef(Constants.R_REMOTES + "origin/remote-work");
        update.setNewObjectId(base);
        update.update();
        actions.checkout(Constants.R_REMOTES + "origin/remote-work");
        assertEquals("remote-work", branch());
        assertNotNull(git.getRepository().exactRef(Constants.R_HEADS + "remote-work"));
    }

    @Test
    public void checkoutRefusesToOverwriteLocalChanges() throws Exception {
        git.branchCreate().setName("other").call();
        actions.checkout(Constants.R_HEADS + "other");
        commitFile("a.txt", "other");
        actions.checkout(Constants.R_HEADS + "main");
        write("a.txt", "uncommitted");
        try {
            actions.checkout(Constants.R_HEADS + "other");
            fail("checkout must not overwrite local changes");
        } catch (GitException.CheckoutConflictException expected) {
            assertEquals("uncommitted", read("a.txt"));
            assertEquals("main", branch());
        }
    }

    @Test
    public void createsBranchAndTags() throws Exception {
        actions.createBranch("new", base.getName(), true);
        assertEquals("new", branch());
        actions.createTag("light", Constants.R_HEADS + "main", "");
        actions.createTag("annotated", base.getName(), "release");
        Ref light = git.getRepository().exactRef(Constants.R_TAGS + "light");
        Ref annotated = git.getRepository().getRefDatabase().peel(
                git.getRepository().exactRef(Constants.R_TAGS + "annotated"));
        assertEquals(base, light.getObjectId());
        assertEquals(base, annotated.getPeeledObjectId());
    }

    @Test
    public void unmergedBranchNeedsForceToDelete() throws Exception {
        git.checkout().setCreateBranch(true).setName("work").call();
        commitFile("b.txt", "work");
        git.checkout().setName("main").call();
        try {
            actions.deleteBranch(Constants.R_HEADS + "work", false);
            fail("unmerged branch must not be deleted without force");
        } catch (GitException.NotMergedException expected) {
            assertNotNull(git.getRepository().exactRef(Constants.R_HEADS + "work"));
        }
        actions.deleteBranch(Constants.R_HEADS + "work", true);
        assertNull(git.getRepository().exactRef(Constants.R_HEADS + "work"));
    }

    @Test
    public void cherryPicksAndReportsConflicts() throws Exception {
        git.checkout().setCreateBranch(true).setName("side").call();
        RevCommit addB = commitFile("b.txt", "side");
        RevCommit changeA = commitFile("a.txt", "side");
        git.checkout().setName("main").call();

        assertNull(actions.cherryPick(addB));
        assertEquals("side", read("b.txt"));

        commitFile("a.txt", "main");
        String note = actions.cherryPick(changeA);
        assertNotNull(note);
        assertTrue(note, note.contains("a.txt"));
    }

    @Test
    public void revertsCommit() throws Exception {
        RevCommit change = commitFile("a.txt", "changed");
        assertNull(actions.revert(change));
        assertEquals("base", read("a.txt"));
    }

    @Test
    public void resetHardDiscardsChanges() throws Exception {
        commitFile("a.txt", "second");
        write("a.txt", "dirty");
        actions.reset(base.getName(), ResetType.HARD);
        assertEquals("base", read("a.txt"));
        assertEquals(base, actions.headId());
    }

    @Test
    public void undoLastCommitKeepsChangesStaged() throws Exception {
        commitFile("a.txt", "oops");
        actions.undoLastCommit();
        assertEquals(base, actions.headId());
        assertEquals("oops", read("a.txt"));
        assertTrue(git.status().call().getChanged().contains("a.txt"));
    }

    @Test
    public void detectsPushedHead() throws Exception {
        assertFalse(actions.isHeadPushed());
        RefUpdate update = git.getRepository().updateRef(Constants.R_REMOTES + "origin/main");
        update.setNewObjectId(base);
        update.update();
        assertTrue(actions.isHeadPushed());
        commitFile("a.txt", "local only");
        assertFalse(actions.isHeadPushed());
    }
}
