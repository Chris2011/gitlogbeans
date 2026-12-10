package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.table;

import io.github.chris2011.netbeans.plugins.gitlogbeans.git.ColoredCommitList;
import io.github.chris2011.netbeans.plugins.gitlogbeans.git.ColoredLane;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.swing.table.AbstractTableModel;
import org.eclipse.jgit.revplot.PlotCommit;

/**
 * JTable model backed by a {@link ColoredCommitList}.
 *
 * <pre>
 * Col 0  GRAPH   — PlotCommit (rendered by GraphCellRenderer)
 * Col 1  HASH    — 8-char abbreviated SHA
 * Col 2  DATE    — commit timestamp
 * Col 3  AUTHOR  — author name
 * Col 4  MESSAGE — PlotCommit (rendered by MessageCellRenderer with branch badges)
 * </pre>
 */
public final class CommitGraphTableModel extends AbstractTableModel {

    public static final int COL_GRAPH   = 0;
    public static final int COL_HASH    = 1;
    public static final int COL_DATE    = 2;
    public static final int COL_AUTHOR  = 3;
    public static final int COL_MESSAGE = 4;

    private static final String[] HEADERS = { "", "Hash", "Date", "Author", "Message" };
    private static final SimpleDateFormat DATE_FMT = new SimpleDateFormat("yyyy-MM-dd HH:mm");

    private final List<PlotCommit<ColoredLane>> rows = new ArrayList<>();

    public void setCommitList(ColoredCommitList list) {
        rows.clear();
        if (list != null) {
            for (int i = 0; i < list.size(); i++) rows.add(list.get(i));
        }
        fireTableDataChanged();
    }

    public void clear() {
        rows.clear();
        fireTableDataChanged();
    }

    public PlotCommit<ColoredLane> getCommitAt(int modelRow) {
        return (modelRow >= 0 && modelRow < rows.size()) ? rows.get(modelRow) : null;
    }

    @Override public int getRowCount()    { return rows.size(); }
    @Override public int getColumnCount() { return HEADERS.length; }
    @Override public String getColumnName(int col) { return HEADERS[col]; }
    @Override public boolean isCellEditable(int r, int c) { return false; }

    @Override
    public Class<?> getColumnClass(int col) {
        return col == COL_GRAPH ? PlotCommit.class : String.class;
    }

    @Override
    public Object getValueAt(int row, int col) {
        PlotCommit<ColoredLane> c = getCommitAt(row);
        if (c == null) return col == COL_GRAPH ? null : "";
        switch (col) {
            case COL_GRAPH:   return c;
            case COL_HASH:    return c.getName().substring(0, 8);
            case COL_DATE:    return DATE_FMT.format(new Date((long) c.getCommitTime() * 1000));
            case COL_AUTHOR:  return c.getAuthorIdent().getName();
            case COL_MESSAGE: return c;
            default:          return "";
        }
    }
}
