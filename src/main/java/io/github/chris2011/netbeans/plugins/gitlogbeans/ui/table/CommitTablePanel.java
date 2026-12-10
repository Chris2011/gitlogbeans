package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.table;

import io.github.chris2011.netbeans.plugins.gitlogbeans.git.ColoredCommitList;
import io.github.chris2011.netbeans.plugins.gitlogbeans.git.ColoredLane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.OverlayLayout;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.table.TableColumn;
import javax.swing.table.TableRowSorter;
import org.eclipse.jgit.revplot.PlotCommit;

/**
 * Self-contained panel wrapping the commit graph JTable.
 * Handles column setup, row sorting, live filtering and context menu.
 */
public final class CommitTablePanel extends JPanel {

    private final CommitGraphTableModel tableModel = new CommitGraphTableModel();
    private final TableRowSorter<CommitGraphTableModel> rowSorter = new TableRowSorter<>(tableModel);
    final JTable table = new JTable(tableModel);
    private final JScrollPane scrollPane;
    private final LoadingSpinner spinner = new LoadingSpinner();

    private Consumer<PlotCommit<ColoredLane>> selectionListener;
    private Consumer<String>                  searchTextSetter;
    private BiConsumer<JPopupMenu, PlotCommit<ColoredLane>> menuContributor;
    private String                            query = "";
    private final GraphCellRenderer           graphRenderer = new GraphCellRenderer();
    private boolean                           restoringSelection;

