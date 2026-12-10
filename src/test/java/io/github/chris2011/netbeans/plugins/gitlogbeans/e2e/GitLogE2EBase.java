package io.github.chris2011.netbeans.plugins.gitlogbeans.e2e;

import static io.github.chris2011.netbeans.plugins.gitlogbeans.e2e.Ui.edt;
import static io.github.chris2011.netbeans.plugins.gitlogbeans.e2e.Ui.find;
import static io.github.chris2011.netbeans.plugins.gitlogbeans.e2e.Ui.waitFor;

import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.GitLogWindow;
import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.branches.BranchTreePanel;
import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.detail.CommitDetailPanel;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.JTree;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.StoredConfig;
import org.eclipse.jgit.revwalk.RevCommit;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import org.netbeans.api.project.Project;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.Children;
import org.openide.nodes.Node;
import org.openide.util.Lookup;
import org.openide.util.lookup.Lookups;
import org.openide.windows.TopComponent;

/** Opens the real Git Log window on a real repository: main has base, two, three; side has base, side work. */
public abstract class GitLogE2EBase {

    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    protected File dir;
    protected Git git;
    protected RevCommit base;
    protected RevCommit head;
    protected GitLogWindow window;
    protected JTable table;
    protected JTree branches;
    protected JTree files;
    protected JTextField search;
    private TopComponent projectsView;

    @Before
    public void openWindow() throws Exception {
        Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
        RecordingDiffProvider.OPENED.clear();
        dir = tmp.newFolder("demo");
        git = Git.init().setDirectory(dir).setInitialBranch("main").call();
        StoredConfig config = git.getRepository().getConfig(); // identity for commits made by the plugin
        config.setString("user", null, "name", "Tester");
        config.setString("user", null, "email", "tester@example.org");
        config.save();
        base = commit("base", "src/main/java/A.java", "class A {}");
        git.checkout().setCreateBranch(true).setName("side").call();
        commit("side work", "side.txt", "side");
        git.checkout().setName("main").call();
        commit("two", "two.txt", "two");
        git.tag().setName("v1").setMessage("first release").setSigned(false).call();
        head = commit("three", "src/main/java/A.java", "class A { int b; }");

        edt(() -> {
            projectsView = new TopComponent();
            projectsView.open();
            projectsView.requestActive();
            return null;
        });
        select(dir);
        window = edt(() -> {
            GitLogWindow w = new GitLogWindow();
            w.open();
            java.awt.Window frame = javax.swing.SwingUtilities.getWindowAncestor(w);
            frame.setSize(1200, 500);
            frame.validate();
            return w;
        });
        table = find(window, JTable.class);
        branches = find(find(window, BranchTreePanel.class), JTree.class);
        files = find(find(window, CommitDetailPanel.class), JTree.class);
        search = find(find(window, JToolBar.class), JTextField.class);
        waitForRows(4);
    }

    @After
    public void closeWindow() throws Exception {
        if (window == null) return;
        Ui.closePopup();
        edt(() -> {
            for (java.awt.Window w : java.awt.Window.getWindows()) w.dispose();
            window.close();
            projectsView.close();
            return null;
        });
        git.close();
    }

    protected RevCommit commit(String message, String path, String content) throws Exception {
        File file = new File(dir, path);
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), content.getBytes(StandardCharsets.UTF_8));
        git.add().addFilepattern(path).call();
        return git.commit().setMessage(message).setAuthor("Ann", "ann@example.org")
                .setCommitter("Ann", "ann@example.org").setSign(false).call();
    }

    /** Selects a project in the (simulated) Projects view of the IDE. */
    protected void select(File projectDir) throws Exception {
        FileObject folder = FileUtil.toFileObject(FileUtil.normalizeFile(projectDir));
        Project project = new Project() {
            @Override public FileObject getProjectDirectory() { return folder; }
            @Override public Lookup getLookup() { return Lookup.EMPTY; }
        };
        edt(() -> {
            projectsView.requestActive();
            projectsView.setActivatedNodes(new Node[] {
                new AbstractNode(Children.LEAF, Lookups.singleton(project))});
            return null;
        });
    }

    protected void waitForRows(int count) throws Exception {
        waitFor(count + " rows", () -> table.getRowCount() == count);
    }

    protected void waitForStatus(String text) throws Exception {
        waitFor("status " + text, () -> status().equals(text));
    }

    protected String status() {
        Container bar = (Container) ((BorderLayout) window.getLayout())
                .getLayoutComponent(BorderLayout.PAGE_END);
        return find(bar, JLabel.class).getText();
    }

    protected int rowOf(RevCommit commit) throws Exception {
        return edt(() -> {
            for (int i = 0; i < table.getRowCount(); i++) {
                if (commit.equals(table.getValueAt(i, 0))) return i;
            }
            throw new AssertionError("not in the table: " + commit);
        });
    }

    protected void selectCommit(RevCommit commit) throws Exception {
        int row = rowOf(commit);
        edt(() -> {
            table.setRowSelectionInterval(row, row);
            return null;
        });
    }

    protected void commitMenu(RevCommit commit) throws Exception {
        int row = rowOf(commit);
        Ui.rightClick(table, edt(() -> table.getCellRect(row, 1, false)));
    }

    protected void refMenu(String label) throws Exception {
        int row = treeRow(branches, label);
        Ui.rightClick(branches, edt(() -> branches.getRowBounds(row)));
    }

    protected void clickRef(String label) throws Exception {
        int row = treeRow(branches, label);
        edt(() -> {
            branches.setSelectionRow(row);
            return null;
        });
    }

    protected int treeRow(JTree tree, String label) throws Exception {
        waitFor("tree node " + label, () -> labels(tree).contains(label));
        return edt(() -> labels(tree).indexOf(label));
    }

    protected static List<String> labels(JTree tree) {
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < tree.getRowCount(); i++) {
            labels.add(tree.getPathForRow(i).getLastPathComponent().toString());
        }
        return labels;
    }
}
