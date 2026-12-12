package io.github.chris2011.netbeans.plugins.gitlogbeans.e2e;

import static org.junit.Assert.fail;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.MenuElement;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;

/** Drives Swing like a user: real events, real popups, real dialogs. */
final class Ui {

    private static final long TIMEOUT_MS = 15_000;

    private Ui() {}

    static <T> T edt(Callable<T> call) throws Exception {
        FutureTask<T> task = new FutureTask<>(call);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    static void waitFor(String what, Callable<Boolean> condition) throws Exception {
        long end = System.currentTimeMillis() + TIMEOUT_MS;
        while (!edt(condition)) {
            if (System.currentTimeMillis() > end) fail("Timed out waiting for: " + what);
            Thread.sleep(25);
        }
    }

    static <T> T find(Container root, Class<T> type) {
        for (Component c : root.getComponents()) {
            if (type.isInstance(c)) return type.cast(c);
            T nested = c instanceof Container ? find((Container) c, type) : null;
            if (nested != null) return nested;
        }
        return null;
    }

    static void press(Component c, int keyCode) throws Exception {
        edt(() -> {
            c.dispatchEvent(new KeyEvent(c, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, keyCode,
                    KeyEvent.CHAR_UNDEFINED));
            return null;
        });
    }

    static void doubleClick(Component c, Rectangle cell) throws Exception {
        edt(() -> {
            c.dispatchEvent(mouse(c, MouseEvent.MOUSE_CLICKED, cell, 2, MouseEvent.BUTTON1));
            return null;
        });
    }

    /** Right-clicks {@code cell}; the popup is then open until {@link #choose} or {@link #closePopup}. */
    static void rightClick(Component c, Rectangle cell) throws Exception {
        edt(() -> { // the popup trigger comes with the release, as on Windows
            c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                    InputEvent.BUTTON3_DOWN_MASK, (int) cell.getCenterX(), (int) cell.getCenterY(), 1, false,
                    MouseEvent.BUTTON3));
            c.dispatchEvent(mouse(c, MouseEvent.MOUSE_RELEASED, cell, 1, MouseEvent.BUTTON3));
            return null;
        });
    }

    private static MouseEvent mouse(Component c, int id, Rectangle cell, int clicks, int button) {
        return new MouseEvent(c, id, System.currentTimeMillis(), 0, (int) cell.getCenterX(),
                (int) cell.getCenterY(), clicks, button == MouseEvent.BUTTON3, button);
    }

    /** The open popup's item with that label prefix (also in submenus), or {@code null}. */
    static JMenuItem menuItem(String prefix) throws Exception {
        return edt(() -> {
            MenuElement[] path = MenuSelectionManager.defaultManager().getSelectedPath();
            return path.length == 0 ? null : menuItem(((JPopupMenu) path[0]).getComponents(), prefix);
        });
    }

    private static JMenuItem menuItem(Component[] items, String prefix) {
        for (Component c : items) {
            if (!(c instanceof JMenuItem)) continue;
            if (((JMenuItem) c).getText().startsWith(prefix)) return (JMenuItem) c;
            JMenuItem nested = c instanceof JMenu ? menuItem(((JMenu) c).getMenuComponents(), prefix) : null;
            if (nested != null) return nested;
        }
        return null;
    }

    static void closePopup() throws Exception {
        edt(() -> {
            MenuSelectionManager.defaultManager().clearSelectedPath();
            return null;
        });
    }

    /** Clicks an item of the open popup without waiting, as it may open a modal dialog. */
    static void choose(String prefix) throws Exception {
        JMenuItem item = menuItem(prefix);
        if (item == null || !item.isEnabled()) fail("No enabled menu item '" + prefix + "'");
        closePopup();
        SwingUtilities.invokeLater(item::doClick);
    }

    static JDialog dialog(String title) throws Exception {
        JDialog[] found = new JDialog[1];
        waitFor("dialog '" + title + "'", () -> {
            for (Window w : Window.getWindows()) {
                if (w instanceof JDialog && w.isShowing() && title.equals(((JDialog) w).getTitle())) {
                    found[0] = (JDialog) w;
                }
            }
            return found[0] != null;
        });
        return found[0];
    }

    static JButton button(JDialog dialog, String... labels) {
        return button(dialog.getRootPane(), Arrays.asList(labels));
    }

    private static JButton button(Container root, List<String> labels) {
        for (Component c : root.getComponents()) {
            if (c instanceof JButton && labels.contains(((JButton) c).getText())) return (JButton) c;
            JButton nested = c instanceof Container ? button((Container) c, labels) : null;
            if (nested != null) return nested;
        }
        return null;
    }

    /** Presses OK or Yes. */
    static void accept(JDialog dialog) throws Exception {
        SwingUtilities.invokeLater(() -> button(dialog, "OK", "Yes", "Ja").doClick());
        waitFor("dialog to close", () -> !dialog.isShowing());
    }
}
