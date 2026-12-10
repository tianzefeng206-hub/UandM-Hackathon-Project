import java.io.File;
import java.io.FileNotFoundException;
import java.util.Scanner;

/**
 * TermDictionary translates common Malay words into English, so a search in
 * Bahasa Melayu (e.g. "Makmal Komputer 1") finds the same room as the English
 * search ("Computer Lab 1"), even when word order is different.
 *
 * File format (data/terms.txt):
 * malayWord|englishWord
 */
public class TermDictionary {
    private static final int MAX_TERMS = 300;
    private String[] fromWords = new String[MAX_TERMS];  // e.g. "makmal"
    private String[] toWords = new String[MAX_TERMS];    // e.g. "lab"
    private int termCount = 0;

    /** Small words that are ignored when searching. */
    private static final String[] STOP_WORDS = {"of", "the", "and", "dan", "di", "ke", "at", "in"};

    /** Loads word pairs from the file. Missing file = search still works, just without translation. */
    public void loadFromFile(String fileName) {
        termCount = 0;
        try {
            Scanner in = new Scanner(new File(fileName));
            while (in.hasNextLine() && termCount < MAX_TERMS) {
                String line = in.nextLine().trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("\\|");
                if (parts.length != 2) {
                    continue;
                }
                fromWords[termCount] = parts[0].trim().toLowerCase();
                toWords[termCount] = parts[1].trim().toLowerCase();
                termCount++;
            }
            in.close();
        } catch (FileNotFoundException e) {
            System.out.println("terms.txt not found - Malay translation disabled.");
        }
    }

    /** Translates one word to its English form; words not in the dictionary stay the same. */
    public String toCanonical(String word) {
        for (int i = 0; i < termCount; i++) {
            if (fromWords[i].equals(word)) {
                return toWords[i];
            }
        }
        return word;
    }

    /** Returns true if the word is a stop word such as "of" or "dan". */
    private boolean isStopWord(String word) {
        for (int i = 0; i < STOP_WORDS.length; i++) {
            if (STOP_WORDS[i].equals(word)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Splits text into lowercase words, removes stop words and translates
     * each word to English. Example: "Dewan Kuliah 1" -> {"hall", "lecture", "1"}.
     */
    public String[] tokenize(String text) {
        String[] raw = text.toLowerCase().split("[^a-z0-9]+");
        String[] temp = new String[raw.length];
        int count = 0;
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isEmpty() || isStopWord(raw[i])) {
                continue;
            }
            temp[count] = toCanonical(raw[i]);
            count++;
        }
        String[] result = new String[count];
        for (int i = 0; i < count; i++) {
            result[i] = temp[i];
        }
        return result;
    }
}
