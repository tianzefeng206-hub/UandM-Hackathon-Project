import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * HomePanel: the menu shown after login. Five tiles open the five features, and a
 * "Today" card summarises the user's day (or, for Admin, the app's data).
 */
public class HomePanel extends JPanel {
    private MainFrame frame;
    private AppData app;
    private User user;
    private JPanel todayCard = UITheme.card();
    private JPanel nextClassTile = new JPanel();   // sixth tile, rebuilt by refresh()

    public HomePanel(MainFrame frame, AppData app, User user) {
        this.frame = frame;
        this.app = app;
        this.user = user;
        setLayout(new BorderLayout(18, 18));
        setBackground(UITheme.CREAM);
        setBorder(BorderFactory.createEmptyBorder(22, 26, 22, 26));

        add(UITheme.header(user.getGreeting(), user.getRole() + " account  -  " + user.getExtra()
                + "  -  " + LocalDate.now().getDayOfWeek() + ", " + LocalDate.now()), BorderLayout.NORTH);

        JPanel tiles = new JPanel(new GridLayout(2, 3, 14, 14));
        tiles.setOpaque(false);
        tiles.add(tile(MainFrame.CALENDAR, "Classes, assignment deadlines, exams and campus events", UITheme.BLUE));
        tiles.add(tile(MainFrame.VISA, "Student Pass expiry reminder and renewal checklist", UITheme.ORANGE));
        tiles.add(tile(MainFrame.HANDBOOK, "Official FSKTM undergraduate handbooks", UITheme.GREEN));
        tiles.add(tile(MainFrame.MAP, "Find any FSKTM room in English or Bahasa Melayu", UITheme.TEAL));
        tiles.add(tile(MainFrame.AI, "Ask questions about rooms, your week, visa and more", new Color(0x7B, 0x1F, 0xA2)));
        tiles.add(nextClassTile);
        add(tiles, BorderLayout.CENTER);

        todayCard.setLayout(new BoxLayout(todayCard, BoxLayout.Y_AXIS));
        todayCard.setPreferredSize(new Dimension(360, 400));
        add(todayCard, BorderLayout.EAST);
        refresh();
    }

