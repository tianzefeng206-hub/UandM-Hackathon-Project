import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Scanner;

/**
 * VisaManager keeps the Student Pass renewal guide (VisaStep[] + counter),
 * each student's ticked steps (two parallel String arrays) and each student's
 * pass expiry date (String[] + LocalDate[]). Admin edits the steps.
 *
 * Files: data/visa_steps.txt  id|order|title|description
 *        data/visa_progress.txt  username|stepId
 *        data/visa_expiry.txt  username|yyyy-mm-dd
 */
public class VisaManager {
    public static final int MAX_STEPS = 30;
    public static final int MAX_PROGRESS = 2000;
    public static final int MAX_STUDENTS = 200;
    /** UM asks students to submit the renewal 3 months (about 90 days) before expiry. */
    public static final int RENEW_WARNING_DAYS = 90;

    private VisaStep[] steps = new VisaStep[MAX_STEPS];
    private int stepCount = 0;
    private String[] progUsers = new String[MAX_PROGRESS];
    private String[] progSteps = new String[MAX_PROGRESS];
    private int progCount = 0;
    private String[] expUsers = new String[MAX_STUDENTS];
    private LocalDate[] expDates = new LocalDate[MAX_STUDENTS];
    private int expCount = 0;
    private String dataFolder;

    public VisaManager(String dataFolder) {
        this.dataFolder = dataFolder;
    }

    // ============================================================ load / save

    public void load() {
        stepCount = 0;
        progCount = 0;
        expCount = 0;
        for (String line : readLines("visa_steps.txt")) {
            String[] p = line.split("\\|", -1);
            if (p.length == 4 && stepCount < MAX_STEPS) {
                try {
                    steps[stepCount] = new VisaStep(p[0], Integer.parseInt(p[1].trim()), p[2], p[3]);
                    stepCount++;
                } catch (NumberFormatException e) {
                    System.out.println("Skipped bad visa step: " + line);
                }
            }
        }
        sortSteps();
        for (String line : readLines("visa_progress.txt")) {
            String[] p = line.split("\\|");
            if (p.length == 2 && progCount < MAX_PROGRESS) {
                progUsers[progCount] = p[0];
                progSteps[progCount] = p[1];
                progCount++;
            }
        }
        for (String line : readLines("visa_expiry.txt")) {
            String[] p = line.split("\\|");
            if (p.length == 2 && expCount < MAX_STUDENTS) {
                try {
                    expUsers[expCount] = p[0];
                    expDates[expCount] = LocalDate.parse(p[1].trim());
                    expCount++;
                } catch (RuntimeException e) {
                    System.out.println("Skipped bad expiry line: " + line);
                }
            }
        }
    }

    /** Reads the non-comment lines of a data file into an array. */
    private String[] readLines(String name) {
        String[] temp = new String[MAX_PROGRESS];
        int count = 0;
        try {
            Scanner in = new Scanner(new File(dataFolder + "/" + name));
            while (in.hasNextLine() && count < temp.length) {
                String line = in.nextLine().trim();
                if (!line.isEmpty() && !line.startsWith("#")) {
                    temp[count] = line;
                    count++;
                }
            }
            in.close();
        } catch (FileNotFoundException e) {
            // file not created yet
        }
        String[] result = new String[count];
        for (int i = 0; i < count; i++) {
            result[i] = temp[i];
        }
        return result;
    }

    private void save() {
        try {
            PrintWriter out = new PrintWriter(dataFolder + "/visa_steps.txt");
            out.println("# id|order|title|description");
            for (int i = 0; i < stepCount; i++) {
                out.println(steps[i].toFileLine());
            }
            out.close();
            out = new PrintWriter(dataFolder + "/visa_progress.txt");
            out.println("# username|stepId  (steps the student has ticked)");
            for (int i = 0; i < progCount; i++) {
                out.println(progUsers[i] + "|" + progSteps[i]);
            }
            out.close();
            out = new PrintWriter(dataFolder + "/visa_expiry.txt");
            out.println("# username|Student Pass expiry date (yyyy-mm-dd)");
            for (int i = 0; i < expCount; i++) {
                out.println(expUsers[i] + "|" + expDates[i]);
            }
            out.close();
        } catch (FileNotFoundException e) {
            System.out.println("Cannot save visa data: " + e.getMessage());
        }
    }

