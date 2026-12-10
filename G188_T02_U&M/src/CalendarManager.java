import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Scanner;

/**
 * CalendarManager stores every class, assignment, exam and event in ONE plain
 * array (CalendarItem[] + counter) and event registrations in two parallel
 * String arrays. It loads/saves data/calendar.txt and data/registrations.txt,
 * applies the business rules and writes calendar reports.
 */
public class CalendarManager {
    public static final int MAX_ITEMS = 500;
    public static final int MAX_REGISTRATIONS = 1000;

    private CalendarItem[] items = new CalendarItem[MAX_ITEMS];
    private int itemCount = 0;
    private String[] regEventIds = new String[MAX_REGISTRATIONS];
    private String[] regUsers = new String[MAX_REGISTRATIONS];
    private int regCount = 0;
    private String dataFolder;

    public CalendarManager(String dataFolder) {
        this.dataFolder = dataFolder;
    }

    // ============================================================ load / save

    public void load() {
        itemCount = 0;
        try {
            Scanner in = new Scanner(new File(dataFolder + "/calendar.txt"));
            while (in.hasNextLine()) {
                String line = in.nextLine().trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                try {
                    CalendarItem item = parseLine(line);
                    if (item != null && itemCount < MAX_ITEMS) {
                        items[itemCount] = item;
                        itemCount++;
                    }
                } catch (InvalidInputException | RuntimeException e) {
                    System.out.println("Skipped bad calendar line: " + line);
                }
            }
            in.close();
        } catch (FileNotFoundException e) {
            System.out.println("calendar.txt not found - starting with an empty calendar.");
        }
        loadRegistrations();
    }

    /** Turns one line of calendar.txt into the right subclass object. */
    private CalendarItem parseLine(String line) throws InvalidInputException {
        String[] p = line.split("\\|", -1);
        if (p[0].equals("CLASS") && p.length == 9) {
            return new ClassSession(p[1], p[2], p[3], p[4], p[5], p[6], DayOfWeek.valueOf(p[7]), p[8]);
        } else if (p[0].equals("ASSIGN") && p.length == 9) {
            return new Assignment(p[1], p[2], p[3], p[4], p[5], parseDate(p[6]), p[7], p[8].equals("true"));
        } else if (p[0].equals("EXAM") && p.length == 8) {
            return new Exam(p[1], p[2], p[3], p[4], p[5], parseDate(p[6]), p[7]);
        } else if (p[0].equals("EVENT") && p.length == 9) {
            return new CampusEvent(p[1], p[3], p[4], p[5], parseDate(p[6]), p[7], Integer.parseInt(p[8]));
        }
        return null;
    }

