import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.IOException;
import java.time.LocalDate;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

/**
 * VisaPanel: Student Pass expiry reminder and a renewal checklist the student can tick.
 * Admin edits the checklist steps (add, edit, delete, move up/down).
 */
public class VisaPanel extends JPanel {
    private MainFrame frame;
    private AppData app;
    private User user;

    private JLabel daysLabel = new JLabel();
    private JLabel statusLabel = new JLabel();
    private JProgressBar progress = new JProgressBar();
    private JPanel stepsPanel = new JPanel();
    private JList<String> adminList = new JList<String>();

    public VisaPanel(MainFrame frame, AppData app, User user) {
        this.frame = frame;
        this.app = app;
        this.user = user;
        setLayout(new BorderLayout(14, 14));
        setBackground(UITheme.CREAM);
        setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        add(UITheme.header("Visa Guide - Student Pass Renewal",
                "For international students at UM. Always confirm with the UM Student Pass and Visa Unit: "
                        + "visa@um.edu.my  -  03-7967 7857"), BorderLayout.NORTH);
        if (user.isAdmin()) {
            buildAdmin();
        } else {
            buildStudent();
        }
        refresh();
    }

    // ------------------------------------------------------------------ student view

    private void buildStudent() {
        JPanel left = new JPanel(new BorderLayout(0, 12));
        left.setOpaque(false);
        left.setPreferredSize(new Dimension(330, 400));

        JPanel status = UITheme.card();
        status.setLayout(new BoxLayout(status, BoxLayout.Y_AXIS));
        status.add(UITheme.left(UITheme.label("Student Pass expiry", UITheme.HEADING, UITheme.TEAL)));
        status.add(Box.createVerticalStrut(8));
        daysLabel.setFont(new Font("SansSerif", Font.BOLD, 36));
        status.add(UITheme.left(daysLabel));
        statusLabel.setFont(UITheme.BODY);
        status.add(UITheme.left(statusLabel));
        status.add(Box.createVerticalStrut(10));
        JButton setDate = UITheme.button("Set expiry date", true);
        setDate.addActionListener(e -> setExpiry());
        status.add(UITheme.left(setDate));
        status.add(Box.createVerticalStrut(10));
        status.add(UITheme.left(UITheme.label("<html><body style='width:235px'>UM asks students to submit the renewal "
                + "3 months before the pass expires. You will be warned when fewer than "
                + VisaManager.RENEW_WARNING_DAYS + " days are left.</body></html>", UITheme.SMALL, UITheme.MUTED)));
        left.add(status, BorderLayout.NORTH);

        JPanel buttons = new JPanel(new GridLayout(2, 1, 0, 6));
        buttons.setOpaque(false);
        JButton ask = UITheme.button("Ask AI: What should I do next?", false);
        ask.addActionListener(e -> frame.askAI("What is the next thing I should do to renew my Student Pass?"));
        JButton export = UITheme.button("Export my checklist", false);
        export.addActionListener(e -> exportReport());
        buttons.add(ask);
        buttons.add(export);
        left.add(buttons, BorderLayout.SOUTH);
        add(left, BorderLayout.WEST);

        JPanel right = new JPanel(new BorderLayout(0, 8));
        right.setOpaque(false);
        progress.setStringPainted(true);
        progress.setForeground(UITheme.TEAL);
        progress.setPreferredSize(new Dimension(100, 24));
        right.add(progress, BorderLayout.NORTH);
        stepsPanel.setLayout(new BoxLayout(stepsPanel, BoxLayout.Y_AXIS));
        stepsPanel.setBackground(Color.WHITE);
        JScrollPane scroll = new JScrollPane(stepsPanel);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        right.add(scroll, BorderLayout.CENTER);
        add(right, BorderLayout.CENTER);
    }

    // ------------------------------------------------------------------ admin view

    private void buildAdmin() {
        adminList.setFont(UITheme.BODY);
        adminList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(new JScrollPane(adminList), BorderLayout.CENTER);
        JPanel buttons = new JPanel(new GridLayout(1, 5, 6, 0));
        buttons.setOpaque(false);
        String[] names = {"+ Add Step", "Edit", "Delete", "Move Up", "Move Down"};
        Runnable[] actions = {this::addStep, this::editStep, this::deleteStep, () -> moveStep(-1), () -> moveStep(1)};
        for (int i = 0; i < names.length; i++) {
            JButton b = UITheme.button(names[i], i == 0);
            final Runnable r = actions[i];
            b.addActionListener(e -> r.run());
            buttons.add(b);
        }
        add(buttons, BorderLayout.SOUTH);
    }

