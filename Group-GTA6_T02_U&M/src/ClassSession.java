import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * A weekly class in the student's timetable, e.g. WIX1002 every Monday 10:00-12:00 in DK1.
 * File: CLASS|id|owner|title|location|startTime|endTime|DAY|courseCode
 */
public class ClassSession extends CalendarItem {
    private String endTime;
    private DayOfWeek day;
    private String courseCode;

    public ClassSession(String id, String owner, String title, String location,
                        String startTime, String endTime, DayOfWeek day, String courseCode) {
        super(id, owner, title, location, startTime);
        this.endTime = endTime;
        this.day = day;
        this.courseCode = courseCode;
    }

    public DayOfWeek getDay() { return day; }
    public String getEndTime() { return endTime; }
    public String getCourseCode() { return courseCode; }

    @Override
    public String getType() { return "Class"; }

    /** Classes repeat every week, so the next date is the next matching weekday. */
    @Override
    public LocalDate getNextDate(LocalDate from) {
        LocalDate d = from;
        while (d.getDayOfWeek() != day) {
            d = d.plusDays(1);
        }
        return d;
    }

    @Override
    public String getWhenText() {
        String name = day.toString().substring(0, 1) + day.toString().substring(1).toLowerCase();
        return "Every " + name + " " + startTime + "-" + endTime;
    }

    @Override
    public String getReminder(LocalDate today) {
        if (today.getDayOfWeek() == day) {
            return "Class today " + startTime;
        }
        return super.getReminder(today);
    }

    @Override
    public String toFileLine() {
        return "CLASS|" + id + "|" + owner + "|" + title + "|" + location + "|" + startTime + "|"
                + endTime + "|" + day + "|" + courseCode;
    }
}
