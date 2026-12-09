import java.time.LocalDate;

/**
 * A campus / faculty event posted by an Admin. Students can register until it is full.
 * File: EVENT|id|ALL|title|location|time|date|organizer|capacity
 */
public class CampusEvent extends CalendarItem {
    private LocalDate date;
    private String organizer;
    private int capacity;
    private int registeredCount;   // filled in by CalendarManager from registrations.txt

    public CampusEvent(String id, String title, String location, String time,
                       LocalDate date, String organizer, int capacity) {
        super(id, "ALL", title, location, time);
        this.date = date;
        this.organizer = organizer;
        this.capacity = capacity;
    }

    public LocalDate getDate() { return date; }
    public String getOrganizer() { return organizer; }
    public int getCapacity() { return capacity; }
    public int getRegisteredCount() { return registeredCount; }
    public void setRegisteredCount(int n) { registeredCount = n; }
    public boolean isFull() { return registeredCount >= capacity; }

    @Override
    public String getType() { return "Event"; }

    @Override
    public LocalDate getNextDate(LocalDate from) {
        return date.isBefore(from) ? null : date;
    }

    @Override
    public String getWhenText() {
        return formatDate(date) + ", " + startTime + " (by " + organizer + ")";
    }

    @Override
    public String getReminder(LocalDate today) {
        if (date.isBefore(today)) {
            return "Event over";
        }
        int left = capacity - registeredCount;
        return super.getReminder(today) + " - " + (left > 0 ? left + " seat(s) left" : "FULL");
    }

    @Override
    public String toFileLine() {
        return "EVENT|" + id + "|ALL|" + title + "|" + location + "|" + startTime + "|"
                + date + "|" + organizer + "|" + capacity;
    }
}
