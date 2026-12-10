package io.github.chris2011.netbeans.plugins.gitlogbeans.git;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.lib.ObjectLoader;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.openide.util.Exceptions;

/**
 * Pure static utilities for reading file content and diffs from a Git repository.
 * All methods are side-effect free with respect to repository state.
 */
public final class GitReaders {

    private static final int MAX_FILE_BYTES  = 2_000_000;
    private static final int BINARY_SCAN_BYTES = 8_000;

    private GitReaders() {}

    /**
     * Returns the list of files changed in {@code commit} vs its first parent.
     * Returns an empty list for errors or null arguments.
     */
    public static List<DiffEntry> changedFiles(Repository repo, RevCommit commit) {
        if (repo == null || commit == null) return Collections.emptyList();
        try (ByteArrayOutputStream sink = new ByteArrayOutputStream();
             DiffFormatter fmt = new DiffFormatter(sink)) {
            fmt.setRepository(repo);
            fmt.setDetectRenames(true);
            if (commit.getParentCount() == 0) {
                return fmt.scan(null, commit.getTree());
            }
            RevCommit parent = commit.getParent(0);
            try (RevWalk rw = new RevWalk(repo)) {
                rw.parseBody(parent);
                return fmt.scan(parent.getTree(), commit.getTree());
            }
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
            return Collections.emptyList();
        }
    }

    /**
     * Returns the raw text content of {@code path} at {@code commit}.
     * Results are stored in {@code cache} (key = "hash:path").
     * Returns a descriptive message for binary or oversized files.
     */
    public static String fileContent(Repository repo, RevCommit commit,
            String path, Map<String, String> cache) {
        if (repo == null || commit == null || path == null) return "";
        String key = commit.getName() + ':' + path;
        String hit = cache.get(key);
        if (hit != null) return hit;

        try (TreeWalk tw = TreeWalk.forPath(repo, path, commit.getTree())) {
            if (tw == null) return "(file not found in this commit)";
            ObjectLoader loader = repo.open(tw.getObjectId(0));
            if (loader.getSize() > MAX_FILE_BYTES) {
                return "(file too large — " + loader.getSize() / 1024 + " KB)";
            }
            byte[] bytes = loader.getBytes();
            int limit = Math.min(bytes.length, BINARY_SCAN_BYTES);
            for (int i = 0; i < limit; i++) {
                if (bytes[i] == 0) return "(binary file)";
            }
            String content = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
            cache.put(key, content);
            return content;
        } catch (IOException ex) {
            return "Error reading file: " + ex.getMessage();
        }
    }

    /**
     * Returns the content of {@code path} from the first parent of {@code commit}
     * (the "before" state for a diff). Returns {@code ""} for initial commits.
     */
    public static String parentFileContent(Repository repo, RevCommit commit,
            String path, Map<String, String> cache) {
        if (repo == null || commit == null || commit.getParentCount() == 0) return "";
        try (RevWalk rw = new RevWalk(repo)) {
            RevCommit parent = rw.parseCommit(commit.getParent(0).getId());
            return fileContent(repo, parent, path, cache);
        } catch (IOException ex) {
            return "";
        }
    }
}