    /** Bubble sort the steps by their order number, then renumber 1, 2, 3 ... */
    private void sortSteps() {
        for (int a = 0; a < stepCount - 1; a++) {
            for (int b = 0; b < stepCount - 1 - a; b++) {
                if (steps[b].getOrder() > steps[b + 1].getOrder()) {
                    VisaStep t = steps[b];
                    steps[b] = steps[b + 1];
                    steps[b + 1] = t;
                }
            }
        }
        for (int i = 0; i < stepCount; i++) {
            steps[i].setOrder(i + 1);
        }
    }

    // ============================================================ steps (Admin)

    public int getStepCount() { return stepCount; }
    public VisaStep getStep(int i) { return steps[i]; }

    private int indexOfStep(String id) {
        for (int i = 0; i < stepCount; i++) {
            if (steps[i].getId().equalsIgnoreCase(id)) {
                return i;
            }
        }
        return -1;
    }

    private void checkStepText(String title, String description) throws InvalidInputException {
        if (title == null || title.trim().isEmpty() || description == null || description.trim().isEmpty()) {
            throw new InvalidInputException("Please enter a title and a description.");
        }
        if ((title + description).contains("|")) {
            throw new InvalidInputException("Text cannot contain the | character.");
        }
    }

    public void addStep(User user, String title, String description) throws InvalidInputException {
        requireAdmin(user);
        checkStepText(title, description);
        if (stepCount >= MAX_STEPS) {
            throw new InvalidInputException("The guide already has " + MAX_STEPS + " steps.");
        }
        int max = 0;
        for (int i = 0; i < stepCount; i++) {
            String digits = steps[i].getId().replaceAll("\\D", "");      // "S12" -> "12"
            if (!digits.isEmpty()) {
                max = Math.max(max, Integer.parseInt(digits));
            }
        }
        steps[stepCount] = new VisaStep("S" + (max + 1), stepCount + 1, title.trim(), description.trim().replace('\n', ' '));
        stepCount++;
        save();
    }

    public void editStep(User user, String id, String title, String description) throws InvalidInputException {
        requireAdmin(user);
        checkStepText(title, description);
        int i = indexOfStep(id);
        if (i == -1) {
            throw new InvalidInputException("Step not found.");
        }
        steps[i] = new VisaStep(id, steps[i].getOrder(), title.trim(), description.trim().replace('\n', ' '));
        save();
    }

    public void deleteStep(User user, String id) throws InvalidInputException {
        requireAdmin(user);
        int index = indexOfStep(id);
        if (index == -1) {
            throw new InvalidInputException("Step not found.");
        }
        for (int i = index; i < stepCount - 1; i++) {
            steps[i] = steps[i + 1];
        }
        stepCount--;
        steps[stepCount] = null;
        int i = 0;                       // remove students' ticks for that step
        while (i < progCount) {
            if (progSteps[i].equalsIgnoreCase(id)) {
                removeProgressAt(i);
            } else {
                i++;
            }
        }
        sortSteps();
        save();
    }

    /** Moves a step up (-1) or down (+1) in the list. */
    public void moveStep(User user, String id, int direction) throws InvalidInputException {
        requireAdmin(user);
        int i = indexOfStep(id);
        int j = i + direction;
        if (i == -1 || j < 0 || j >= stepCount) {
            throw new InvalidInputException("This step cannot move further.");
        }
        VisaStep t = steps[i];
        steps[i] = steps[j];
        steps[j] = t;
        for (int k = 0; k < stepCount; k++) {
            steps[k].setOrder(k + 1);
        }
        save();
    }

    private void requireAdmin(User user) throws InvalidInputException {
        if (!user.isAdmin()) {
            throw new InvalidInputException("Only Admin can change the visa guide.");
        }
    }

    // ============================================================ progress (Student)

    private int indexOfProgress(String username, String stepId) {
        for (int i = 0; i < progCount; i++) {
            if (progUsers[i].equalsIgnoreCase(username) && progSteps[i].equalsIgnoreCase(stepId)) {
                return i;
            }
        }
        return -1;
    }

    private void removeProgressAt(int index) {
        for (int i = index; i < progCount - 1; i++) {
            progUsers[i] = progUsers[i + 1];
            progSteps[i] = progSteps[i + 1];
        }
        progCount--;
    }

