package io.github.chris2011.netbeans.plugins.gitlogbeans.git;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revplot.PlotWalk;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevFlag;
import org.eclipse.jgit.revwalk.filter.MaxCountRevFilter;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.openide.util.Exceptions;
import org.openide.util.RequestProcessor;

/**
 * Manages access to one Git repository at a time.
 * File reading is delegated to {@link GitReaders}.
 */
public final class LogCreator {

    /** Newest commits loaded per repository; keeps huge repos fast and memory bounded. */
    public static final int MAX_COMMITS = 50_000;

    private volatile Repository repo;
    private volatile File gitDir;
    private volatile String loadedRefState = "";
    // Open pack files block git gc/repack on Windows ("Permission denied"), so release them when idle.
    private final RequestProcessor.Task releasePacks =
            new RequestProcessor("GitLogBeans-Packs", 1).create(() -> {
                Repository current = repo;
                if (current != null) current.getObjectDatabase().close();
            });
    private final Map<String, String> fileContentCache = new ConcurrentHashMap<>();

    // ---- Lifecycle ----------------------------------------------------------

    public void close() {
        if (repo != null) { repo.close(); repo = null; }
        gitDir = null;
        fileContentCache.clear();
    }

    public Repository getRepository() { return repo; }

    /** True if {@code dir} belongs to the repository that is already loaded. */
    public boolean isLoaded(File dir) {
        File current = gitDir;
        return current != null && current.equals(findGitDir(dir));
    }

    private static File findGitDir(File dir) {
        return new FileRepositoryBuilder().findGitDir(dir).getGitDir();
    }

    // ---- Commit loading -----------------------------------------------------

    /**
     * Opens the repository containing {@code dir} (searching parent folders) and
     * returns a commit list for graph rendering. {@link #getRepository()} stays
     * {@code null} if there is none. Pass {@code showReflog=true} to include
     * stash / HEAD reflog.
     */
    public ColoredCommitList loadCommits(File dir, boolean showReflog) throws IOException {
        return loadCommits(dir, showReflog, null);
    }

    /**
     * Like {@link #loadCommits(File, boolean)}, but walks only the history of {@code startRef}
     * (a full ref name or {@code HEAD}), so the graph is drawn for that history alone.
     * {@code null}, or a ref that no longer exists, loads all branches and tags.
     */
    public ColoredCommitList loadCommits(File dir, boolean showReflog, String startRef) throws IOException {
        File found = findGitDir(dir);
        if (found == null) { close(); return new ColoredCommitList(); }
        // Same repo stays open, so readers on other threads never see it closed by a refresh.
        if (!found.equals(gitDir)) {
            close();
            repo = open(found);
            gitDir = found;
        }
        loadedRefState = refState(); // before the walk: a commit during the walk triggers a reload

        try (PlotWalk walk = new PlotWalk(repo)) {
            walk.setRevFilter(MaxCountRevFilter.create(MAX_COMMITS));
            populateStartPoints(walk, showReflog, startRef);
            ColoredCommitList list = new ColoredCommitList();
            list.source(walk);
            list.fillTo(MAX_COMMITS);
            return list;
        } finally {
            releasePacksSoon();
        }
    }

    void releasePacksSoon() {
        releasePacks.schedule(1000);
    }

    /**
     * shortcut: JGit before 6.10 ignores "commondir" of linked worktrees (NetBeans 20 ships 6.7), so this
     * opens the common folder instead, which has the HEAD of the main checkout; drop the fallback once
     * the minimum NetBeans ships a JGit that handles it.
     */
    private static Repository open(File gitDir) throws IOException {
        File commonDir = new File(gitDir, "commondir");
        if (!commonDir.isFile()) return new FileRepositoryBuilder().setGitDir(gitDir).build();
        File dotGit = gitDir.toPath().resolve(readLine(new File(gitDir, "gitdir"))).toFile();
        Repository linked = new FileRepositoryBuilder().setGitDir(gitDir).setWorkTree(dotGit.getParentFile()).build();
        if (linked.getObjectDatabase().exists()) return linked;
        linked.close();
        File common = gitDir.toPath().resolve(readLine(commonDir)).toFile().getCanonicalFile();
        return new FileRepositoryBuilder().setGitDir(common).setWorkTree(dotGit.getParentFile()).build();
    }

    private static String readLine(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim();
    }

    /**
     * True if HEAD or any ref differs from the last load. Compares values, so git gc
     * (which only repacks refs) does not count as a change.
     */
    public boolean refsChanged() {
        if (repo == null) return false;
        try { return !refState().equals(loadedRefState); }
        catch (IOException ex) { return false; } // repo being rewritten: next check decides
    }

