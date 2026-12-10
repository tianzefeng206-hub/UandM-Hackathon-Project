import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Scanner;

/**
 * ConsoleApp: the text menu version of UM Campus Compass. It reads every choice with
 * Scanner and uses the same managers (and data files) as the graphical app.
 */
public class ConsoleApp {
    private AppData app;
    private Scanner sc = new Scanner(System.in);
    private User user;

    public ConsoleApp(AppData app) {
        this.app = app;
    }

    public void run() {
        System.out.println("=========================================");
        System.out.println("   UM CAMPUS COMPASS - TEXT MENU");
        System.out.println("=========================================");
        while (true) {
            System.out.println("\n1. Log in\n2. Register as student\n0. Exit");
            int choice = readInt("Choose: ");
            if (choice == 0) {
                System.out.println("Goodbye!");
                return;
            } else if (choice == 1) {
                login();
            } else if (choice == 2) {
                register();
            } else {
                System.out.println("Please choose 0, 1 or 2.");
            }
            if (user != null) {
                if (user.isAdmin()) {
                    adminMenu();
                } else {
                    studentMenu();
                }
                user = null;
            }
        }
    }

    // ------------------------------------------------------------------ input helpers

    /** Reads a whole number; asks again (instead of crashing) when the input is not a number. */
    private int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = sc.nextLine().trim();
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("'" + line + "' is not a number. Please try again.");
            }
        }
    }

    private String readLine(String prompt) {
        System.out.print(prompt);
        return sc.nextLine();
    }

    // ------------------------------------------------------------------ login

    private void login() {
        String name = readLine("Username: ");
        String pass = readLine("Password: ");
        try {
            user = app.users.login(name, pass);
            System.out.println("\n" + user.getGreeting());
        } catch (LoginFailedException e) {
            System.out.println("Login failed: " + e.getMessage());
        }
    }

    private void register() {
        try {
            user = app.users.registerStudent(readLine("New username: "), readLine("Password: "),
                    readLine("Full name: "), readLine("Programme: "));
            System.out.println("Account created. " + user.getGreeting());
        } catch (InvalidInputException e) {
            System.out.println("Could not register: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ student

    private void studentMenu() {
        while (true) {
            System.out.println("\n----- STUDENT MENU (" + user.getFullName() + ") -----");
            System.out.println("1. View my next 7 days");
            System.out.println("2. Add an assignment deadline");
            System.out.println("3. Add a weekly class");
            System.out.println("4. Register / unregister for an event");
            System.out.println("5. Find a room (English or Malay)");
            System.out.println("6. Visa checklist");
            System.out.println("7. Student handbooks");
            System.out.println("8. Ask the AI assistant");
            System.out.println("9. Export my calendar and visa reports");
            System.out.println("0. Log out");
            int c = readInt("Choose: ");
            if (c == 0) {
                return;
            }
            try {
                switch (c) {
                    case 1: showSchedule(); break;
                    case 2: app.calendar.addAssignment(user, readLine("Course code: "), readLine("Assignment: "),
                            readLine("Due date (yyyy-mm-dd): "), readLine("Due time (HH:mm): "));
                        System.out.println("Saved."); break;
                    case 3: addClass(); break;
                    case 4: toggleEvent(); break;
                    case 5: searchRoom(); break;
                    case 6: visaMenu(); break;
                    case 7: showHandbooks(); break;
                    case 8: askAI(); break;
                    case 9: System.out.println("Saved: " + app.calendar.exportReport(user));
                        System.out.println("Saved: " + app.visa.exportReport(user)); break;
                    default: System.out.println("Please choose a number from the menu.");
                }
            } catch (InvalidInputException e) {
                System.out.println("Invalid input: " + e.getMessage());
            } catch (IOException e) {
                System.out.println("Could not save the report: " + e.getMessage());
            }
        }
    }

    private void showSchedule() {
        LocalDate today = LocalDate.now();
        CalendarItem[] items = app.calendar.getItemsFor(user, "All", 7, today);
        System.out.println("\nYour next 7 days:");
        if (items.length == 0) {
            System.out.println("  (nothing)");
        }
        for (int i = 0; i < items.length; i++) {
            System.out.printf("  %-10s %-40s %s%n", items[i].getType(), items[i].getTitle(), items[i].getReminder(today));
        }
    }

    private void addClass() throws InvalidInputException {
        String course = readLine("Course code: ");
        String title = readLine("Class name: ");
        String room = readLine("Room (e.g. DK1): ");
        DayOfWeek[] days = DayOfWeek.values();
        for (int i = 0; i < days.length; i++) {
            System.out.println("  " + (i + 1) + ". " + days[i]);
        }
        int d = readInt("Day (1-7): ");
        if (d < 1 || d > 7) {
            throw new InvalidInputException("Day must be 1 to 7.");
        }
        app.calendar.addClass(user, course, title, room, days[d - 1], readLine("Start (HH:mm): "), readLine("End (HH:mm): "));
        System.out.println("Saved.");
    }

    private void toggleEvent() throws InvalidInputException {
        CalendarItem[] events = app.calendar.getItemsFor(user, "Event", 0, LocalDate.now());
        if (events.length == 0) {
            System.out.println("No events.");
            return;
        }
        for (int i = 0; i < events.length; i++) {
            System.out.println("  " + (i + 1) + ". " + events[i].getTitle() + " - " + events[i].getWhenText()
                    + (app.calendar.isRegistered(events[i].getId(), user) ? "  [registered]" : ""));
        }
        int n = readInt("Event number: ");
        if (n < 1 || n > events.length) {
            throw new InvalidInputException("There is no event number " + n + ".");
        }
        boolean now = app.calendar.toggleRegistration(user, events[n - 1].getId());
        System.out.println(now ? "Registered." : "Unregistered.");
    }

    private void searchRoom() throws InvalidInputException {
        Room[] found = app.rooms.search(readLine("Room name (English or Malay): "));
        if (found.length == 0) {
            System.out.println("No room found.");
            return;
        }
        for (int i = 0; i < found.length && i < 5; i++) {
            Room r = found[i];
            Building b = app.rooms.findBuilding(r.getBuildingCode());
            System.out.println("\n" + r.getId() + " - " + r.getNameEN() + " / " + r.getNameMS());
            System.out.println("  Building: " + (b == null ? r.getBuildingCode() : b.getNameEN()) + ", level " + r.getFloor());
            System.out.println("  " + r.getNumberedSteps().replace("\n", "\n  "));
        }
    }

    private void visaMenu() throws InvalidInputException {
        System.out.println("\n" + app.visa.statusText(user, LocalDate.now()));
        for (int i = 0; i < app.visa.getStepCount(); i++) {
            VisaStep s = app.visa.getStep(i);
            System.out.println("  " + (app.visa.isDone(user, s.getId()) ? "[x] " : "[ ] ") + s.getOrder() + ". " + s.getTitle());
        }
        System.out.println("Enter a step number to tick/untick it, E to set your expiry date, or 0 to go back.");
        String in = readLine("Choose: ").trim();
        if (in.equalsIgnoreCase("E")) {
            app.visa.setExpiry(user, readLine("Expiry date (yyyy-mm-dd): "));
            System.out.println(app.visa.statusText(user, LocalDate.now()));
            return;
        }
        int n;
        try {
            n = Integer.parseInt(in);
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Please enter a step number, E or 0.");
        }
        if (n == 0) {
            return;
        }
        if (n < 1 || n > app.visa.getStepCount()) {
            throw new InvalidInputException("There is no step " + n + ".");
        }
        app.visa.toggleStep(user, app.visa.getStep(n - 1).getId());
        System.out.println("Updated: " + app.visa.countDone(user) + " of " + app.visa.getStepCount() + " done.");
    }

    private void showHandbooks() {
        for (int i = 0; i < app.handbooks.getCount(); i++) {
            HandbookEntry h = app.handbooks.get(i);
            System.out.println("\n" + h.getSession() + "  " + h.getTitle());
            System.out.println("  Read online: " + h.getLink());
            if (h.hasDownload()) {
                System.out.println("  Download   : " + h.getDownloadLink());
            }
        }
    }

    private void askAI() {
        String q = readLine("Your question: ");
        if (q.trim().isEmpty()) {
            System.out.println("Please type a question.");
            return;
        }
        System.out.println("Thinking...");
        CampusAssistant.Reply r = app.assistant.ask(user, q);
        System.out.println("\n[" + (r.fromAI ? "AI" : "Offline answer") + "]\n" + r.text);
    }

    // ------------------------------------------------------------------ admin

    private void adminMenu() {
        while (true) {
            System.out.println("\n----- ADMIN MENU (" + user.getFullName() + ") -----");
            System.out.println("1. List campus events");
            System.out.println("2. Post a campus event");
            System.out.println("3. Delete a campus event");
            System.out.println("4. Add a visa guide step");
            System.out.println("5. Find a room");
            System.out.println("6. Export the room directory report");
            System.out.println("0. Log out");
            int c = readInt("Choose: ");
            if (c == 0) {
                return;
            }
            try {
                switch (c) {
                    case 1: listEvents(); break;
                    case 2: app.calendar.addEvent(user, readLine("Title: "), readLine("Location: "),
                            readLine("Date (yyyy-mm-dd): "), readLine("Time (HH:mm): "), readLine("Organiser: "),
                            readLine("Capacity: "));
                        System.out.println("Event posted."); break;
                    case 3: CalendarItem[] events = listEvents();
                        int n = readInt("Event number to delete: ");
                        if (n < 1 || n > events.length) {
                            throw new InvalidInputException("There is no event number " + n + ".");
                        }
                        app.calendar.delete(user, events[n - 1].getId());
                        System.out.println("Deleted."); break;
                    case 4: app.visa.addStep(user, readLine("Step title: "), readLine("Description: "));
                        System.out.println("Step added."); break;
                    case 5: searchRoom(); break;
                    case 6: System.out.println("Saved: " + ReportGenerator.exportRoomDirectory(app.rooms, app.handbooks, "reports"));
                        break;
                    default: System.out.println("Please choose a number from the menu.");
                }
            } catch (InvalidInputException e) {
                System.out.println("Invalid input: " + e.getMessage());
            } catch (IOException e) {
                System.out.println("Could not save the report: " + e.getMessage());
            }
        }
    }

    private CalendarItem[] listEvents() {
        CalendarItem[] events = app.calendar.getItemsFor(user, "Event", 0, LocalDate.now());
        for (int i = 0; i < events.length; i++) {
            CampusEvent ev = (CampusEvent) events[i];
            System.out.println("  " + (i + 1) + ". " + ev.getTitle() + " - " + ev.getWhenText() + " - "
                    + ev.getRegisteredCount() + "/" + ev.getCapacity() + " registered");
        }
        if (events.length == 0) {
            System.out.println("  (no events)");
        }
        return events;
    }
}