    /**
     * Rebuilds the sixth tile: the student's next class (course, day, time, room)
     * with a "Show me the way" button that opens the Campus Map and shows the route.
     */
    private void refreshNextClass() {
        LocalDate today = LocalDate.now();
        String now = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        nextClassTile.removeAll();
        nextClassTile.setLayout(new BoxLayout(nextClassTile, BoxLayout.Y_AXIS));
        nextClassTile.setBackground(Color.WHITE);
        nextClassTile.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 6, 0, 0, UITheme.TEAL),
                BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(UITheme.CARD_LINE, 1),
                        BorderFactory.createEmptyBorder(16, 16, 16, 16))));
        nextClassTile.add(UITheme.left(UITheme.label("Next Class", new Font("SansSerif", Font.BOLD, 18), UITheme.TEAL)));
        nextClassTile.add(Box.createVerticalStrut(8));

        // find the ClassSession with the earliest next occurrence
        ClassSession next = null;
        LocalDate nextDate = null;
        CalendarItem[] classes = app.calendar.getItemsFor(user, "Class", 0, today);
        for (int i = 0; i < classes.length; i++) {
            if (!(classes[i] instanceof ClassSession)) {
                continue;
            }
            ClassSession c = (ClassSession) classes[i];
            LocalDate d = c.getNextDate(today);
            if (d.equals(today) && c.getEndTime().compareTo(now) <= 0) {
                d = d.plusWeeks(1);               // today's class is already over
            }
            if (next == null || d.isBefore(nextDate)
                    || (d.isEqual(nextDate) && c.getStartTime().compareTo(next.getStartTime()) < 0)) {
                next = c;
                nextDate = d;
            }
        }

        if (next == null) {
            nextClassTile.add(UITheme.left(UITheme.label(
                    "<html><body style='width:180px'>No classes in the timetable yet.</body></html>",
                    UITheme.BODY, UITheme.MUTED)));
        } else {
            final String location = next.getLocation();
            nextClassTile.add(UITheme.left(UITheme.label(
                    "<html><body style='width:200px'>" + UITheme.html(next.getCourseCode() + " - " + next.getTitle())
                    + "</body></html>", new Font("SansSerif", Font.BOLD, 14), Color.DARK_GRAY)));
            String dayName = next.getDay().toString();
            dayName = dayName.substring(0, 1) + dayName.substring(1, 3).toLowerCase();
            String when = dayName + " " + next.getStartTime() + " - " + next.getEndTime();
            if (!location.isEmpty()) {
                when = when + "  @ " + location;
            }
            nextClassTile.add(UITheme.left(UITheme.label(when, UITheme.BODY, Color.DARK_GRAY)));
            String detail = roomDetail(location);
            if (!detail.isEmpty()) {
                nextClassTile.add(UITheme.left(UITheme.label(
                        "<html><body style='width:200px'>" + UITheme.html(detail) + "</body></html>",
                        UITheme.BODY, UITheme.MUTED)));
            }
            nextClassTile.add(Box.createVerticalStrut(10));
            JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            buttonRow.setOpaque(false);
            JButton way = RoomFinderPanel.createButton("Show me the way", true);
            way.addActionListener(e -> {
                if (frame != null && !location.isEmpty()) {
                    frame.showOnMap(location);
                }
            });
            buttonRow.add(way);
            nextClassTile.add(UITheme.left(buttonRow));
        }
        nextClassTile.revalidate();
        nextClassTile.repaint();
    }

    /** "Micro Computer Lab 3 - FSKTM Block A, Level 2" for a room id, or "" when unknown. */
    private String roomDetail(String roomId) {
        if (roomId == null || roomId.isEmpty()) {
            return "";
        }
        Room room = app.rooms.findRoomById(roomId);
        if (room == null) {
            return roomId + " (not in the room list)";
        }
        Building b = app.rooms.findBuilding(room.getBuildingCode());
        String detail = room.getNameEN();
        if (b != null) {
            detail = detail + " - " + shortName(b.getNameEN());
        }
        String floor = room.getFloor();
        if (floor.equalsIgnoreCase("Ground")) {
            detail = detail + ", Ground level";
        } else if (!floor.isEmpty() && !floor.equals("?")) {
            detail = detail + ", Level " + floor;
        }
        return detail;
    }

    /** "FSKTM Block A, M16 (...)" -> "FSKTM Block A" (short building name for the card). */
    private static String shortName(String name) {
        int cut = name.indexOf(',');
        if (cut < 0) {
            cut = name.indexOf(" (");
        }
        if (cut < 0) {
            cut = name.indexOf(" - ");
        }
        return (cut > 0 ? name.substring(0, cut) : name).trim();
    }

    private JPanel tile(String page, String description, Color colour) {
        JPanel t = UITheme.card();
        t.setLayout(new BorderLayout(0, 8));
        t.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 6, 0, 0, colour),
                BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(UITheme.CARD_LINE, 1),
                        BorderFactory.createEmptyBorder(16, 16, 16, 16))));
        JLabel title = UITheme.label(page, new Font("SansSerif", Font.BOLD, 18), colour);
        JLabel desc = UITheme.label("<html>" + UITheme.html(description) + "</html>", UITheme.BODY, UITheme.MUTED);
        JLabel open = UITheme.label("Open  >", new Font("SansSerif", Font.BOLD, 12), colour);
        t.add(title, BorderLayout.NORTH);
        t.add(desc, BorderLayout.CENTER);
        t.add(open, BorderLayout.SOUTH);
        t.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        t.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                frame.showPage(page);
            }
        });
        return t;
    }

    /** Rebuilds the "Today" card and the "Next Class" tile with fresh data. */
    public void refresh() {
        LocalDate today = LocalDate.now();
        refreshNextClass();
        todayCard.removeAll();
        todayCard.add(UITheme.left(UITheme.label(user.isAdmin() ? "Overview" : "Today", UITheme.HEADING, UITheme.TEAL)));
        todayCard.add(Box.createVerticalStrut(8));
        if (user.isAdmin()) {
            line("Students registered: " + app.users.countStudents(), Color.DARK_GRAY);
            line("Campus events: " + app.calendar.countEvents(), Color.DARK_GRAY);
            line("Rooms on the map: " + app.rooms.getRoomCount(), Color.DARK_GRAY);
            line("Visa guide steps: " + app.visa.getStepCount(), Color.DARK_GRAY);
            line("Handbooks: " + app.handbooks.getCount(), Color.DARK_GRAY);
        } else {
            CalendarItem[] todays = app.calendar.getItemsFor(user, "All", 0, today);
            int shown = 0;
            for (int i = 0; i < todays.length; i++) {
                if (todays[i].daysUntil(today) == 0 && !(todays[i] instanceof Assignment && ((Assignment) todays[i]).isDone())) {
                    line(todays[i].getStartTime() + "  " + todays[i].getTitle()
                            + (todays[i].getLocation().isEmpty() ? "" : " @ " + todays[i].getLocation()),
                            UITheme.typeColour(todays[i].getType()));
                    shown++;
                }
            }
            if (shown == 0) {
                line("Nothing scheduled today.", UITheme.MUTED);
            }
            todayCard.add(Box.createVerticalStrut(12));
            todayCard.add(UITheme.left(UITheme.label("Coming up (7 days)", UITheme.HEADING, UITheme.TEAL)));
            todayCard.add(Box.createVerticalStrut(6));
            CalendarItem[] week = app.calendar.getItemsFor(user, "All", 7, today);
            int count = 0;
            for (int i = 0; i < week.length && count < 5; i++) {
                if (!(week[i] instanceof ClassSession)) {
                    line(week[i].getTitle() + " - " + week[i].getReminder(today), UITheme.typeColour(week[i].getType()));
                    count++;
                }
            }
            if (count == 0) {
                line("No deadlines, exams or events this week.", UITheme.MUTED);
            }
            todayCard.add(Box.createVerticalStrut(12));
            todayCard.add(UITheme.left(UITheme.label("Student Pass", UITheme.HEADING, UITheme.TEAL)));
            todayCard.add(Box.createVerticalStrut(6));
            long days = app.visa.daysLeft(user, today);
            Color c = days == Long.MIN_VALUE ? UITheme.MUTED
                    : (days <= VisaManager.RENEW_WARNING_DAYS ? UITheme.RED : UITheme.GREEN);
            line(app.visa.statusText(user, today), c);
        }
        todayCard.add(Box.createVerticalStrut(12));
        todayCard.add(UITheme.left(UITheme.label("AI Assistant", UITheme.HEADING, UITheme.TEAL)));
        todayCard.add(Box.createVerticalStrut(6));
        line(app.ai.isConfigured() ? "Connected (model: " + app.ai.getModel() + ", key: " + app.ai.getKeySource() + ")"
                : "Offline mode - no API key found", app.ai.isConfigured() ? UITheme.GREEN : UITheme.ORANGE);
        todayCard.revalidate();
        todayCard.repaint();
    }

    private void line(String text, Color colour) {
        JLabel l = UITheme.label("<html><body style='width:255px'>" + UITheme.html(text) + "</body></html>",
                UITheme.BODY, colour);
        todayCard.add(UITheme.left(l));
        todayCard.add(Box.createVerticalStrut(4));
    }
}
