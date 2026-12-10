package io.github.chris2011.netbeans.plugins.gitlogbeans.ui;

import java.awt.GridLayout;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotificationLineSupport;
import org.openide.util.NbBundle.Messages;

/** NetBeans dialog that asks for the name of a new branch or tag; OK needs a valid, unused name. */
@Messages({
    "# {0} - branch, tag or commit",
    "LBL_From=From: {0}",
    "# {0} - entered name",
    "MSG_InvalidName={0} is not a valid name",
    "# {0} - entered name",
    "MSG_NameExists={0} already exists"
})
final class NameDialog {

    private final JPanel panel = new JPanel(new GridLayout(0, 1, 0, 4));
    private final JTextField name = new JTextField(32);
    private final String refPrefix;
    private final List<Ref> refs;
    private final DialogDescriptor dialog;
    private final NotificationLineSupport notes;
    private JCheckBox nameNeeded;

    /** @param refPrefix of the new ref, {@code refs/heads/} or {@code refs/tags/} */
    NameDialog(String title, String source, String refPrefix, List<Ref> refs) {
        this.refPrefix = refPrefix;
        this.refs = refs;
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 4, 12));
        panel.add(new JLabel(Bundle.LBL_From(source)));
        dialog = new DialogDescriptor(panel, title);
        notes = dialog.createNotificationLineSupport();
        name.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e)  { validate(); }
            @Override public void removeUpdate(DocumentEvent e)  { validate(); }
            @Override public void changedUpdate(DocumentEvent e) {}
        });
    }

    JTextField addField(String label) {
        return addField(label, new JTextField(32));
    }

    NameDialog addName(String label) {
        addField(label, name);
        return this;
    }

    private JTextField addField(String label, JTextField field) {
        JLabel caption = new JLabel(label);
        caption.setLabelFor(field);
        panel.add(caption);
        panel.add(field);
        return field;
    }

    JCheckBox addCheckBox(String label, boolean selected) {
        JCheckBox box = new JCheckBox(label, selected);
        panel.add(box);
        return box;
    }

    /** Asks for the name only while {@code box} is checked. */
    void requireNameOnlyIf(JCheckBox box) {
        nameNeeded = box;
        box.addActionListener(e -> validate());
    }

    /** @return true if confirmed */
    boolean show() {
        validate();
        return DialogDisplayer.getDefault().notify(dialog) == DialogDescriptor.OK_OPTION && isValid();
    }

    String name() {
        return name.getText().trim();
    }

    private boolean isValid() {
        return !needsName() || !name().isEmpty() && error() == null;
    }

    private boolean needsName() {
        return nameNeeded == null || nameNeeded.isSelected();
    }

    private void validate() {
        name.setEnabled(needsName());
        dialog.setValid(isValid());
        String error = needsName() && !name().isEmpty() ? error() : null;
        if (error == null) notes.clearMessages();
        else notes.setErrorMessage(error);
    }

    private String error() {
        String ref = refPrefix + name();
        if (!Repository.isValidRefName(ref)) return Bundle.MSG_InvalidName(name());
        return refs.stream().anyMatch(r -> r.getName().equals(ref)) ? Bundle.MSG_NameExists(name()) : null;
    }
}
