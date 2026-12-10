package io.github.chris2011.netbeans.plugins.gitlogbeans.git;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.revwalk.filter.CommitTimeRevFilter;
import org.netbeans.libs.git.GitCherryPickResult;
import org.netbeans.libs.git.GitClient;
import org.netbeans.libs.git.GitException;
import org.netbeans.libs.git.GitRevertResult;

/**
 * Git actions that change the repository, run through NetBeans' own Git engine
 * ({@code org.netbeans.libs.git}). Each one succeeds, returns a note for the user
 * (conflicts left to resolve), or throws with the engine's message. Like git itself,
 * it refuses to overwrite local changes and throws instead.
 */
public final class GitActions {

    private final LogCreator creator;
    private final GitEngine engine;

    public GitActions(LogCreator creator) {
        this.creator = creator;
        this.engine = new GitEngine(creator);
    }

    /** Cancels the running action. */
    public void cancel() {
        engine.cancel();
    }

    /**
     * Checks out a local branch ({@code refs/heads/..}), a tag or commit id (detached HEAD),
     * or a remote branch, via a local branch that is created if missing.
     */
    public void checkout(String refOrId) throws GitException, IOException {
        engine.run((client, monitor) -> {
            if (refOrId.startsWith(Constants.R_HEADS)) {
                client.checkoutRevision(Repository.shortenRefName(refOrId), true, monitor);
            } else if (refOrId.startsWith(Constants.R_REMOTES)) {
                String local = refOrId.substring(refOrId.indexOf('/', Constants.R_REMOTES.length()) + 1);
                if (engine.repository().exactRef(Constants.R_HEADS + local) == null) {
                    client.createBranch(local, refOrId, monitor);
                }
                client.checkoutRevision(local, true, monitor);
            } else {
                client.checkoutRevision(refOrId, true, monitor);
            }
            return null;
        });
    }

    public void createBranch(String name, String startPoint, boolean checkout) throws GitException, IOException {
        engine.run((client, monitor) -> {
            client.createBranch(name, startPoint, monitor);
            if (checkout) client.checkoutRevision(name, true, monitor);
            return null;
        });
    }

    /** An empty {@code message} creates a lightweight tag, otherwise an annotated one. */
    public void createTag(String name, String startPoint, String message) throws GitException, IOException {
        String text = message.trim().isEmpty() ? null : message;
        engine.run((client, monitor) -> client.createTag(name, startPoint, text, false, false, monitor));
    }

    /** @throws GitException.NotMergedException if not merged and {@code force} is false */
    public void deleteBranch(String refName, boolean force) throws GitException, IOException {
        engine.run((client, monitor) -> {
            client.deleteBranch(Repository.shortenRefName(refName), force, monitor);
            return null;
        });
    }

    /** @return a note about conflicts left in the work tree, or {@code null} if committed */
    public String cherryPick(ObjectId commit) throws GitException, IOException {
        GitCherryPickResult result = engine.run((client, monitor) -> client.cherryPick(
                GitClient.CherryPickOperation.BEGIN, new String[] {commit.getName()}, monitor));
        switch (result.getCherryPickStatus()) {
            case OK:
                return null;
            case CONFLICTING:
                return conflicts("Cherry-pick", result.getConflicts());
            default:
                throw new GitException("Cherry-pick " + result.getCherryPickStatus().name().toLowerCase()
                        + ", local changes are in the way: " + names(result.getFailures()));
        }
    }

    /** @return a note about conflicts left in the work tree, or {@code null} if committed */
    public String revert(RevCommit commit) throws GitException, IOException {
        String message = "Revert \"" + commit.getShortMessage() + "\"\n\nThis reverts commit " + commit.getName() + ".";
        GitRevertResult result = engine.run((client, monitor) -> client.revert(commit.getName(), message, true, monitor));
        switch (result.getStatus()) {
            case REVERTED:
            case NO_CHANGE:
                return null;
            case CONFLICTING:
                return conflicts("Revert", result.getConflicts());
            default:
                throw new GitException("Revert failed, local changes are in the way: " + names(result.getFailures()));
        }
    }

    public void reset(String startPoint, GitClient.ResetType mode) throws GitException, IOException {
        engine.run((client, monitor) -> {
            client.reset(startPoint, mode, monitor);
            return null;
        });
    }

    /** Removes the last commit and keeps its changes staged (reset --soft HEAD~1). */
    public void undoLastCommit() throws GitException, IOException {
        reset(Constants.HEAD + "~1", GitClient.ResetType.SOFT);
    }

    public ObjectId headId() throws IOException {
        return engine.repository().resolve(Constants.HEAD);
    }

    /** True if a remote-tracking branch contains the HEAD commit, so undoing it rewrites shared history. */
    public boolean isHeadPushed() throws IOException {
        Repository repo = engine.repository();
        ObjectId head = repo.resolve(Constants.HEAD);
        if (head == null) return false;
        try (RevWalk walk = new RevWalk(repo)) {
            RevCommit headCommit = walk.parseCommit(head);
            for (Ref ref : repo.getRefDatabase().getRefsByPrefix(Constants.R_REMOTES)) {
                if (ref.getObjectId() == null) continue;
                try { walk.markStart(walk.parseCommit(ref.getObjectId())); }
                catch (IOException ignored) {} // broken remote ref
            }
            // Only commits at least as new as HEAD can contain it: keeps the walk short.
            walk.setRevFilter(CommitTimeRevFilter.after(headCommit.getCommitTime() * 1000L));
            for (RevCommit c : walk) {
                if (c.equals(headCommit)) return true;
            }
            return false;
        } finally {
            creator.releasePacksSoon();
        }
    }

    private String conflicts(String action, Collection<File> files) throws IOException {
        return action + " left conflicts in " + names(files) + ". Resolve them and commit.";
    }

    private String names(Collection<File> files) throws IOException {
        List<String> names = new ArrayList<>();
        for (File f : files) names.add(engine.workTree().toPath().relativize(f.toPath()).toString().replace('\\', '/'));
        return names.toString();
    }
}
