package io.github.chris2011.netbeans.plugins.gitlogbeans.git;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.eclipse.jgit.revwalk.RevCommit;
import org.netbeans.libs.git.GitException;
import org.netbeans.libs.git.GitRevisionInfo.GitFileInfo;
import org.netbeans.libs.git.GitRevisionInfo.GitFileInfo.Status;

/** The files a commit changed, compared to its first parent. */
public final class CommitFiles {

    private static final int MAX_FILE_BYTES = 2_000_000;
    private static final int BINARY_SCAN_BYTES = 8_000;

    private final GitEngine engine;

    public CommitFiles(LogCreator creator) {
        engine = new GitEngine(creator);
    }

    public List<GitFileInfo> changedIn(RevCommit commit) throws GitException, IOException {
        Map<File, GitFileInfo> files = engine.run((client, monitor) -> commit.getParentCount() == 0
                ? client.log(commit.getName(), monitor).getModifiedFiles()
                : client.getStatus(new File[0], commit.getParent(0).getName(), commit.getName(), monitor));
        return withoutRenameSources(files.values());
    }

    /** The engine lists a renamed file twice, also as a removal of its old path. */
    private static List<GitFileInfo> withoutRenameSources(Collection<GitFileInfo> files) {
        List<GitFileInfo> result = new ArrayList<>(files);
        result.removeIf(f -> f.getStatus() == Status.REMOVED && files.stream().anyMatch(
                other -> other.getStatus() == Status.RENAMED && f.getFile().equals(other.getOriginalFile())));
        return result;
    }

    public String textBefore(RevCommit commit, GitFileInfo file) throws GitException, IOException {
        if (file.getStatus() == Status.ADDED || commit.getParentCount() == 0) return "";
        File old = file.getOriginalFile() != null ? file.getOriginalFile() : file.getFile();
        return text(old, commit.getParent(0).getName());
    }

    public String textAfter(RevCommit commit, GitFileInfo file) throws GitException, IOException {
        return file.getStatus() == Status.REMOVED ? "" : text(file.getFile(), commit.getName());
    }

    private String text(File file, String revision) throws GitException, IOException {
        ByteArrayOutputStream content = new ByteArrayOutputStream();
        boolean found = engine.run((client, monitor) -> client.catFile(file, revision, content, monitor));
        if (!found) return "(file not found in this commit)";
        byte[] bytes = content.toByteArray();
        if (bytes.length > MAX_FILE_BYTES) return "(file too large — " + bytes.length / 1024 + " KB)";
        for (int i = 0; i < Math.min(bytes.length, BINARY_SCAN_BYTES); i++) {
            if (bytes[i] == 0) return "(binary file)";
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
