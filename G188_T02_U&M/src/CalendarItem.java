import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * CalendarItem is the abstract parent of everything shown in the calendar.
 * Subclasses: ClassSession (weekly class), Assignment (deadline), Exam and
 * CampusEvent. Each subclass overrides getType(), getNextDate(), getWhenText(),
 * getReminder() and toFileLine() - the calendar treats them all as CalendarItem
 * (polymorphism) and stores them in one CalendarItem[] array.
 */
public abstract class CalendarItem {
    protected String id;         // e.g. "A3"
    protected String owner;      // username, or "ALL" for campus events
    protected String title;
    protected String location;   // room id or place, e.g. "DK1"
    protected String startTime;  // "HH:mm"

    public CalendarItem(String id, String owner, String title, String location, String startTime) {
        this.id = id;
        this.owner = owner;
        this.title = title;
        this.location = location;
        this.startTime = startTime;
    }

    public String getId() { return id; }
    public String getOwner() { return owner; }
    public String getTitle() { return title; }
    public String getLocation() { return location; }
    public String getStartTime() { return startTime; }

    /** "Class", "Assignment", "Exam" or "Event". */
    public abstract String getType();

    /** The next date this item happens on or after 'from', or null if it is already over. */
    public abstract LocalDate getNextDate(LocalDate from);

    /** Human-readable time, e.g. "Every Monday 10:00-12:00" or "Fri 12 Dec 2026, 23:59". */
    public abstract String getWhenText();

    /** One line for data/calendar.txt. */
    public abstract String toFileLine();

    /** Short reminder text. Subclasses override this to give their own advice. */
    public String getReminder(LocalDate today) {
        LocalDate next = getNextDate(today);
        if (next == null) {
            return "Finished";
        }
        long days = ChronoUnit.DAYS.between(today, next);
        if (days == 0) {
            return "Today " + startTime;
        }
        if (days == 1) {
            return "Tomorrow " + startTime;
        }
        return "In " + days + " days";
    }

    /** Number of days from today until the next date (Long.MAX_VALUE if over) - used for sorting. */
    public long daysUntil(LocalDate today) {
        LocalDate next = getNextDate(today);
        return next == null ? Long.MAX_VALUE : ChronoUnit.DAYS.between(today, next);
    }

    /** Text used when the AI assistant needs to know the user's schedule. */
    public String toSummary(LocalDate today) {
        return getType() + ": " + title + " | " + getWhenText()
                + (location.isEmpty() ? "" : " | at " + location) + " | " + getReminder(today);
    }

    protected static String formatDate(LocalDate d) {
        String day = d.getDayOfWeek().toString().substring(0, 1) + d.getDayOfWeek().toString().substring(1, 3).toLowerCase();
        String month = d.getMonth().toString().substring(0, 1) + d.getMonth().toString().substring(1, 3).toLowerCase();
        return day + " " + d.getDayOfMonth() + " " + month + " " + d.getYear();
    }
}
