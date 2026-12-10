import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * An assignment deadline. It can be marked as done.
 * File: ASSIGN|id|owner|title|location|time|dueDate|courseCode|done
 */
public class Assignment extends CalendarItem {
    private LocalDate dueDate;
    private String courseCode;
    private boolean done;

    public Assignment(String id, String owner, String title, String location, String time,
                      LocalDate dueDate, String courseCode, boolean done) {
        super(id, owner, title, location, time);
        this.dueDate = dueDate;
        this.courseCode = courseCode;
        this.done = done;
    }

    public boolean isDone() { return done; }
    public void setDone(boolean done) { this.done = done; }
    public LocalDate getDueDate() { return dueDate; }

    @Override
    public String getType() { return "Assignment"; }

    @Override
    public LocalDate getNextDate(LocalDate from) {
        return dueDate;      // kept in the list even when overdue, so the student sees it
    }

    @Override
    public String getWhenText() {
        return "Due " + formatDate(dueDate) + ", " + startTime + (courseCode.isEmpty() ? "" : " (" + courseCode + ")");
    }

    @Override
    public String getReminder(LocalDate today) {
        if (done) {
            return "Done";
        }
        long days = ChronoUnit.DAYS.between(today, dueDate);
        if (days < 0) {
            return "OVERDUE by " + (-days) + " day(s)!";
        }
        if (days == 0) {
            return "Due TODAY " + startTime;
        }
        return "Due in " + days + " day(s)";
    }

    @Override
    public long daysUntil(LocalDate today) {
        return done ? Long.MAX_VALUE - 1 : ChronoUnit.DAYS.between(today, dueDate);
    }

    @Override
    public String toFileLine() {
        return "ASSIGN|" + id + "|" + owner + "|" + title + "|" + location + "|" + startTime + "|"
                + dueDate + "|" + courseCode + "|" + done;
    }
}
