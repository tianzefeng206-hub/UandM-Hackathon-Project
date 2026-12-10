import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.util.Scanner;

/**
 * UserManager keeps every account in a plain array (User[] + counter),
 * loads/saves data/users.txt, checks logins and registers new students.
 * Passwords are stored as PBKDF2 hashes (PasswordHash); login verifies them,
 * and old plain-text lines are upgraded automatically at start-up.
 */
public class UserManager {
    public static final int MAX_USERS = 200;

    private User[] users = new User[MAX_USERS];
    private int userCount = 0;
    private String fileName;

    public UserManager(String dataFolder) {
        this.fileName = dataFolder + "/users.txt";
    }

    public int getUserCount() { return userCount; }
    public User getUser(int i) { return users[i]; }

    public int countStudents() {
        int count = 0;
        for (int i = 0; i < userCount; i++) {
            if (!users[i].isAdmin()) {
                count++;
            }
        }
        return count;
    }

    public void load() {
        userCount = 0;
        boolean upgraded = false;
        try {
            Scanner in = new Scanner(new File(fileName));
            while (in.hasNextLine()) {
                String line = in.nextLine().trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] p = line.split("\\|", -1);
                if (p.length != 5 || userCount >= MAX_USERS) {
                    System.out.println("Skipped bad user line: " + line);
                    continue;
                }
                if (!PasswordHash.isHashed(p[2])) {
                    // old plain-text line: hash it once, so the real password leaves the file
                    p[2] = PasswordHash.hash(p[2]);
                    upgraded = true;
                }
                if (p[0].equals("ADMIN")) {
                    users[userCount] = new Admin(p[1], p[2], p[3], p[4]);
                } else {
                    users[userCount] = new Student(p[1], p[2], p[3], p[4]);
                }
                userCount++;
            }
            in.close();
        } catch (FileNotFoundException e) {
            System.out.println("users.txt not found - creating the default admin account.");
            users[0] = new Admin("admin", PasswordHash.hash("admin123"), "FSKTM Admin", "FSKTM Office");
            userCount = 1;
            save();
            return;
        }
        if (upgraded) {
            save();      // rewrite the file with hashes only
            System.out.println("users.txt upgraded: passwords are now stored as one-way hashes.");
        }
    }

    public void save() {
        try {
            PrintWriter out = new PrintWriter(fileName);
            out.println("# ROLE|username|password|fullName|extra (programme or office)");
            for (int i = 0; i < userCount; i++) {
                out.println(users[i].toFileLine());
            }
            out.close();
        } catch (FileNotFoundException e) {
            System.out.println("Cannot save users.txt: " + e.getMessage());
        }
    }

    private int indexOf(String username) {
        for (int i = 0; i < userCount; i++) {
            if (users[i].getUsername().equalsIgnoreCase(username.trim())) {
                return i;
            }
        }
        return -1;
    }

    /** Returns the user if the username and password are correct. */
    public User login(String username, String password) throws LoginFailedException {
        if (username == null || password == null || username.trim().isEmpty() || password.isEmpty()) {
            throw new LoginFailedException("Please enter your username and password.");
        }
        int index = indexOf(username);
        if (index == -1) {
            throw new LoginFailedException("No account called '" + username.trim() + "'.");
        }
        if (!users[index].checkPassword(password)) {
            throw new LoginFailedException("Wrong password. Please try again.");
        }
        return users[index];
    }

    /** Registers a new Student account (Admin accounts are only created in users.txt). */
    public Student registerStudent(String username, String password, String fullName, String programme)
            throws InvalidInputException {
        String u = username == null ? "" : username.trim();
        if (!u.matches("[A-Za-z0-9_]{3,20}")) {
            throw new InvalidInputException("Username must be 3-20 letters, digits or _ (no spaces).");
        }
        if (password == null || password.length() < 4) {
            throw new InvalidInputException("Password must have at least 4 characters.");
        }
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new InvalidInputException("Please enter your name.");
        }
        if ((password + fullName + programme).contains("|")) {
            throw new InvalidInputException("Fields cannot contain the | character.");
        }
        if (indexOf(u) != -1) {
            throw new InvalidInputException("Username '" + u + "' is already taken.");
        }
        if (userCount >= MAX_USERS) {
            throw new InvalidInputException("No more accounts can be created.");
        }
        Student s = new Student(u, PasswordHash.hash(password), fullName.trim(),
                programme == null || programme.trim().isEmpty() ? "FSKTM" : programme.trim());
        users[userCount] = s;
        userCount++;
        save();
        return s;
    }
}
