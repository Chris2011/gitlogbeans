package io.github.chris2011.netbeans.plugins.gitlogbeans.ui;

import io.github.chris2011.netbeans.plugins.gitlogbeans.git.ColoredCommitList;
import io.github.chris2011.netbeans.plugins.gitlogbeans.git.LogCreator;
import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.branches.BranchTreePanel;
import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.detail.CommitDetailPanel;
import io.github.chris2011.netbeans.plugins.gitlogbeans.ui.table.CommitTablePanel;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.BorderFactory;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.netbeans.api.project.Project;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.filesystems.FileUtil;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

@ConvertAsProperties(
    dtd = "-//io.github.chris2011.netbeans.plugins.gitlogbeans.ui//GitLogWindow//EN",
    autostore = false
)
@TopComponent.Description(
    preferredID = "GitLogWindow",
    iconBase = "io/github/chris2011/netbeans/plugins/gitlogbeans/ui/git.png",
    persistenceType = TopComponent.PERSISTENCE_ALWAYS
)
@TopComponent.Registration(mode = "output", openAtStartup = false)
@ActionID(category = "Versioning", id = "io.github.chris2011.netbeans.plugins.gitlogbeans.ui.GitLogWindow")
@ActionReference(path = "Menu/Versioning", position = 110)
@TopComponent.OpenActionRegistration(displayName = "#CTL_GitLogWindowAction", preferredID = "GitLogWindow")
@Messages({
    "CTL_GitLogWindowAction=Git Log",
    "CTL_GitLogWindow=Git Log",
    "HINT_GitLogWindow=Git commit history browser",
    "# {0} - project or repository name",
    "CTL_GitLogWindowFor=Git log for {0}",
    "HINT_Refresh=Refresh git log",
    "LBL_SearchPlaceholder=Search commits (message, author, hash)…",
    "HINT_Search=Filter by message, author, or hash prefix  [Esc = clear]",
    "LBL_ShowReflog=Show Reflog",
    "HINT_ShowReflog=Also show stash and HEAD reflog entries",
    "MSG_NoRepositoryLoaded=No repository loaded",
    "# {0} - number of commits",
    "MSG_Commits={0} commits",
    "# {0} - visible commits",
    "# {1} - all commits",
    "MSG_CommitsFiltered={0} of {1} commits",
    "# {0} - number of commits",
    "# {1} - repository name",
    "MSG_CommitsInRepo={0} commits  |  {1}",
    "# {0} - project name",
    "MSG_Loading=Loading {0}…",
    "# {0} - project name",
    "MSG_NoGitRepository=No Git repository in {0}",
    "# {0} - error message",
    "MSG_Error=Error: {0}",
    "# {0} - action title",
    "MSG_ActionFailed={0} failed"
})
public final class GitLogWindow extends TopComponent implements PropertyChangeListener {

    private static final RequestProcessor RP = new RequestProcessor("GitLogBeans", 1, true);
    private static final Logger LOG = Logger.getLogger(GitLogWindow.class.getName());

    private final Timer searchDelay = new Timer(150, e -> onSearch());
    // Polls instead of watching .git: a Windows watch handle on refs/ can block git deleting folders.
    private final RequestProcessor.Task refCheck = RP.create(this::reloadIfRefsChanged);
    private final Timer refCheckTimer = new Timer(2000, e -> refCheck.schedule(0));

    private final LogCreator logCreator = new LogCreator();

    private Project currentProject;
    /** Full name of the ref selected in the branch tree, {@code null} for all branches. */
    private String branchFilter;
    private final AtomicLong loadGen = new AtomicLong(0);

