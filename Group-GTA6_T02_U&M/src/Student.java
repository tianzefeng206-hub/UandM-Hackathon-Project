/**
 * Student: can manage their own timetable, assignments and exams, register for
 * events, track their visa checklist, search rooms and use the AI assistant.
 */
public class Student extends User {
    private String programme;

    public Student(String username, String password, String fullName, String programme) {
        super(username, password, fullName);
        this.programme = programme;
    }

    public String getProgramme() { return programme; }

    @Override
    public String getRole() { return "Student"; }

    @Override
    public boolean isAdmin() { return false; }

    @Override
    public String getExtra() { return programme; }

    @Override
    public String getGreeting() {
        return "Hi " + fullName + "! Here is your day at FSKTM.";
    }
}