    /** Rebuilds the screen from VisaManager. */
    public void refresh() {
        if (user.isAdmin()) {
            String[] rows = new String[app.visa.getStepCount()];
            for (int i = 0; i < rows.length; i++) {
                VisaStep s = app.visa.getStep(i);
                rows[i] = "<html><body style='width:880px; padding:6px'><b>" + s.getOrder() + ". "
                        + UITheme.html(s.getTitle()) + "</b><br><font color='#5F6B69'>"
                        + UITheme.html(s.getDescription()) + "</font></body></html>";
            }
            int keep = adminList.getSelectedIndex();
            adminList.setListData(rows);
            if (keep >= 0 && keep < rows.length) {
                adminList.setSelectedIndex(keep);
            }
            return;
        }
        LocalDate today = LocalDate.now();
        long days = app.visa.daysLeft(user, today);
        Color c;
        if (days == Long.MIN_VALUE) {
            daysLabel.setText("--");
            c = UITheme.MUTED;
        } else if (days < 0) {
            daysLabel.setText("EXPIRED");
            c = UITheme.RED;
        } else {
            daysLabel.setText(days + " days");
            c = days <= VisaManager.RENEW_WARNING_DAYS ? UITheme.RED : UITheme.GREEN;
        }
        daysLabel.setForeground(c);
        statusLabel.setText("<html><body style='width:235px'>" + UITheme.html(app.visa.statusText(user, today)) + "</body></html>");
        statusLabel.setForeground(c);

        int done = app.visa.countDone(user);
        progress.setMaximum(Math.max(1, app.visa.getStepCount()));
        progress.setValue(done);
        progress.setString(done + " of " + app.visa.getStepCount() + " steps done");

        stepsPanel.removeAll();
        for (int i = 0; i < app.visa.getStepCount(); i++) {
            stepsPanel.add(stepRow(app.visa.getStep(i)));
        }
        stepsPanel.revalidate();
        stepsPanel.repaint();
    }

    private JPanel stepRow(VisaStep step) {
        boolean done = app.visa.isDone(user, step.getId());
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setBackground(done ? new Color(0xEE, 0xF6, 0xEE) : Color.WHITE);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UITheme.CARD_LINE),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        JCheckBox box = new JCheckBox();
        box.setSelected(done);
        box.setOpaque(false);
        box.addActionListener(e -> {
            try {
                app.visa.toggleStep(user, step.getId());
            } catch (InvalidInputException ex) {
                UITheme.error(this, ex.getMessage());
            }
            refresh();
        });
        row.add(box, BorderLayout.WEST);
        JLabel text = new JLabel("<html><body style='width:560px'><b>" + step.getOrder() + ". " + UITheme.html(step.getTitle())
                + "</b><br><font color='#5F6B69'>" + UITheme.html(step.getDescription()) + "</font></body></html>");
        text.setFont(UITheme.BODY);
        row.add(text, BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        row.setAlignmentX(LEFT_ALIGNMENT);
        return row;
    }

    private void setExpiry() {
        LocalDate current = app.visa.getExpiry(user);
        String text = JOptionPane.showInputDialog(this, "Student Pass expiry date (yyyy-mm-dd), as shown on your pass:",
                current == null ? LocalDate.now().plusMonths(6).toString() : current.toString());
        if (text == null) {
            return;
        }
        try {
            app.visa.setExpiry(user, text);
            refresh();
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }

    private void exportReport() {
        try {
            UITheme.info(this, "Checklist saved to:\n" + app.visa.exportReport(user));
        } catch (IOException e) {
            UITheme.error(this, "Could not save the report: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ admin actions

    private VisaStep selectedStep() {
        int i = adminList.getSelectedIndex();
        if (i < 0) {
            UITheme.error(this, "Please select a step first.");
            return null;
        }
        return app.visa.getStep(i);
    }

    /** Title + description form; returns null on Cancel. */
    private String[] stepForm(String heading, VisaStep existing) {
        JTextField title = new JTextField(existing == null ? "" : existing.getTitle(), 30);
        JTextArea desc = new JTextArea(existing == null ? "" : existing.getDescription(), 4, 30);
        desc.setLineWrap(true);
        desc.setWrapStyleWord(true);
        JPanel p = new JPanel(new BorderLayout(0, 6));
        JPanel top = new JPanel(new GridLayout(2, 1));
        top.add(new JLabel("Step title:"));
        top.add(title);
        p.add(top, BorderLayout.NORTH);
        p.add(new JLabel("Description:"), BorderLayout.CENTER);
        p.add(new JScrollPane(desc), BorderLayout.SOUTH);
        if (JOptionPane.showConfirmDialog(this, p, heading, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return null;
        }
        return new String[]{title.getText(), desc.getText()};
    }

    private void addStep() {
        String[] v = stepForm("Add step", null);
        if (v == null) {
            return;
        }
        try {
            app.visa.addStep(user, v[0], v[1]);
            refresh();
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }

    private void editStep() {
        VisaStep s = selectedStep();
        if (s == null) {
            return;
        }
        String[] v = stepForm("Edit step", s);
        if (v == null) {
            return;
        }
        try {
            app.visa.editStep(user, s.getId(), v[0], v[1]);
            refresh();
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }

    private void deleteStep() {
        VisaStep s = selectedStep();
        if (s == null || JOptionPane.showConfirmDialog(this, "Delete step \"" + s.getTitle() + "\"?",
                "Confirm delete", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            app.visa.deleteStep(user, s.getId());
            refresh();
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }

    private void moveStep(int direction) {
        VisaStep s = selectedStep();
        if (s == null) {
            return;
        }
        try {
            int index = adminList.getSelectedIndex();
            app.visa.moveStep(user, s.getId(), direction);
            refresh();
            adminList.setSelectedIndex(index + direction);
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }
}
