import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * HandbookDialog shows the handbook introduction and link, then opens it in the
 * browser. Students can also choose an older session (they must follow the
 * handbook of their own intake year). Admin can add / edit / delete handbooks.
 */
public class HandbookDialog extends JDialog {
    private HandbookManager manager;
    private boolean adminMode;
    private Runnable onChange;          // tells the main screen to refresh its handbook card

    private JComboBox<String> sessionBox = new JComboBox<String>();
    private JLabel titleLabel = new JLabel();
    private JTextArea descriptionArea = new JTextArea(5, 40);
    private JTextField linkField = new JTextField();
    private JButton downloadButton = RoomFinderPanel.createButton("Download PDF", false);

    public HandbookDialog(JComponent parent, HandbookManager manager, boolean adminMode, Runnable onChange) {
        super(javax.swing.SwingUtilities.getWindowAncestor(parent), "Student Handbook / Buku Panduan Pelajar",
                ModalityType.APPLICATION_MODAL);
        this.manager = manager;
        this.adminMode = adminMode;
        this.onChange = onChange;

        JPanel content = new JPanel(new BorderLayout(10, 10));
        content.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        content.setBackground(Color.WHITE);

        // ---- top: session chooser
        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        top.add(new JLabel("Session / Sesi:"), BorderLayout.WEST);
        top.add(sessionBox, BorderLayout.CENTER);
        sessionBox.addActionListener(e -> showSelected());
        content.add(top, BorderLayout.NORTH);

        // ---- middle: title, introduction, link
        JPanel middle = new JPanel(new BorderLayout(0, 8));
        middle.setOpaque(false);
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        titleLabel.setForeground(MapPanel.TEAL);
        middle.add(titleLabel, BorderLayout.NORTH);
        descriptionArea.setFont(new Font("SansSerif", Font.PLAIN, 13));
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        descriptionArea.setEditable(false);
        middle.add(new JScrollPane(descriptionArea), BorderLayout.CENTER);
        linkField.setEditable(false);
        linkField.setFont(new Font("Monospaced", Font.PLAIN, 12));
        middle.add(linkField, BorderLayout.SOUTH);
        content.add(middle, BorderLayout.CENTER);

        // ---- bottom: buttons
        JPanel buttons = new JPanel(new GridLayout(adminMode ? 2 : 1, 4, 6, 6));
        buttons.setOpaque(false);
        JButton openButton = RoomFinderPanel.createButton("Open Handbook", true);
        downloadButton.addActionListener(e -> downloadSelected());
        JButton copyButton = RoomFinderPanel.createButton("Copy Link", false);
        JButton closeButton = RoomFinderPanel.createButton("Close", false);
        openButton.addActionListener(e -> openSelected());
        copyButton.addActionListener(e -> copyLink());
        closeButton.addActionListener(e -> dispose());
        buttons.add(openButton);
        buttons.add(downloadButton);
        buttons.add(copyButton);
        buttons.add(closeButton);
        if (adminMode) {
            JButton addButton = RoomFinderPanel.createButton("Add Handbook", false);
            JButton editButton = RoomFinderPanel.createButton("Edit", false);
            JButton deleteButton = RoomFinderPanel.createButton("Delete", false);
            addButton.addActionListener(e -> addHandbook());
            editButton.addActionListener(e -> editHandbook());
            deleteButton.addActionListener(e -> deleteHandbook());
            buttons.add(addButton);
            buttons.add(editButton);
            buttons.add(deleteButton);
            buttons.add(new JLabel(""));
        }
        content.add(buttons, BorderLayout.SOUTH);

        setContentPane(content);
        refreshSessions(0);
        setSize(640, adminMode ? 400 : 360);
        setLocationRelativeTo(parent);
    }

    private void refreshSessions(int selectIndex) {
        sessionBox.removeAllItems();
        for (int i = 0; i < manager.getCount(); i++) {
            String label = manager.get(i).getSession() + (i == 0 ? "  (latest)" : "");
            sessionBox.addItem(label);
        }
        if (manager.getCount() > 0) {
            sessionBox.setSelectedIndex(Math.min(selectIndex, manager.getCount() - 1));
        }
        showSelected();
    }