    public CommitTablePanel() {
        super(new BorderLayout());
        configureTable();
        scrollPane = new JScrollPane(table);
        scrollPane.setBorder(null);
        scrollPane.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { adjustMessageColumn(); }
        });
        // Spinner centred over the table while loading; the table stays visible underneath.
        JPanel stack = new JPanel() {
            @Override public boolean isOptimizedDrawingEnabled() { return false; } // children overlap
        };
        stack.setLayout(new OverlayLayout(stack));
        spinner.setAlignmentX(0.5f);
        spinner.setAlignmentY(0.5f);
        spinner.setVisible(false);
        scrollPane.setAlignmentX(0.5f);
        scrollPane.setAlignmentY(0.5f);
        stack.add(spinner);
        stack.add(scrollPane);
        add(stack);
    }

    // ---- Public API ---------------------------------------------------------

    public void setOnCommitSelected(Consumer<PlotCommit<ColoredLane>> listener) {
        this.selectionListener = listener;
    }

    /** Adds more items (the git actions) to the context menu of a commit. */
    public void setMenuContributor(BiConsumer<JPopupMenu, PlotCommit<ColoredLane>> contributor) {
        this.menuContributor = contributor;
    }

    /** Called back by context menu "Filter by author" to update the search field. */
    public void setSearchTextSetter(Consumer<String> setter) {
        this.searchTextSetter = setter;
    }

    /**
     * Replaces the commits and keeps the selected commit selected.
     * @return false if the selected commit no longer exists
     */
    public boolean setCommitList(ColoredCommitList list) {
        int row = table.getSelectedRow();
        PlotCommit<ColoredLane> selected =
                row < 0 ? null : tableModel.getCommitAt(table.convertRowIndexToModel(row));
        tableModel.setCommitList(list);
        if (selected == null) return true;
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            if (!selected.equals(tableModel.getCommitAt(i))) continue;
            int view = table.convertRowIndexToView(i);
            if (view < 0) return false;
            restoringSelection = true;
            table.setRowSelectionInterval(view, view);
            restoringSelection = false;
            return true;
        }
        return false;
    }

    public void setLoading(boolean loading) { spinner.setVisible(loading); }

    public void clear()                               { tableModel.clear(); }
    public int  getTotalRowCount()                    { return tableModel.getRowCount(); }
    public int  getVisibleRowCount()                  { return table.getRowCount(); }

    public JScrollPane getScrollPane() { return scrollPane; }

    public void applyFilter(String text) {
        query = text.toLowerCase();
        refilter();
    }

    private void refilter() {
        final String q = query;
        // Search hides rows, so lanes would be cut: show only the commit dots meanwhile.
        graphRenderer.setLinesVisible(q.isEmpty());
        table.repaint();
        if (q.isEmpty()) { rowSorter.setRowFilter(null); return; }
        rowSorter.setRowFilter(new RowFilter<CommitGraphTableModel, Integer>() {
            @Override
            public boolean include(Entry<? extends CommitGraphTableModel, ? extends Integer> e) {
                PlotCommit<ColoredLane> c = e.getModel().getCommitAt(e.getIdentifier());
                return c != null && matches(c, q);
            }
        });
    }

    private static boolean matches(PlotCommit<ColoredLane> c, String q) {
        if (c.getShortMessage().toLowerCase().contains(q))               return true;
        if (c.getAuthorIdent().getName().toLowerCase().contains(q))       return true;
        if (c.getAuthorIdent().getEmailAddress().toLowerCase().contains(q)) return true;
        if (c.getName().startsWith(q))                                   return true;
        for (int i = 0; i < c.getRefCount(); i++)
            if (c.getRef(i).getName().toLowerCase().contains(q))         return true;
        return false;
    }

    /** @param onlyGrow keep a wider column, so a refresh does not undo a manual resize */
    public void fitColumns(boolean onlyGrow) {
        if (tableModel.getRowCount() == 0) return;
        int maxPos = 0;
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            PlotCommit<ColoredLane> c = tableModel.getCommitAt(i);
            if (c != null && c.getLane() != null)
                maxPos = Math.max(maxPos, c.getLane().getPosition());
        }
        int width = Math.min(GraphCellRenderer.widthForLanePos(maxPos), 400);
        TableColumn graph = column(CommitGraphTableModel.COL_GRAPH);
        graph.setPreferredWidth(onlyGrow ? Math.max(width, graph.getWidth()) : width);
        adjustMessageColumn();
    }

    // ---- Private setup ------------------------------------------------------

    private void configureTable() {
        table.setRowSorter(rowSorter);
        // Row order is the graph topology: sorting would scramble the lanes.
        for (int i = 0; i < tableModel.getColumnCount(); i++) rowSorter.setSortable(i, false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(24);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.getTableHeader().setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        table.getTableHeader().setReorderingAllowed(false);

        setCol(CommitGraphTableModel.COL_GRAPH,   graphRenderer,                             30,  90, 0);
        setCol(CommitGraphTableModel.COL_HASH,    new MonoColorRenderer(new Color(0x888888)), 60,  75, 90);
        setCol(CommitGraphTableModel.COL_DATE,    new MonoColorRenderer(new Color(0x555555)), 100, 128, 148);
        setCol(CommitGraphTableModel.COL_AUTHOR,  new MonoColorRenderer(new Color(0x1565C0)), 80, 140, 200);
        setCol(CommitGraphTableModel.COL_MESSAGE, new MessageCellRenderer(),                 120, 300, 0);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || restoringSelection) return;
            int row = table.getSelectedRow();
            if (row >= 0 && selectionListener != null)
                selectionListener.accept(tableModel.getCommitAt(table.convertRowIndexToModel(row)));
        });

        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseReleased(MouseEvent e) { maybePopup(e); }
            @Override public void mousePressed(MouseEvent e)  { maybePopup(e); }
        });
    }

    private void setCol(int idx, javax.swing.table.TableCellRenderer r, int min, int pref, int max) {
        TableColumn col = column(idx);
        col.setCellRenderer(r);
        col.setMinWidth(min);
        col.setPreferredWidth(pref);
        if (max > 0) col.setMaxWidth(max);
    }

    private TableColumn column(int idx) {
        return table.getColumnModel().getColumn(idx);
    }

    private void adjustMessageColumn() {
        int viewportW = scrollPane.getViewport().getWidth();
        if (viewportW <= 0) return;
        int used = 0;
        for (int i = 0; i < CommitGraphTableModel.COL_MESSAGE; i++)
            used += column(i).getPreferredWidth(); // getWidth() is stale until the next layout
        column(CommitGraphTableModel.COL_MESSAGE).setPreferredWidth(Math.max(120, viewportW - used));
    }

    private void maybePopup(MouseEvent e) {
        if (!e.isPopupTrigger()) return;
        int row = table.rowAtPoint(e.getPoint());
        if (row < 0) return;
        table.setRowSelectionInterval(row, row);
        PlotCommit<ColoredLane> commit = tableModel.getCommitAt(table.convertRowIndexToModel(row));
        if (commit == null) return;
        buildContextMenu(commit).show(table, e.getX(), e.getY());
    }

    private JPopupMenu buildContextMenu(PlotCommit<ColoredLane> commit) {
        JPopupMenu menu = new JPopupMenu();
        addItem(menu, "Copy Full Hash",                            () -> clip(commit.getName()));
        addItem(menu, "Copy Short Hash  (" + commit.getName().substring(0, 8) + ")",
                                                                   () -> clip(commit.getName().substring(0, 8)));
        addItem(menu, "Copy Commit Message",                       () -> clip(commit.getFullMessage()));
        menu.addSeparator();
        addItem(menu, "Filter by Author: " + commit.getAuthorIdent().getName(),
                () -> { if (searchTextSetter != null) searchTextSetter.accept(commit.getAuthorIdent().getName()); });
        if (commit.getRefCount() > 0) {
            menu.addSeparator();
            for (int i = 0; i < commit.getRefCount(); i++) {
                String ref = commit.getRef(i).getName();
                addItem(menu, "Copy ref: " + ref, () -> clip(ref));
            }
        }
        if (menuContributor != null) menuContributor.accept(menu, commit);
        return menu;
    }

    private static void addItem(JPopupMenu menu, String label, Runnable action) {
        JMenuItem item = new JMenuItem(label);
        item.addActionListener(e -> action.run());
        menu.add(item);
    }

    private static void clip(String text) {
        Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new StringSelection(text), null);
    }
}
