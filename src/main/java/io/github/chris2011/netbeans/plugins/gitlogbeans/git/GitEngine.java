package io.github.chris2011.netbeans.plugins.gitlogbeans.git;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.eclipse.jgit.lib.Repository;
import org.netbeans.libs.git.GitClient;
import org.netbeans.libs.git.GitException;
import org.netbeans.libs.git.GitRepository;
import org.netbeans.libs.git.progress.ProgressMonitor;

/** Runs commands of NetBeans' own Git engine ({@code org.netbeans.libs.git}) on the loaded repository. */
final class GitEngine {

    interface Command<T> {
        T run(GitClient client, ProgressMonitor monitor) throws GitException, IOException;
    }

    private final LogCreator creator;
    private volatile boolean canceled;

    GitEngine(LogCreator creator) {
        this.creator = creator;
    }

    <T> T run(Command<T> command) throws GitException, IOException {
        canceled = false;
        GitClient client = GitRepository.getInstance(workTree()).createClient();
        Monitor monitor = new Monitor();
        try {
            T result = command.run(client, monitor);
            monitor.throwErrors();
            if (canceled) throw new GitException("Canceled");
            return result;
        } finally {
            client.release();
        }
    }

    void cancel() {
        canceled = true;
    }

    File workTree() throws IOException {
        return repository().getWorkTree();
    }

    Repository repository() throws IOException {
        Repository repo = creator.getRepository();
        if (repo == null) throw new IOException("No Git repository loaded");
        return repo;
    }

    /** The engine reports some failures only to the monitor: collect them and throw. */
    private final class Monitor extends ProgressMonitor {
        private final List<String> errors = new ArrayList<>();

        @Override public boolean isCanceled() { return canceled; }
        @Override public void started(String command) {}
        @Override public void finished() {}
        @Override public void preparationsFailed(String message) { errors.add(message); }
        @Override public void notifyError(String message) { errors.add(message); }
        @Override public void notifyWarning(String message) {}

        void throwErrors() throws GitException {
            if (!errors.isEmpty()) throw new GitException(String.join("\n", errors));
        }
    }
}