    private String refState() throws IOException {
        StringBuilder state = new StringBuilder(readLine(new File(gitDir, Constants.HEAD)));
        for (Ref ref : repo.getRefDatabase().getRefs()) {
            state.append('\n').append(ref.getName()).append('=').append(ref.getObjectId());
        }
        return state.toString();
    }

    private static ObjectId target(Ref ref) {
        ObjectId peeled = ref.getPeeledObjectId();
        return peeled != null ? peeled : ref.getObjectId();
    }

    private void populateStartPoints(PlotWalk walk, boolean showReflog, String startRef) throws IOException {
        Ref start = startRef == null ? null : repo.exactRef(startRef);
        if (start != null && target(start) != null) {
            walk.markStart(walk.parseCommit(target(start)));
            return;
        }
        List<RevCommit> starts = new ArrayList<>();
        for (Ref ref : repo.getRefDatabase().getRefs()) {
            String name = ref.getName();
            if (!showReflog
                    && !name.startsWith(Constants.R_HEADS)
                    && !name.startsWith(Constants.R_REMOTES)
                    && !name.startsWith(Constants.R_TAGS)
                    && !name.equals(Constants.HEAD)) continue;
            ObjectId oid = target(ref);
            if (oid == null) continue; // unborn symbolic ref
            // One broken or non-commit ref must not hide the whole history.
            try { starts.add(walk.parseCommit(oid)); }
            catch (IOException ignored) {}
        }
        if (showReflog) addReflogEntries(walk, starts);
        if (starts.isEmpty()) {
            ObjectId head = repo.resolve(Constants.HEAD);
            if (head != null) starts.add(walk.parseCommit(head));
        }
        for (RevCommit c : starts) {
            if (c.has(RevFlag.UNINTERESTING)) walk.markUninteresting(c);
            else walk.markStart(c);
        }
    }

    private void addReflogEntries(PlotWalk walk, List<RevCommit> starts) {
        try {
            org.eclipse.jgit.lib.ReflogReader rr = repo.getReflogReader(Constants.HEAD);
            if (rr != null) {
                for (org.eclipse.jgit.lib.ReflogEntry e : rr.getReverseEntries()) {
                    ObjectId id = e.getNewId();
                    if (id != null && !ObjectId.zeroId().equals(id))
                        try { starts.add(walk.parseCommit(id)); } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}
        try {
            Ref stash = repo.exactRef("refs/stash");
            if (stash != null) starts.add(walk.parseCommit(stash.getObjectId()));
        } catch (Exception ignored) {}
    }

    // ---- Repository metadata ------------------------------------------------

    /** Branches, remote branches and tags; a detached HEAD comes first, it has no branch to show it. */
    public List<Ref> getAllRefs() {
        if (repo == null) return Collections.emptyList();
        try {
            List<Ref> refs = new ArrayList<>();
            Ref head = repo.exactRef(Constants.HEAD);
            if (head != null && !head.isSymbolic() && head.getObjectId() != null) refs.add(head);
            refs.addAll(repo.getRefDatabase().getRefsByPrefix(Constants.R_HEADS));
            refs.addAll(repo.getRefDatabase().getRefsByPrefix(Constants.R_REMOTES));
            refs.addAll(repo.getRefDatabase().getRefsByPrefix(Constants.R_TAGS));
            return refs;
        } catch (IOException ex) { Exceptions.printStackTrace(ex); return Collections.emptyList(); }
    }

    /** Returns the current branch, or {@code "HEAD (detached at <short id>)"}. */
    public String getCurrentBranch() {
        File current = gitDir;
        if (current == null) return "";
        try {
            String head = readLine(new File(current, Constants.HEAD));
            return head.startsWith("ref: ") ? Repository.shortenRefName(head.substring(5))
                    : "HEAD (detached at " + head.substring(0, Math.min(8, head.length())) + ")";
        } catch (IOException ex) { return ""; }
    }

    public String getRepoName() {
        if (repo == null) return "Git Log";
        return repo.isBare() ? repo.getDirectory().getName() : repo.getWorkTree().getName();
    }

    // ---- File / diff reading (delegated to GitReaders) ----------------------

    public List<DiffEntry> getChangedFiles(RevCommit commit) {
        releasePacksSoon();
        return GitReaders.changedFiles(repo, commit);
    }

    public String getFileContent(RevCommit commit, String path) {
        releasePacksSoon();
        return GitReaders.fileContent(repo, commit, path, fileContentCache);
    }

    public String getParentFileContent(RevCommit commit, String path) {
        releasePacksSoon();
        return GitReaders.parentFileContent(repo, commit, path, fileContentCache);
    }
}