    public GitLogWindow() {
        initComponents();
        setName(Bundle.CTL_GitLogWindow());
        setToolTipText(Bundle.HINT_GitLogWindow());
        // Not in the form: Matisse drops values that equal the defaults of the IDE's look and feel.
        toolBar.setFloatable(false);
        btnRefresh.setOpaque(false);
        btnRefresh.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        chkReflog.setOpaque(false);
        for (javax.swing.JSplitPane split : new javax.swing.JSplitPane[] {mainSplit, centerSplit}) {
            split.setBorder(null);
            split.setDividerSize(5);
        }
        toolBar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UIManager.getColor("Separator.foreground")));
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIManager.getColor("Separator.foreground")),
                BorderFactory.createEmptyBorder(2, 6, 2, 6)));
        txtSearch.putClientProperty("JTextField.placeholderText", Bundle.LBL_SearchPlaceholder());
        detailPanel.setLogCreator(logCreator);
        wireEvents();
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        toolBar = new javax.swing.JToolBar();
        btnRefresh = new javax.swing.JButton();
        jSeparator1 = new javax.swing.JToolBar.Separator();
        txtSearch = new javax.swing.JTextField();
        jSeparator2 = new javax.swing.JToolBar.Separator();
        chkReflog = new javax.swing.JCheckBox();
        mainSplit = new javax.swing.JSplitPane();
        branchPanel = new io.github.chris2011.netbeans.plugins.gitlogbeans.ui.branches.BranchTreePanel();
        centerSplit = new javax.swing.JSplitPane();
        tablePanel = new io.github.chris2011.netbeans.plugins.gitlogbeans.ui.table.CommitTablePanel();
        detailPanel = new io.github.chris2011.netbeans.plugins.gitlogbeans.ui.detail.CommitDetailPanel();
        statusBar = new javax.swing.JPanel();
        lblStatus = new javax.swing.JLabel();

        setLayout(new java.awt.BorderLayout());

        toolBar.setRollover(true);

        btnRefresh.setFont(new java.awt.Font("SansSerif", 0, 15)); // NOI18N
        btnRefresh.setText("↺");
        btnRefresh.setToolTipText(Bundle.HINT_Refresh());
        btnRefresh.setBorderPainted(false);
        btnRefresh.setFocusPainted(false);
        toolBar.add(btnRefresh);
        toolBar.add(jSeparator1);

        txtSearch.setColumns(22);
        txtSearch.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        txtSearch.setToolTipText(Bundle.HINT_Search());
        txtSearch.setMaximumSize(new java.awt.Dimension(320, 28));
        toolBar.add(txtSearch);
        toolBar.add(jSeparator2);

        chkReflog.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        chkReflog.setText(Bundle.LBL_ShowReflog());
        chkReflog.setToolTipText(Bundle.HINT_ShowReflog());
        chkReflog.setFocusPainted(false);
        toolBar.add(chkReflog);

        add(toolBar, java.awt.BorderLayout.PAGE_START);

        branchPanel.setMinimumSize(new java.awt.Dimension(150, 0));
        branchPanel.setPreferredSize(new java.awt.Dimension(200, 0));
        mainSplit.setLeftComponent(branchPanel);

        centerSplit.setResizeWeight(0.7);
        centerSplit.setLeftComponent(tablePanel);

        detailPanel.setMinimumSize(new java.awt.Dimension(220, 0));
        detailPanel.setPreferredSize(new java.awt.Dimension(310, 0));
        centerSplit.setRightComponent(detailPanel);

        mainSplit.setRightComponent(centerSplit);

        add(mainSplit, java.awt.BorderLayout.CENTER);

        statusBar.setOpaque(false);
        statusBar.setLayout(new java.awt.BorderLayout(6, 0));

        lblStatus.setFont(new java.awt.Font("SansSerif", 0, 11)); // NOI18N
        lblStatus.setText(Bundle.MSG_NoRepositoryLoaded());
        statusBar.add(lblStatus, java.awt.BorderLayout.CENTER);

        add(statusBar, java.awt.BorderLayout.PAGE_END);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private io.github.chris2011.netbeans.plugins.gitlogbeans.ui.branches.BranchTreePanel branchPanel;
    private javax.swing.JButton btnRefresh;
    private javax.swing.JSplitPane centerSplit;
    private javax.swing.JCheckBox chkReflog;
    private io.github.chris2011.netbeans.plugins.gitlogbeans.ui.detail.CommitDetailPanel detailPanel;
    private javax.swing.JToolBar.Separator jSeparator1;
    private javax.swing.JToolBar.Separator jSeparator2;
    private javax.swing.JLabel lblStatus;
    private javax.swing.JSplitPane mainSplit;
    private javax.swing.JPanel statusBar;
    private io.github.chris2011.netbeans.plugins.gitlogbeans.ui.table.CommitTablePanel tablePanel;
    private javax.swing.JToolBar toolBar;
    private javax.swing.JTextField txtSearch;
    // End of variables declaration//GEN-END:variables

    /** Tab title, e.g. "Git log for myproject". */
    private void setTitle(String project) {
        setDisplayName(Bundle.CTL_GitLogWindowFor(project));
    }

    private void wireEvents() {
        searchDelay.setRepeats(false);
        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                searchDelay.restart();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                searchDelay.restart();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        });
        txtSearch.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ESCAPE) {
                    txtSearch.setText("");
                }
            }
        });
        tablePanel.setOnCommitSelected(detailPanel::showCommit);
        tablePanel.setSearchTextSetter(txtSearch::setText);
        branchPanel.setSelectionListener(this::onBranchSelected);
        GitUserActions git = new GitUserActions(logCreator, this::runGitAction);
        GitActionMenus gitMenus = new GitActionMenus(logCreator, git);
        tablePanel.setMenuContributor(gitMenus::addCommitItems);
        branchPanel.setMenuContributor(gitMenus::addRefItems);
        btnRefresh.addActionListener(e -> loadForProject(currentProject));
        chkReflog.addActionListener(e -> loadForProject(currentProject));
    }

    private void onSearch() {
        tablePanel.applyFilter(txtSearch.getText().trim());
        lblStatus.setText(tablePanel.getVisibleRowCount() == tablePanel.getTotalRowCount()
            ? Bundle.MSG_Commits(commitCount())
            : Bundle.MSG_CommitsFiltered(tablePanel.getVisibleRowCount(), commitCount()));
    }

    private String commitCount() {
        int total = tablePanel.getTotalRowCount();
        return total + (total >= LogCreator.MAX_COMMITS ? "+" : "");
    }

    /**
     * Shows only the history of {@code ref}, with a graph built for it alone (hiding rows would cut
     * the lanes); {@code null} shows all branches again.
     */
    private void onBranchSelected(Ref ref) {
        String name = ref == null ? null : ref.getName();
        if (Objects.equals(name, branchFilter)) return; // the tree reselects after each refresh
        branchFilter = name;
        load(currentProject, true);
    }

    private void reloadIfRefsChanged() {
        if (logCreator.refsChanged()) {
            SwingUtilities.invokeLater(() -> load(currentProject, true));
        }
    }

    /**
     * Runs a repository-changing action on the loading thread, then refreshes
     * files and the log.
     */
    private void runGitAction(String title, Callable<String> action) {
        tablePanel.setLoading(true);
        RP.execute(() -> {
            String note = null;
            Throwable failure = null;
            try {
                note = action.call();
            } catch (Exception | LinkageError ex) {
                LOG.log(Level.INFO, title + " failed", ex);
                failure = ex;
            }
            Repository repo = logCreator.getRepository();
            if (repo != null && !repo.isBare()) {
                FileUtil.refreshFor(repo.getWorkTree()); // editors see new content
            }
            final String message = failure == null ? note
                : failure.getMessage() != null ? failure.getMessage() : failure.toString();
            final boolean failed = failure != null;
            SwingUtilities.invokeLater(() -> {
                load(currentProject, true);
                if (message != null) {
                    DialogDisplayer.getDefault().notify(new NotifyDescriptor(message,
                        failed ? Bundle.MSG_ActionFailed(title) : title, NotifyDescriptor.DEFAULT_OPTION,
                        failed ? NotifyDescriptor.ERROR_MESSAGE : NotifyDescriptor.WARNING_MESSAGE,
                        new Object[] {NotifyDescriptor.OK_OPTION}, NotifyDescriptor.OK_OPTION));
                }
            });
        });
    }

    private void loadForProject(Project project) {
        branchFilter = null;
        load(project, false);
    }

    /**
     * @param keepView refresh in place: keep rows, selection and filters
     * instead of clearing
     */
    private void load(Project project, boolean keepView) {
        if (project == null) {
            return;
        }
        final long gen = loadGen.incrementAndGet();
        final String name = project.getProjectDirectory().getName();
        final File dir = directoryOf(project);
        final boolean showReflog = chkReflog.isSelected();
        final String startRef = branchFilter;
        SwingUtilities.invokeLater(() -> {
            tablePanel.setLoading(true);
            btnRefresh.setEnabled(false);
            if (keepView) {
                return;
            }
            tablePanel.clear();
            branchPanel.setRefs(Collections.emptyList(), "");
            detailPanel.showEmpty();
            lblStatus.setText(Bundle.MSG_Loading(name));
            setTitle(name);
        });
        RP.execute(() -> {
            if (loadGen.get() != gen) {
                return;
            }
            try {
                ColoredCommitList list = logCreator.loadCommits(dir, showReflog, startRef);
                if (loadGen.get() != gen) {
                    return;
                }
                if (logCreator.getRepository() == null) {
                    onEdt(gen, () -> {
                        tablePanel.setLoading(false);
                        btnRefresh.setEnabled(true);
                        setTitle(name);
                        lblStatus.setText(Bundle.MSG_NoGitRepository(name));
                    });
                    return;
                }
                List<Ref> refs = logCreator.getAllRefs();
                String branch = logCreator.getCurrentBranch();
                String repo = logCreator.getRepoName();
                onEdt(gen, () -> {
                    boolean selectionKept = tablePanel.setCommitList(list);
                    branchPanel.setRefs(refs, branch);
                    if (!keepView || !selectionKept) {
                        detailPanel.showEmpty();
                    }
                    setTitle(repo);
                    lblStatus.setText(Bundle.MSG_CommitsInRepo(commitCount(), repo));
                    tablePanel.setLoading(false);
                    btnRefresh.setEnabled(true);
                    tablePanel.fitColumns(keepView);
                    if (!txtSearch.getText().trim().isEmpty()) {
                        onSearch(); // keeps the "x of y" status of an active filter
                    }
                });
            } catch (Exception | LinkageError ex) {
                LOG.log(Level.WARNING, "Cannot load git log for " + dir, ex);
                onEdt(gen, () -> {
                    lblStatus.setText(Bundle.MSG_Error(ex.getMessage()));
                    tablePanel.setLoading(false);
                    btnRefresh.setEnabled(true);
                });
            }
        });
    }

    private void onEdt(long gen, Runnable r) {
        SwingUtilities.invokeLater(() -> {
            if (loadGen.get() == gen) {
                r.run();
            }
        });
    }

    @Override
    public void componentOpened() {
        TopComponent.getRegistry().addPropertyChangeListener(this);
        WindowManager.getDefault().invokeWhenUIReady(this::syncWithSelection);
    }

    @Override
    public void componentClosed() {
        TopComponent.getRegistry().removePropertyChangeListener(this);
        refCheckTimer.stop();
        currentProject = null;
        loadGen.incrementAndGet();
        RP.execute(logCreator::close); // same thread as loading, so never closes mid-load
    }

    /**
     * Hidden while a project was selected: catch up now.
     */
    @Override
    protected void componentShowing() {
        syncWithSelection();
        refCheck.schedule(0);
        refCheckTimer.start();
    }

    @Override
    protected void componentHidden() {
        refCheckTimer.stop();
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        String prop = evt.getPropertyName();
        if ((TopComponent.Registry.PROP_ACTIVATED.equals(prop)
            || TopComponent.Registry.PROP_CURRENT_NODES.equals(prop)) && isShowing()) {
            syncWithSelection();
        }
    }

    private void syncWithSelection() {
        Project p = ProjectResolver.resolve();
        if (p == null && currentProject == null) {
            p = ProjectResolver.resolveDefault();
        }
        if (p == null) {
            return;
        }
        if (currentProject != null && ProjectResolver.sameDirectory(p, currentProject)) {
            return;
        }
        boolean sameRepository = currentProject != null && logCreator.isLoaded(directoryOf(p));
        currentProject = p;
        if (!sameRepository) {
            loadForProject(p);
        }
    }

    private static File directoryOf(Project project) {
        return new File(project.getProjectDirectory().getPath());
    }

    void writeProperties(Properties p) {
        p.setProperty("version", "1.0");
    }

    void readProperties(Properties p) {
    }

}
