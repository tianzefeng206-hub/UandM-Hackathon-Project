import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * CalendarPanel: the student's timetable, assignment deadlines, exams and campus events
 * in one list, with reminders. Students add their own items, mark assignments done and
 * register for events; Admin posts and deletes campus events.
 */
public class CalendarPanel extends JPanel {
    private static final String[] TYPES = {"All", "Class", "Assignment", "Exam", "Event"};
    private static final String[] RANGES = {"Next 7 days", "Next 30 days", "Everything"};
    private static final int[] RANGE_DAYS = {7, 30, 0};
    private static final String[] COLUMNS = {"Type", "When", "Title", "Location", "Reminder"};

    private MainFrame frame;
    private AppData app;
    private User user;
    private CalendarItem[] shown = new CalendarItem[0];

    private JComboBox<String> typeBox = new JComboBox<String>(TYPES);
    private JComboBox<String> rangeBox = new JComboBox<String>(RANGES);
    private DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;       // the table is for reading; changes go through the buttons
        }
    };
    private JTable table = new JTable(model);
    private JLabel detailLabel = new JLabel(" ");

    public CalendarPanel(MainFrame frame, AppData app, User user) {
        this.frame = frame;
        this.app = app;
        this.user = user;
        setLayout(new BorderLayout(12, 12));
        setBackground(UITheme.CREAM);
        setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(UITheme.header("Calendar & Schedule", user.isAdmin()
                ? "Post campus events and see who registered"
                : "Your classes, assignment deadlines, exams and campus events in one place"), BorderLayout.WEST);
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 18));
        filters.setOpaque(false);
        filters.add(new JLabel("Show:"));
        filters.add(typeBox);
        filters.add(rangeBox);
        rangeBox.setSelectedIndex(user.isAdmin() ? 2 : 0);
        if (user.isAdmin()) {
            typeBox.setSelectedItem("Event");
        }
        typeBox.addActionListener(e -> refresh());
        rangeBox.addActionListener(e -> refresh());
        top.add(filters, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        table.setRowHeight(28);
        table.setFont(UITheme.BODY);
        table.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 12));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setPreferredWidth(90);
        table.getColumnModel().getColumn(1).setPreferredWidth(230);
        table.getColumnModel().getColumn(2).setPreferredWidth(260);
        table.getColumnModel().getColumn(3).setPreferredWidth(90);
        table.getColumnModel().getColumn(4).setPreferredWidth(220);
        table.setDefaultRenderer(Object.class, new ColourRenderer());
        table.getSelectionModel().addListSelectionListener(e -> showDetails());
        JScrollPane scroll = new JScrollPane(table);
        scroll.getViewport().setBackground(Color.WHITE);
        add(scroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(0, 8));
        bottom.setOpaque(false);
        detailLabel.setFont(UITheme.BODY);
        detailLabel.setForeground(UITheme.MUTED);
        bottom.add(detailLabel, BorderLayout.NORTH);
        bottom.add(buildButtons(), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        refresh();
    }

    private JPanel buildButtons() {
        JPanel p = new JPanel(new GridLayout(user.isAdmin() ? 1 : 2, 0, 6, 6));
        p.setOpaque(false);
        if (user.isAdmin()) {
            p.add(action("+ Post Event", true, this::addEvent));
            p.add(action("Who Registered?", false, this::showRegistrations));
            p.add(action("Delete Event", false, this::deleteSelected));
            p.add(action("Show on Map", false, this::showOnMap));
            p.add(action("Export Report", false, this::exportReport));
        } else {
            p.add(action("+ Class", false, this::addClass));
            p.add(action("+ Assignment", false, this::addAssignment));
            p.add(action("+ Exam", false, this::addExam));
            p.add(action("Mark Done / Undo", false, this::toggleDone));
            p.add(action("Register / Unregister Event", false, this::toggleRegistration));
            p.add(action("Show on Map", false, this::showOnMap));
            p.add(action("Delete", false, this::deleteSelected));
            p.add(action("Export Report", false, this::exportReport));
            p.add(action("AI: Plan My Week", true, () -> frame.askAI(
                    "Please make me a simple study plan for the next 7 days based on my classes, deadlines and exams.")));
        }
        return p;
    }

    private JButton action(String text, boolean primary, Runnable r) {
        JButton b = UITheme.button(text, primary);
        b.addActionListener(e -> r.run());
        return b;
    }

    /** Reloads the table from CalendarManager with the chosen filters. */
    public void refresh() {
        LocalDate today = LocalDate.now();
        String type = (String) typeBox.getSelectedItem();
        int days = RANGE_DAYS[rangeBox.getSelectedIndex()];
        shown = app.calendar.getItemsFor(user, type, days, today);
        model.setRowCount(0);
        for (int i = 0; i < shown.length; i++) {
            CalendarItem it = shown[i];
            model.addRow(new Object[]{it.getType(), it.getWhenText(), it.getTitle(), it.getLocation(), it.getReminder(today)});
        }
        detailLabel.setText(shown.length == 0 ? "Nothing to show - use the buttons below to add items."
                : shown.length + " item(s). Select a row for details.");
    }

    private CalendarItem selected() {
        int row = table.getSelectedRow();
        return (row >= 0 && row < shown.length) ? shown[row] : null;
    }

    private void showDetails() {
        CalendarItem it = selected();
        if (it == null) {
            return;
        }
        String extra = "";
        if (it instanceof CampusEvent) {
            CampusEvent ev = (CampusEvent) it;
            extra = "   |   " + ev.getRegisteredCount() + "/" + ev.getCapacity() + " registered"
                    + (app.calendar.isRegistered(ev.getId(), user) ? "  -  you are registered" : "");
        }
        detailLabel.setText(it.getType() + ": " + it.getTitle() + "  -  " + it.getWhenText() + extra);
    }

    private CalendarItem requireSelected() {
        CalendarItem it = selected();
        if (it == null) {
            UITheme.error(this, "Please select an item in the list first.");
        }
        return it;
    }

    // ------------------------------------------------------------------ forms

    /** Shows a form; returns the typed values, or null on Cancel. */
    private String[] form(String title, String[] labels, String[] defaults) {
        JTextField[] fields = new JTextField[labels.length];
        JPanel p = new JPanel(new GridLayout(0, 2, 6, 6));
        for (int i = 0; i < labels.length; i++) {
            fields[i] = new JTextField(defaults[i], 18);
            p.add(new JLabel(labels[i]));
            p.add(fields[i]);
        }
        int answer = JOptionPane.showConfirmDialog(this, p, title, JOptionPane.OK_CANCEL_OPTION);
        if (answer != JOptionPane.OK_OPTION) {
            return null;
        }
        String[] values = new String[labels.length];
        for (int i = 0; i < labels.length; i++) {
            values[i] = fields[i].getText();
        }
        return values;
    }

    private void addClass() {
        JComboBox<DayOfWeek> dayBox = new JComboBox<DayOfWeek>(DayOfWeek.values());
        JTextField course = new JTextField("WIX1002", 18);
        JTextField title = new JTextField("Fundamentals of Programming (Lecture)", 18);
        JTextField room = new JTextField("DK1", 18);
        JTextField start = new JTextField("10:00", 18);
        JTextField end = new JTextField("12:00", 18);
        JPanel p = new JPanel(new GridLayout(0, 2, 6, 6));
        p.add(new JLabel("Course code:"));
        p.add(course);
        p.add(new JLabel("Class name:"));
        p.add(title);
        p.add(new JLabel("Room (e.g. DK1, MM3):"));
        p.add(room);
        p.add(new JLabel("Day:"));
        p.add(dayBox);
        p.add(new JLabel("Start (HH:mm):"));
        p.add(start);
        p.add(new JLabel("End (HH:mm):"));
        p.add(end);
        if (JOptionPane.showConfirmDialog(this, p, "Add weekly class", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            app.calendar.addClass(user, course.getText(), title.getText(), room.getText(),
                    (DayOfWeek) dayBox.getSelectedItem(), start.getText().trim(), end.getText().trim());
            refresh();
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }

    private void addAssignment() {
        String[] v = form("Add assignment deadline", new String[]{"Course code:", "Assignment:", "Due date (yyyy-mm-dd):", "Due time (HH:mm):"},
                new String[]{"", "", LocalDate.now().plusDays(7).toString(), "23:59"});
        if (v == null) {
            return;
        }
        try {
            app.calendar.addAssignment(user, v[0], v[1], v[2], v[3]);
            refresh();
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }

    private void addExam() {
        String[] v = form("Add exam", new String[]{"Course code:", "Exam name:", "Venue:", "Date (yyyy-mm-dd):", "Start time (HH:mm):"},
                new String[]{"", "Final Exam", "", LocalDate.now().plusDays(30).toString(), "09:00"});
        if (v == null) {
            return;
        }
        try {
            app.calendar.addExam(user, v[0], v[1], v[2], v[3], v[4]);
            refresh();
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }

    private void addEvent() {
        String[] v = form("Post campus event", new String[]{"Event title:", "Location:", "Date (yyyy-mm-dd):", "Time (HH:mm):", "Organiser:", "Capacity:"},
                new String[]{"", "DK1", LocalDate.now().plusDays(7).toString(), "14:00", "FSKTM", "100"});
        if (v == null) {
            return;
        }
        try {
            app.calendar.addEvent(user, v[0], v[1], v[2], v[3], v[4], v[5]);
            refresh();
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }

    // ------------------------------------------------------------------ actions

    private void toggleDone() {
        CalendarItem it = requireSelected();
        if (it == null) {
            return;
        }
        try {
            app.calendar.toggleDone(user, it.getId());
            refresh();
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }

    private void toggleRegistration() {
        CalendarItem it = requireSelected();
        if (it == null) {
            return;
        }
        try {
            boolean now = app.calendar.toggleRegistration(user, it.getId());
            UITheme.info(this, now ? "You are registered for " + it.getTitle() + "."
                    : "You are no longer registered for " + it.getTitle() + ".");
            refresh();
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }

    private void showRegistrations() {
        CalendarItem it = requireSelected();
        if (it == null) {
            return;
        }
        if (!(it instanceof CampusEvent)) {
            UITheme.error(this, "Please select a campus event.");
            return;
        }
        CampusEvent ev = (CampusEvent) it;
        UITheme.info(this, ev.getTitle() + "\n" + ev.getRegisteredCount() + " of " + ev.getCapacity()
                + " seats taken:\n" + app.calendar.registrationList(ev.getId()));
    }

    private void deleteSelected() {
        CalendarItem it = requireSelected();
        if (it == null) {
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "Delete \"" + it.getTitle() + "\"?", "Confirm delete",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            app.calendar.delete(user, it.getId());
            refresh();
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }

    private void showOnMap() {
        CalendarItem it = requireSelected();
        if (it == null) {
            return;
        }
        if (it.getLocation().trim().isEmpty()) {
            UITheme.error(this, "This item has no location.");
            return;
        }
        frame.showOnMap(it.getLocation().trim());
    }

    private void exportReport() {
        try {
            UITheme.info(this, "Report saved to:\n" + app.calendar.exportReport(user));
        } catch (IOException e) {
            UITheme.error(this, "Could not save the report: " + e.getMessage());
        }
    }

    /** Colours the Type column and urgent reminders. */
    private class ColourRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(t, value, isSelected, hasFocus, row, column);
            setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
            String text = value == null ? "" : value.toString();
            if (isSelected) {
                return c;
            }
            c.setFont(UITheme.BODY);
            c.setForeground(Color.DARK_GRAY);
            if (column == 0) {
                c.setForeground(UITheme.typeColour(text));
                c.setFont(new Font("SansSerif", Font.BOLD, 13));
            } else if (column == 4 && (text.contains("OVERDUE") || text.contains("TODAY") || text.contains("FULL"))) {
                c.setForeground(UITheme.RED);
                c.setFont(new Font("SansSerif", Font.BOLD, 13));
            } else if (column == 4 && text.equals("Done")) {
                c.setForeground(UITheme.GREEN);
            }
            return c;
        }
    }
}
