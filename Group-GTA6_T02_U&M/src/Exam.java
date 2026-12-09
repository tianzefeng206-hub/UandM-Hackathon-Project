import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * An exam date.
 * File: EXAM|id|owner|title|location|time|date|courseCode
 */
public class Exam extends CalendarItem {
    private LocalDate date;
    private String courseCode;

    public Exam(String id, String owner, String title, String location, String time,
                LocalDate date, String courseCode) {
        super(id, owner, title, location, time);
        this.date = date;
        this.courseCode = courseCode;
    }

    public LocalDate getDate() { return date; }

    @Override
    public String getType() { return "Exam"; }

    @Override
    public LocalDate getNextDate(LocalDate from) {
        return date.isBefore(from) ? null : date;
    }

    @Override
    public String getWhenText() {
        return formatDate(date) + ", " + startTime + (courseCode.isEmpty() ? "" : " (" + courseCode + ")");
    }

    @Override
    public String getReminder(LocalDate today) {
        if (date.isBefore(today)) {
            return "Finished";
        }
        long days = ChronoUnit.DAYS.between(today, date);
        if (days == 0) {
            return "EXAM TODAY " + startTime + " - good luck!";
        }
        if (days <= 14) {
            return "Exam in " + days + " day(s) - start revising";
        }
        return "Exam in " + days + " days";
    }

    @Override
    public String toFileLine() {
        return "EXAM|" + id + "|" + owner + "|" + title + "|" + location + "|" + startTime + "|"
                + date + "|" + courseCode;
    }
}
