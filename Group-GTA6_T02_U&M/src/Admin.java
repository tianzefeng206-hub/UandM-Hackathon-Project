/**
 * Admin: manages shared information - campus events, rooms and the map,
 * visa guide steps and the student handbooks.
 */
public class Admin extends User {
    private String office;

    public Admin(String username, String password, String fullName, String office) {
        super(username, password, fullName);
        this.office = office;
    }

    @Override
    public String getRole() { return "Admin"; }

    @Override
    public boolean isAdmin() { return true; }

    @Override
    public String getExtra() { return office; }

    @Override
    public String getGreeting() {
        return "Welcome back, " + fullName + ". You are signed in as Admin (" + office + ").";
    }
}
