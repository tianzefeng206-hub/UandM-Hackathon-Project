import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

/**
 * HandbookPanel: lists the FSKTM undergraduate handbooks (newest first). The student
 * reads the introduction, then opens the handbook page or downloads the PDF.
 * Admin adds, edits and deletes handbooks.
 */
public class HandbookPanel extends JPanel {
    private MainFrame frame;
    private AppData app;
    private User user;
    private JList<String> sessionList = new JList<String>();
    private JLabel titleLabel = new JLabel();
    private JTextArea descArea = new JTextArea();
    private JTextField linkField = new JTextField();
    private JButton downloadButton = UITheme.button("Download PDF", false);

    public HandbookPanel(MainFrame frame, AppData app, User user) {
        this.frame = frame;
        this.app = app;
        this.user = user;
        setLayout(new BorderLayout(14, 14));
        setBackground(UITheme.CREAM);
        setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        add(UITheme.header("Student Handbook", "Official FSKTM undergraduate handbooks - always follow the one for YOUR intake year"),
                BorderLayout.NORTH);

        sessionList.setFont(new Font("SansSerif", Font.BOLD, 14));
        sessionList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        sessionList.addListSelectionListener(e -> showSelected());
        JScrollPane listScroll = new JScrollPane(sessionList);
        listScroll.setPreferredSize(new Dimension(220, 300));
        add(listScroll, BorderLayout.WEST);

        JPanel card = UITheme.card();
        card.setLayout(new BorderLayout(0, 10));
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 18));
        titleLabel.setForeground(UITheme.TEAL);
        card.add(titleLabel, BorderLayout.NORTH);
        descArea.setFont(new Font("SansSerif", Font.PLAIN, 14));
        descArea.setLineWrap(true);
        descArea.setWrapStyleWord(true);
        descArea.setEditable(false);
        descArea.setBorder(BorderFactory.createEmptyBorder(4, 2, 4, 2));
        card.add(new JScrollPane(descArea), BorderLayout.CENTER);
        linkField.setEditable(false);
        linkField.setFont(new Font("Monospaced", Font.PLAIN, 12));
        card.add(linkField, BorderLayout.SOUTH);
        add(card, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new GridLayout(user.isAdmin() ? 2 : 1, 4, 6, 6));
        buttons.setOpaque(false);
        JButton open = UITheme.button("Open Handbook", true);
        JButton copy = UITheme.button("Copy Link", false);
        JButton ask = UITheme.button("Ask AI about the handbook", false);
        open.addActionListener(e -> openSelected(false));
        downloadButton.addActionListener(e -> openSelected(true));
        copy.addActionListener(e -> copyLink());
        ask.addActionListener(e -> frame.askAI("Which handbook should I follow and what kind of information can I find in it?"));
        buttons.add(open);
        buttons.add(downloadButton);
        buttons.add(copy);
        buttons.add(ask);
        if (user.isAdmin()) {
            JButton add = UITheme.button("+ Add Handbook", false);
            JButton edit = UITheme.button("Edit", false);
            JButton del = UITheme.button("Delete", false);
            add.addActionListener(e -> addHandbook());
            edit.addActionListener(e -> editHandbook());
            del.addActionListener(e -> deleteHandbook());
            buttons.add(add);
            buttons.add(edit);
            buttons.add(del);
            buttons.add(new JLabel(""));
        }
        add(buttons, BorderLayout.SOUTH);
        refresh(0);
    }

    private void refresh(int select) {
        String[] rows = new String[app.handbooks.getCount()];
        for (int i = 0; i < rows.length; i++) {
            rows[i] = "  " + app.handbooks.get(i).getSession() + (i == 0 ? "   (latest)" : "");
        }
        sessionList.setListData(rows);
        if (rows.length > 0) {
            sessionList.setSelectedIndex(Math.min(select, rows.length - 1));
        }
        showSelected();
    }

    private HandbookEntry selected() {
        int i = sessionList.getSelectedIndex();
        return (i >= 0 && i < app.handbooks.getCount()) ? app.handbooks.get(i) : null;
    }

    private void showSelected() {
        HandbookEntry h = selected();
        titleLabel.setText(h == null ? "No handbook yet" : h.getTitle());
        descArea.setText(h == null ? "" : h.getDescription());
        descArea.setCaretPosition(0);
        linkField.setText(h == null ? "" : h.getLink());
        downloadButton.setEnabled(h != null && h.hasDownload());
    }

    private void openSelected(boolean download) {
        HandbookEntry h = selected();
        if (h == null) {
            return;
        }
        try {
            if (download) {
                HandbookManager.download(h);
            } else {
                HandbookManager.open(h);
            }
        } catch (IOException e) {
            UITheme.error(this, e.getMessage() + "\nPlease copy the link into your browser.");
        }
    }

    private void copyLink() {
        HandbookEntry h = selected();
        if (h != null) {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(h.getLink()), null);
            UITheme.info(this, "Link copied.");
        }
    }

    // ------------------------------------------------------------------ admin

    private HandbookEntry form(HandbookEntry existing) {
        JTextField session = new JTextField(existing == null ? "" : existing.getSession());
        JTextField title = new JTextField(existing == null ? "" : existing.getTitle());
        JTextField link = new JTextField(existing == null ? "https://" : existing.getLink());
        JTextField download = new JTextField(existing == null ? "" : existing.getDownloadLink());
        JTextArea desc = new JTextArea(existing == null ? "" : existing.getDescription(), 4, 34);
        desc.setLineWrap(true);
        desc.setWrapStyleWord(true);
        JPanel p = new JPanel(new GridLayout(0, 1, 4, 4));
        p.add(new JLabel("Session (e.g. 2027/2028):"));
        p.add(session);
        p.add(new JLabel("Title:"));
        p.add(title);
        p.add(new JLabel("Page link to read online (https://...):"));
        p.add(link);
        p.add(new JLabel("Direct PDF download link (optional):"));
        p.add(download);
        p.add(new JLabel("Introduction shown to students:"));
        p.add(new JScrollPane(desc));
        if (JOptionPane.showConfirmDialog(this, p, existing == null ? "Add Handbook" : "Edit Handbook",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return null;
        }
        return new HandbookEntry(session.getText().trim(), title.getText().trim(), link.getText().trim(),
                download.getText().trim(), desc.getText().trim().replace('\n', ' '));
    }

    private void addHandbook() {
        HandbookEntry h = form(null);
        if (h == null) {
            return;
        }
        try {
            app.handbooks.add(h);
            refresh(0);
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }

    private void editHandbook() {
        HandbookEntry old = selected();
        if (old == null) {
            return;
        }
        HandbookEntry h = form(old);
        if (h == null) {
            return;
        }
        try {
            app.handbooks.update(old.getSession(), h);
            refresh(0);
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }

    private void deleteHandbook() {
        HandbookEntry h = selected();
        if (h == null || JOptionPane.showConfirmDialog(this, "Delete the " + h.getSession() + " handbook?",
                "Confirm delete", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            app.handbooks.delete(h.getSession());
            refresh(0);
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }
}