    public boolean isDone(User user, String stepId) {
        return indexOfProgress(user.getUsername(), stepId) != -1;
    }

    public void toggleStep(User user, String stepId) throws InvalidInputException {
        if (user.isAdmin()) {
            throw new InvalidInputException("The checklist is for students.");
        }
        if (indexOfStep(stepId) == -1) {
            throw new InvalidInputException("Step not found.");
        }
        int i = indexOfProgress(user.getUsername(), stepId);
        if (i != -1) {
            removeProgressAt(i);
        } else {
            if (progCount >= MAX_PROGRESS) {
                throw new InvalidInputException("Progress list is full.");
            }
            progUsers[progCount] = user.getUsername();
            progSteps[progCount] = stepId;
            progCount++;
        }
        save();
    }

    public int countDone(User user) {
        int n = 0;
        for (int i = 0; i < stepCount; i++) {
            if (isDone(user, steps[i].getId())) {
                n++;
            }
        }
        return n;
    }

    /** First step the student has not ticked yet, or null when all are done. */
    public VisaStep nextStep(User user) {
        for (int i = 0; i < stepCount; i++) {
            if (!isDone(user, steps[i].getId())) {
                return steps[i];
            }
        }
        return null;
    }

    // ============================================================ expiry date

    public LocalDate getExpiry(User user) {
        for (int i = 0; i < expCount; i++) {
            if (expUsers[i].equalsIgnoreCase(user.getUsername())) {
                return expDates[i];
            }
        }
        return null;
    }

    public void setExpiry(User user, String dateText) throws InvalidInputException {
        LocalDate date = CalendarManager.parseDate(dateText);
        if (date.isAfter(LocalDate.now().plusYears(6))) {
            throw new InvalidInputException("That date is too far in the future - please check your Student Pass.");
        }
        for (int i = 0; i < expCount; i++) {
            if (expUsers[i].equalsIgnoreCase(user.getUsername())) {
                expDates[i] = date;
                save();
                return;
            }
        }
        if (expCount >= MAX_STUDENTS) {
            throw new InvalidInputException("Expiry list is full.");
        }
        expUsers[expCount] = user.getUsername();
        expDates[expCount] = date;
        expCount++;
        save();
    }

    /** Days until expiry (negative = expired), or Long.MIN_VALUE if no date set. */
    public long daysLeft(User user, LocalDate today) {
        LocalDate d = getExpiry(user);
        return d == null ? Long.MIN_VALUE : ChronoUnit.DAYS.between(today, d);
    }

    /** One-line status used on the home screen, visa screen and by the AI. */
    public String statusText(User user, LocalDate today) {
        long days = daysLeft(user, today);
        if (days == Long.MIN_VALUE) {
            return "Student Pass expiry date not set yet.";
        }
        if (days < 0) {
            return "Your Student Pass EXPIRED " + (-days) + " day(s) ago - contact the UM Visa Unit now.";
        }
        if (days <= RENEW_WARNING_DAYS) {
            return "Your Student Pass expires in " + days + " day(s) - start the renewal NOW.";
        }
        return "Your Student Pass expires in " + days + " day(s) (" + getExpiry(user) + ").";
    }

    public String exportReport(User user) throws IOException {
        File folder = new File("reports");
        if (!folder.exists()) {
            folder.mkdirs();
        }
        LocalDateTime now = LocalDateTime.now();
        File file = new File(folder, "visa_" + user.getUsername() + "_"
                + now.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt");
        PrintWriter out = new PrintWriter(file);
        out.println("==================================================");
        out.println(" UM CAMPUS COMPASS - STUDENT PASS RENEWAL CHECKLIST");
        out.println(" Student: " + user.getFullName());
        out.println(" Generated: " + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        out.println("==================================================");
        out.println(statusText(user, now.toLocalDate()));
        out.println("Progress: " + countDone(user) + " of " + stepCount + " steps done");
        out.println();
        for (int i = 0; i < stepCount; i++) {
            out.println((isDone(user, steps[i].getId()) ? "[x] " : "[ ] ") + steps[i].getOrder() + ". "
                    + steps[i].getTitle());
            out.println("      " + steps[i].getDescription());
        }
        out.println();
        out.println("Always confirm the latest rules with the UM Student Pass and Visa Unit (visa@um.edu.my).");
        out.close();
        return file.getPath();
    }
}
