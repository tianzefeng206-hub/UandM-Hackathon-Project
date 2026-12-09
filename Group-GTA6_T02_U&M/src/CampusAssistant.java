import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * CampusAssistant turns a student's question into a prompt that also contains the
 * student's own data (schedule, visa status, FSKTM rooms, handbook link), sends it
 * through AIHelper.ask(), and saves every reply shown to the user in data/ai_log.txt.
 *
 * When AIHelper throws AIServiceException (no key / no internet), it catches it and
 * builds an offline answer from the app's own data, so the rest of the app keeps working.
 */
public class CampusAssistant {
    private AIHelper ai;
    private RoomManager rooms;
    private CalendarManager calendar;
    private VisaManager visa;
    private HandbookManager handbooks;
    private String logFile;

    /** Result of one question: the text to show and whether it came from the real AI. */
    public static class Reply {
        public final String text;
        public final boolean fromAI;

        public Reply(String text, boolean fromAI) {
            this.text = text;
            this.fromAI = fromAI;
        }
    }

    public CampusAssistant(AIHelper ai, RoomManager rooms, CalendarManager calendar,
                           VisaManager visa, HandbookManager handbooks, String dataFolder) {
        this.ai = ai;
        this.rooms = rooms;
        this.calendar = calendar;
        this.visa = visa;
        this.handbooks = handbooks;
        this.logFile = dataFolder + "/ai_log.txt";
    }

    public AIHelper getAIHelper() { return ai; }

    /** Builds the full prompt: instructions + the user's data + the question. */
    public String buildPrompt(User user, String question) {
        LocalDate today = LocalDate.now();
        StringBuilder p = new StringBuilder();
        p.append("You are 'Campus Compass', a friendly assistant for students of the Faculty of Computer Science ")
         .append("and Information Technology (FSKTM), Universiti Malaya, Kuala Lumpur.\n")
         .append("Rules: answer in simple English (short paragraphs or a short list). Use the DATA below when it is ")
         .append("relevant. If the DATA does not contain the answer, say so and suggest the official source ")
         .append("(the FSKTM office, the handbook, or the UM Student Pass and Visa Unit at visa@um.edu.my). ")
         .append("Never invent room locations, dates or visa rules.\n\n")
         .append("DATA\n")
         .append("Today: ").append(today).append(" (").append(today.getDayOfWeek()).append(")\n")
         .append("User: ").append(user.getFullName()).append(" (").append(user.getRole()).append(")\n");
        if (!user.isAdmin()) {
            p.append("Schedule for the next 14 days:\n").append(calendar.scheduleSummary(user, 14, today));
            p.append("Student Pass: ").append(visa.statusText(user, today)).append('\n');
            VisaStep next = visa.nextStep(user);
            p.append("Visa renewal checklist: ").append(visa.countDone(user)).append(" of ")
             .append(visa.getStepCount()).append(" steps done")
             .append(next == null ? "" : "; next step: " + next.getTitle()).append('\n');
        }
        p.append("FSKTM rooms (id: name / Malay name, building, level):\n");
        for (int i = 0; i < rooms.getRoomCount(); i++) {
            Room r = rooms.getRoom(i);
            p.append("- ").append(r.getId()).append(": ").append(r.getNameEN()).append(" / ").append(r.getNameMS())
             .append(", ").append(r.getBuildingCode()).append(", level ").append(r.getFloor()).append('\n');
        }
        HandbookEntry h = handbooks.getLatest();
        if (h != null) {
            p.append("Latest handbook: ").append(h.getTitle()).append(" - ").append(h.getLink()).append('\n');
        }
        p.append("\nQUESTION\n").append(question.trim());
        return p.toString();
    }

    /** Asks the AI; on AIServiceException returns an offline answer instead. Never throws. */
    public Reply ask(User user, String question) {
        String prompt = buildPrompt(user, question);
        try {
            String answer = ai.ask(prompt);
            log(user, question, answer, "AI");
            return new Reply(answer, true);
        } catch (AIServiceException e) {
            String offline = "AI is not available right now (" + e.getMessage() + ")\n"
                    + "Here is what I found in the app's own data:\n\n" + offlineAnswer(user, question);
            log(user, question, offline, "OFFLINE");
            return new Reply(offline, false);
        }
    }

    /** Simple keyword answers from local data, used when the AI cannot be reached. */
    public String offlineAnswer(User user, String question) {
        LocalDate today = LocalDate.now();
        String q = question.toLowerCase();
        // 1. a room name in the question?
        String[] words = question.split("[^A-Za-z0-9]+");
        for (int i = 0; i < words.length; i++) {
            Room r = rooms.findRoomById(words[i]);
            if (r != null) {
                Building b = rooms.findBuilding(r.getBuildingCode());
                return r.getId() + " - " + r.getNameEN() + " (" + r.getNameMS() + ")\n"
                        + "Building: " + (b == null ? r.getBuildingCode() : b.getNameEN()) + ", level " + r.getFloor()
                        + "\nAccess: " + r.getAccess() + "\nHow to get there:\n" + r.getNumberedSteps()
                        + "\n\nOpen Campus Map to see the route.";
            }
        }
        if (q.contains("visa") || q.contains("pass") || q.contains("emgs") || q.contains("renew")) {
            if (user.isAdmin()) {
                return "The visa guide has " + visa.getStepCount() + " steps. You can edit them in Visa Guide.";
            }
            VisaStep next = visa.nextStep(user);
            return visa.statusText(user, today) + "\nChecklist: " + visa.countDone(user) + " of "
                    + visa.getStepCount() + " steps done."
                    + (next == null ? "" : "\nNext step: " + next.getTitle() + " - " + next.getDescription())
                    + "\nAlways confirm with the UM Student Pass and Visa Unit (visa@um.edu.my).";
        }
        if (q.contains("handbook") || q.contains("course") || q.contains("credit") || q.contains("programme")) {
            HandbookEntry h = handbooks.getLatest();
            return h == null ? "No handbook has been added yet."
                    : "Please check the " + h.getTitle() + ": " + h.getLink();
        }
        if (q.contains("plan") || q.contains("week") || q.contains("schedule") || q.contains("deadline")
                || q.contains("exam") || q.contains("today") || q.contains("class")) {
            return "Your next 7 days:\n" + calendar.scheduleSummary(user, 7, today);
        }
        return "I can answer questions about rooms (e.g. 'Where is MM3?'), your schedule, "
                + "your Student Pass renewal and the handbook. Try one of the quick buttons.";
    }

    /** Appends one entry to data/ai_log.txt. Newlines are stored as \n so each entry stays on one line. */
    private void log(User user, String question, String answer, String source) {
        try {
            PrintWriter out = new PrintWriter(new FileWriter(logFile, true));   // true = append
            String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            out.println(time + "|" + user.getUsername() + "|" + source + "|" + oneLine(question) + "|" + oneLine(answer));
            out.close();
        } catch (IOException e) {
            System.out.println("Could not write ai_log.txt: " + e.getMessage());
        }
    }

    private static String oneLine(String text) {
        return text.replace("|", "/").replace("\r", "").replace("\n", "\\n");
    }
}