    private HandbookEntry selected() {
        int index = sessionBox.getSelectedIndex();
        return (index >= 0 && index < manager.getCount()) ? manager.get(index) : null;
    }

    private void showSelected() {
        HandbookEntry h = selected();
        if (h == null) {
            titleLabel.setText("No handbook added yet");
            descriptionArea.setText("");
            linkField.setText("");
            downloadButton.setEnabled(false);
            return;
        }
        titleLabel.setText(h.getTitle());
        descriptionArea.setText(h.getDescription());
        descriptionArea.setCaretPosition(0);
        linkField.setText(h.getLink());
        downloadButton.setEnabled(h.hasDownload());
    }

    private void openSelected() {
        HandbookEntry h = selected();
        if (h == null) {
            return;
        }
        try {
            HandbookManager.open(h);
            dispose();
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, e.getMessage() + "\nPlease copy the link into your browser.",
                    "Cannot open link", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void downloadSelected() {
        HandbookEntry h = selected();
        if (h == null) {
            return;
        }
        try {
            HandbookManager.download(h);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Cannot download", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void copyLink() {
        HandbookEntry h = selected();
        if (h == null) {
            return;
        }
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(h.getLink()), null);
        JOptionPane.showMessageDialog(this, "Link copied.");
    }

    // ---------------------------------------------------------------- admin

    /** Form for adding/editing; returns null if Cancel is pressed. */
    private HandbookEntry showForm(HandbookEntry existing) {
        JTextField session = new JTextField(existing == null ? "" : existing.getSession());
        JTextField title = new JTextField(existing == null ? "" : existing.getTitle());
        JTextField link = new JTextField(existing == null ? "https://" : existing.getLink());
        JTextField download = new JTextField(existing == null ? "" : existing.getDownloadLink());
        JTextArea description = new JTextArea(existing == null ? "" : existing.getDescription(), 4, 30);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        JPanel form = new JPanel(new GridLayout(0, 1, 4, 4));
        form.add(new JLabel("Session (e.g. 2027/2028):"));
        form.add(session);
        form.add(new JLabel("Title:"));
        form.add(title);
        form.add(new JLabel("Page link to read online (https://...):"));
        form.add(link);
        form.add(new JLabel("Direct PDF download link (optional):"));
        form.add(download);
        form.add(new JLabel("Introduction shown to students:"));
        form.add(new JScrollPane(description));
        int answer = JOptionPane.showConfirmDialog(this, form,
                existing == null ? "Add Handbook" : "Edit Handbook", JOptionPane.OK_CANCEL_OPTION);
        if (answer != JOptionPane.OK_OPTION) {
            return null;
        }
        return new HandbookEntry(session.getText().trim(), title.getText().trim(), link.getText().trim(),
                download.getText().trim(), description.getText().trim().replace('\n', ' '));
    }

    private void addHandbook() {
        HandbookEntry h = showForm(null);
        if (h == null) {
            return;
        }
        try {
            manager.add(h);
            refreshSessions(0);
            onChange.run();
        } catch (InvalidInputException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Invalid input", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void editHandbook() {
        HandbookEntry old = selected();
        if (old == null) {
            return;
        }
        HandbookEntry h = showForm(old);
        if (h == null) {
            return;
        }
        try {
            manager.update(old.getSession(), h);
            refreshSessions(0);
            onChange.run();
        } catch (InvalidInputException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Invalid input", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteHandbook() {
        HandbookEntry h = selected();
        if (h == null) {
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this, "Delete the " + h.getSession() + " handbook?",
                "Confirm delete", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            manager.delete(h.getSession());
            refreshSessions(0);
            onChange.run();
        } catch (InvalidInputException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Invalid input", JOptionPane.ERROR_MESSAGE);
        }
    }
}