    private void loadRegistrations() {
        regCount = 0;
        try {
            Scanner in = new Scanner(new File(dataFolder + "/registrations.txt"));
            while (in.hasNextLine() && regCount < MAX_REGISTRATIONS) {
                String line = in.nextLine().trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] p = line.split("\\|");
                if (p.length == 2) {
                    regEventIds[regCount] = p[0];
                    regUsers[regCount] = p[1];
                    regCount++;
                }
            }
            in.close();
        } catch (FileNotFoundException e) {
            // no registrations yet
        }
        updateEventCounts();
    }

    public void save() {
        try {
            PrintWriter out = new PrintWriter(dataFolder + "/calendar.txt");
            out.println("# CLASS|id|owner|title|location|start|end|DAY|course");
            out.println("# ASSIGN|id|owner|title|location|time|dueDate|course|done");
            out.println("# EXAM|id|owner|title|location|time|date|course");
            out.println("# EVENT|id|ALL|title|location|time|date|organizer|capacity");
            for (int i = 0; i < itemCount; i++) {
                out.println(items[i].toFileLine());
            }
            out.close();
            out = new PrintWriter(dataFolder + "/registrations.txt");
            out.println("# eventId|username");
            for (int i = 0; i < regCount; i++) {
                out.println(regEventIds[i] + "|" + regUsers[i]);
            }
            out.close();
        } catch (FileNotFoundException e) {
            System.out.println("Cannot save the calendar: " + e.getMessage());
        }
    }

    // ============================================================ validation helpers

    public static LocalDate parseDate(String text) throws InvalidInputException {
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidInputException("Date must look like 2026-12-31 (year-month-day).");
        }
    }

    public static void checkTime(String time) throws InvalidInputException {
        if (time == null || !time.trim().matches("([01]\\d|2[0-3]):[0-5]\\d")) {
            throw new InvalidInputException("Time must look like 09:00 or 14:30 (24-hour clock).");
        }
    }

    private void checkText(String title, String location) throws InvalidInputException {
        if (title == null || title.trim().isEmpty()) {
            throw new InvalidInputException("Please enter a title.");
        }
        if ((title + location).contains("|")) {
            throw new InvalidInputException("Text cannot contain the | character.");
        }
    }

    /** Creates the next free id with a prefix, e.g. "A7". */
    private String nextId(String prefix) {
        int max = 0;
        for (int i = 0; i < itemCount; i++) {
            String id = items[i].getId();
            if (id.startsWith(prefix)) {
                try {
                    max = Math.max(max, Integer.parseInt(id.substring(prefix.length())));
                } catch (NumberFormatException e) {
                    // ignore ids that do not end with a number
                }
            }
        }
        return prefix + (max + 1);
    }

    private void addItem(CalendarItem item) throws InvalidInputException {
        if (itemCount >= MAX_ITEMS) {
            throw new InvalidInputException("The calendar is full.");
        }
        items[itemCount] = item;
        itemCount++;
        save();
    }

    // ============================================================ adding (business rules)

    public ClassSession addClass(User user, String course, String title, String location, DayOfWeek day,
                                 String start, String end) throws InvalidInputException {
        checkText(title, location + course);
        checkTime(start);
        checkTime(end);
        if (end.compareTo(start) <= 0) {
            throw new InvalidInputException("End time must be after start time.");
        }
        for (int i = 0; i < itemCount; i++) {     // rule: no two classes at the same time on the same day
            if (items[i] instanceof ClassSession && items[i].getOwner().equals(user.getUsername())) {
                ClassSession c = (ClassSession) items[i];
                if (c.getDay() == day && start.compareTo(c.getEndTime()) < 0 && end.compareTo(c.getStartTime()) > 0) {
                    throw new InvalidInputException("This clashes with " + c.getTitle() + " (" + c.getWhenText() + ").");
                }
            }
        }
        ClassSession c = new ClassSession(nextId("C"), user.getUsername(), title.trim(), location.trim(),
                start.trim(), end.trim(), day, course.trim().toUpperCase());
        addItem(c);
        return c;
    }

    public Assignment addAssignment(User user, String course, String title, String dueDate, String time)
            throws InvalidInputException {
        checkText(title, course);
        checkTime(time);
        LocalDate due = parseDate(dueDate);
        Assignment a = new Assignment(nextId("A"), user.getUsername(), title.trim(), "", time.trim(), due,
                course.trim().toUpperCase(), false);
        addItem(a);
        return a;
    }

    public Exam addExam(User user, String course, String title, String location, String date, String time)
            throws InvalidInputException {
        checkText(title, location + course);
        checkTime(time);
        Exam e = new Exam(nextId("X"), user.getUsername(), title.trim(), location.trim(), time.trim(),
                parseDate(date), course.trim().toUpperCase());
        addItem(e);
        return e;
    }

    /** Admin only: posts a campus event. */
    public CampusEvent addEvent(User user, String title, String location, String date, String time,
                                String organizer, String capacityText) throws InvalidInputException {
        if (!user.isAdmin()) {
            throw new InvalidInputException("Only Admin can post campus events.");
        }
        checkText(title, location + organizer);
        checkTime(time);
        LocalDate d = parseDate(date);
        if (d.isBefore(LocalDate.now())) {
            throw new InvalidInputException("An event cannot be in the past.");
        }
        int capacity;
        try {
            capacity = Integer.parseInt(capacityText.trim());
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Capacity must be a whole number.");
        }
        if (capacity < 1 || capacity > 5000) {
            throw new InvalidInputException("Capacity must be between 1 and 5000.");
        }
        CampusEvent ev = new CampusEvent(nextId("E"), title.trim(), location.trim(), time.trim(), d,
                organizer.trim().isEmpty() ? "FSKTM" : organizer.trim(), capacity);
        addItem(ev);
        return ev;
    }

    // ============================================================ changing / deleting

    public CalendarItem findById(String id) {
        for (int i = 0; i < itemCount; i++) {
            if (items[i].getId().equalsIgnoreCase(id.trim())) {
                return items[i];
            }
        }
        return null;
    }

    /** Students delete their own items; Admin deletes events (registrations are removed too). */
    public void delete(User user, String id) throws InvalidInputException {
        int index = -1;
        for (int i = 0; i < itemCount; i++) {
            if (items[i].getId().equalsIgnoreCase(id)) {
                index = i;
            }
        }
        if (index == -1) {
            throw new InvalidInputException("Item not found.");
        }
        CalendarItem item = items[index];
        boolean isEvent = item instanceof CampusEvent;
        if (isEvent && !user.isAdmin()) {
            throw new InvalidInputException("Only Admin can delete a campus event. You can unregister instead.");
        }
        if (!isEvent && !item.getOwner().equals(user.getUsername())) {
            throw new InvalidInputException("You can only delete your own items.");
        }
        for (int i = index; i < itemCount - 1; i++) {      // shift left
            items[i] = items[i + 1];
        }
        items[itemCount - 1] = null;
        itemCount--;
        if (isEvent) {
            int i = 0;
            while (i < regCount) {
                if (regEventIds[i].equalsIgnoreCase(id)) {
                    removeRegistrationAt(i);
                } else {
                    i++;
                }
            }
        }
        save();
    }

    public void toggleDone(User user, String id) throws InvalidInputException {
        CalendarItem item = findById(id);
        if (!(item instanceof Assignment)) {
            throw new InvalidInputException("Only assignments can be marked as done.");
        }
        if (!item.getOwner().equals(user.getUsername())) {
            throw new InvalidInputException("You can only change your own assignments.");
        }
        Assignment a = (Assignment) item;
        a.setDone(!a.isDone());
        save();
    }

    // ============================================================ event registration

    private int indexOfRegistration(String eventId, String username) {
        for (int i = 0; i < regCount; i++) {
            if (regEventIds[i].equalsIgnoreCase(eventId) && regUsers[i].equalsIgnoreCase(username)) {
                return i;
            }
        }
        return -1;
    }

    private void removeRegistrationAt(int index) {
        for (int i = index; i < regCount - 1; i++) {
            regEventIds[i] = regEventIds[i + 1];
            regUsers[i] = regUsers[i + 1];
        }
        regCount--;
        regEventIds[regCount] = null;
        regUsers[regCount] = null;
    }

    private void updateEventCounts() {
        for (int i = 0; i < itemCount; i++) {
            if (items[i] instanceof CampusEvent) {
                CampusEvent ev = (CampusEvent) items[i];
                int n = 0;
                for (int r = 0; r < regCount; r++) {
                    if (regEventIds[r].equalsIgnoreCase(ev.getId())) {
                        n++;
                    }
                }
                ev.setRegisteredCount(n);
            }
        }
    }

    public boolean isRegistered(String eventId, User user) {
        return indexOfRegistration(eventId, user.getUsername()) != -1;
    }

    /** Registers the student for the event, or unregisters if already registered. Returns the new state. */
    public boolean toggleRegistration(User user, String eventId) throws InvalidInputException {
        CalendarItem item = findById(eventId);
        if (!(item instanceof CampusEvent)) {
            throw new InvalidInputException("Please choose a campus event.");
        }
        if (user.isAdmin()) {
            throw new InvalidInputException("Admin accounts do not register for events.");
        }
        CampusEvent ev = (CampusEvent) item;
        int index = indexOfRegistration(eventId, user.getUsername());
        if (index != -1) {
            removeRegistrationAt(index);
            updateEventCounts();
            save();
            return false;
        }
        if (ev.getDate().isBefore(LocalDate.now())) {
            throw new InvalidInputException("This event is already over.");
        }
        if (ev.isFull()) {
            throw new InvalidInputException("Sorry, this event is full.");
        }
        if (regCount >= MAX_REGISTRATIONS) {
            throw new InvalidInputException("Registration list is full.");
        }
        regEventIds[regCount] = ev.getId();
        regUsers[regCount] = user.getUsername();
        regCount++;
        updateEventCounts();
        save();
        return true;
    }

    /** Usernames registered for an event (for Admin). */
    public String registrationList(String eventId) {
        String text = "";
        for (int i = 0; i < regCount; i++) {
            if (regEventIds[i].equalsIgnoreCase(eventId)) {
                text = text + "- " + regUsers[i] + "\n";
            }
        }
        return text.isEmpty() ? "(nobody yet)" : text;
    }

    // ============================================================ queries

    /**
     * Items the user should see, filtered by type ("All", "Class", "Assignment", "Exam", "Event")
     * and limited to the next 'days' days (0 = no limit), sorted by date then time.
     */
    public CalendarItem[] getItemsFor(User user, String typeFilter, int days, LocalDate today) {
        CalendarItem[] temp = new CalendarItem[itemCount];
        int count = 0;
        for (int i = 0; i < itemCount; i++) {
            CalendarItem it = items[i];
            boolean visible = it instanceof CampusEvent || it.getOwner().equals(user.getUsername());
            boolean typeOk = typeFilter.equals("All") || it.getType().equals(typeFilter);
            long until = it.daysUntil(today);
            boolean timeOk = days == 0 || (until <= days && (until >= 0 || it instanceof Assignment));
            if (days != 0 && it instanceof Assignment && ((Assignment) it).isDone()) {
                timeOk = false;
            }
            if (visible && typeOk && timeOk) {
                temp[count] = it;
                count++;
            }
        }
        // bubble sort: earliest first, then by start time
        for (int a = 0; a < count - 1; a++) {
            for (int b = 0; b < count - 1 - a; b++) {
                long d1 = temp[b].daysUntil(today);
                long d2 = temp[b + 1].daysUntil(today);
                boolean swap = d1 > d2 || (d1 == d2 && temp[b].getStartTime().compareTo(temp[b + 1].getStartTime()) > 0);
                if (swap) {
                    CalendarItem t = temp[b];
                    temp[b] = temp[b + 1];
                    temp[b + 1] = t;
                }
            }
        }
        CalendarItem[] result = new CalendarItem[count];
        for (int i = 0; i < count; i++) {
            result[i] = temp[i];
        }
        return result;
    }

    public int countEvents() {
        int n = 0;
        for (int i = 0; i < itemCount; i++) {
            if (items[i] instanceof CampusEvent) {
                n++;
            }
        }
        return n;
    }

    /** Plain-text schedule for the next 'days' days (used by the AI assistant and reports). */
    public String scheduleSummary(User user, int days, LocalDate today) {
        CalendarItem[] list = getItemsFor(user, "All", days, today);
        if (list.length == 0) {
            return "(nothing in the next " + days + " days)";
        }
        String text = "";
        for (int i = 0; i < list.length; i++) {
            text = text + "- " + list[i].toSummary(today) + "\n";
        }
        return text;
    }

    /** Writes reports/calendar_<user>_<time>.txt and returns its path. */
    public String exportReport(User user) throws IOException {
        File folder = new File("reports");
        if (!folder.exists()) {
            folder.mkdirs();
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        File file = new File(folder, "calendar_" + user.getUsername() + "_"
                + now.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt");
        PrintWriter out = new PrintWriter(file);
        out.println("==================================================");
        out.println(" UM CAMPUS COMPASS - CALENDAR REPORT");
        out.println(" User: " + user.getFullName() + " (" + user.getRole() + ")");
        out.println(" Generated: " + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        out.println("==================================================");
        String[] types = {"Class", "Assignment", "Exam", "Event"};
        for (int t = 0; t < types.length; t++) {
            CalendarItem[] list = getItemsFor(user, types[t], 0, today);
            out.println();
            out.println(types[t].toUpperCase() + "S (" + list.length + ")");
            for (int i = 0; i < list.length; i++) {
                out.println("  - " + list[i].getTitle() + " | " + list[i].getWhenText()
                        + (list[i].getLocation().isEmpty() ? "" : " | " + list[i].getLocation())
                        + " | " + list[i].getReminder(today));
            }
        }
        out.close();
        return file.getPath();
    }
}
