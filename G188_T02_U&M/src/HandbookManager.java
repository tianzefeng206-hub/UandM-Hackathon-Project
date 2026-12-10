import java.awt.Desktop;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Scanner;

/**
 * HandbookManager keeps the list of student handbooks (one per academic session)
 * in a plain array. The newest session is shown first. Admin can add, edit and
 * delete handbooks; students read the introduction and open the link.
 */
public class HandbookManager {
    public static final int MAX_HANDBOOKS = 20;

    private HandbookEntry[] handbooks = new HandbookEntry[MAX_HANDBOOKS];
    private int handbookCount = 0;
    private String fileName;

    public HandbookManager(String dataFolder) {
        this.fileName = dataFolder + "/handbook.txt";
    }

    public int getCount() { return handbookCount; }
    public HandbookEntry get(int index) { return handbooks[index]; }

    /** The newest handbook (list is kept sorted, newest first), or null if none. */
    public HandbookEntry getLatest() {
        return handbookCount == 0 ? null : handbooks[0];
    }

    public void load() {
        handbookCount = 0;
        try {
            Scanner in = new Scanner(new File(fileName));
            while (in.hasNextLine()) {
                String line = in.nextLine().trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] p = line.split("\\|", -1);
                if (p.length != 5 || handbookCount >= MAX_HANDBOOKS) {
                    System.out.println("Skipped bad handbook line: " + line);
                    continue;
                }
                handbooks[handbookCount] = new HandbookEntry(p[0].trim(), p[1].trim(), p[2].trim(),
                        p[3].trim(), p[4].trim());
                handbookCount++;
            }
            in.close();
        } catch (FileNotFoundException e) {
            System.out.println("handbook.txt not found.");
        }
        sortNewestFirst();
    }

    private void save() {
        try {
            PrintWriter out = new PrintWriter(fileName);
            out.println("# session|title|link|downloadLink|description   (downloadLink may be empty; newest session is shown first)");
            for (int i = 0; i < handbookCount; i++) {
                out.println(handbooks[i].toFileLine());
            }
            out.close();
        } catch (FileNotFoundException e) {
            System.out.println("Cannot save handbook.txt: " + e.getMessage());
        }
    }

    /** Bubble sort by session text, e.g. "2026/2027" comes before "2025/2026". */
    private void sortNewestFirst() {
        for (int i = 0; i < handbookCount - 1; i++) {
            for (int j = 0; j < handbookCount - 1 - i; j++) {
                if (handbooks[j].getSession().compareTo(handbooks[j + 1].getSession()) < 0) {
                    HandbookEntry temp = handbooks[j];
                    handbooks[j] = handbooks[j + 1];
                    handbooks[j + 1] = temp;
                }
            }
        }
    }

    private int indexOfSession(String session) {
        for (int i = 0; i < handbookCount; i++) {
            if (handbooks[i].getSession().equalsIgnoreCase(session.trim())) {
                return i;
            }
        }
        return -1;
    }

    /** Business rules for a handbook entry. */
    private void validate(HandbookEntry h, String ignoreSession) throws InvalidInputException {
        if (h.getSession().isEmpty() || h.getTitle().isEmpty() || h.getLink().isEmpty()) {
            throw new InvalidInputException("Session, title and link are required.");
        }
        if (!h.getSession().matches("\\d{4}/\\d{4}")) {
            throw new InvalidInputException("Session must look like 2026/2027.");
        }
        if (h.toFileLine().split("\\|", -1).length != 5) {
            throw new InvalidInputException("Fields cannot contain the | character.");
        }
        String l = h.getLink().toLowerCase();
        if (!l.startsWith("http://") && !l.startsWith("https://")) {
            throw new InvalidInputException("Link must start with http:// or https://");
        }
        String d = h.getDownloadLink().toLowerCase();
        if (!d.isEmpty() && !d.startsWith("http://") && !d.startsWith("https://")) {
            throw new InvalidInputException("Download link must be empty or start with http:// or https://");
        }
        int existing = indexOfSession(h.getSession());
        if (existing != -1 && (ignoreSession == null
                || !handbooks[existing].getSession().equalsIgnoreCase(ignoreSession))) {
            throw new InvalidInputException("A handbook for " + h.getSession() + " already exists.");
        }
    }

    public void add(HandbookEntry h) throws InvalidInputException {
        validate(h, null);
        if (handbookCount >= MAX_HANDBOOKS) {
            throw new InvalidInputException("Handbook list is full.");
        }
        handbooks[handbookCount] = h;
        handbookCount++;
        sortNewestFirst();
        save();
    }

    public void update(String oldSession, HandbookEntry h) throws InvalidInputException {
        int index = indexOfSession(oldSession);
        if (index == -1) {
            throw new InvalidInputException("Handbook " + oldSession + " not found.");
        }
        validate(h, oldSession);
        handbooks[index] = h;
        sortNewestFirst();
        save();
    }

    public void delete(String session) throws InvalidInputException {
        int index = indexOfSession(session);
        if (index == -1) {
            throw new InvalidInputException("Handbook " + session + " not found.");
        }
        for (int i = index; i < handbookCount - 1; i++) {
            handbooks[i] = handbooks[i + 1];
        }
        handbooks[handbookCount - 1] = null;
        handbookCount--;
        save();
    }

    /** Opens the handbook page in the default web browser. */
    public static void open(HandbookEntry h) throws IOException {
        browse(h.getLink());
    }

    /** Opens the direct PDF download link in the browser. */
    public static void download(HandbookEntry h) throws IOException {
        if (!h.hasDownload()) {
            throw new IOException("This handbook has no download link.");
        }
        browse(h.getDownloadLink());
    }

    private static void browse(String address) throws IOException {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            throw new IOException("This computer cannot open links automatically.");
        }
        try {
            Desktop.getDesktop().browse(new URI(address));
        } catch (URISyntaxException e) {
            throw new IOException("The handbook link is not a valid web address.");
        }
    }
}
