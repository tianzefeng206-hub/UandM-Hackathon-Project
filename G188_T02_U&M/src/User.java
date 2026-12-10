/**
 * User is the abstract parent of every account in the app.
 * Student and Admin override the abstract methods to behave differently
 * (polymorphism): different role names, menus and greetings.
 *
 * File format (data/users.txt):
 * ROLE|username|password|fullName|extra
 *
 * The password field stores a ONE-WAY PBKDF2 hash (see PasswordHash), never the
 * real password. Old plain-text lines are upgraded automatically at start-up.
 */
public abstract class User {
    protected String username;
    protected String password;   // PBKDF2 hash (or a legacy plain line, upgraded at load)
    protected String fullName;

    public User(String username, String password, String fullName) {
        this.username = username;
        this.password = password;
        this.fullName = fullName;
    }

    public String getUsername() { return username; }
    public String getFullName() { return fullName; }

    /** Checks a typed password against the stored hash (Strings must be compared with equals, not ==). */
    public boolean checkPassword(String typed) {
        return PasswordHash.matches(typed, password);
    }

    /** "Student" or "Admin". */
    public abstract String getRole();

    /** True if this user may manage shared data (events, rooms, visa steps, handbooks). */
    public abstract boolean isAdmin();

    /** Extra information: programme for students, office for admins. */
    public abstract String getExtra();

    /** Greeting shown on the home screen. */
    public abstract String getGreeting();

    public String toFileLine() {
        return getRole().toUpperCase() + "|" + username + "|" + password + "|" + fullName + "|" + getExtra();
    }
}
