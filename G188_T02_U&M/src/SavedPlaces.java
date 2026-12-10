import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.util.Scanner;

/**
 * SavedPlaces remembers the student's recently viewed rooms and favourite rooms
 * (room ids only), so they can reopen them with one click.
 *
 * Each user has their own files: data/recent_<username>.txt and
 * data/favourites_<username>.txt - one room id per line.
 */
public class SavedPlaces {
    public static final int MAX_RECENT = 5;
    public static final int MAX_FAVOURITES = 20;

    private String[] recent = new String[MAX_RECENT];
    private int recentCount = 0;
    private String[] favourites = new String[MAX_FAVOURITES];
    private int favouriteCount = 0;
    private String recentFile;
    private String favouriteFile;

    public SavedPlaces(String dataFolder, String username) {
        this.recentFile = dataFolder + "/recent_" + username + ".txt";
        this.favouriteFile = dataFolder + "/favourites_" + username + ".txt";
    }

    public void load() {
        recentCount = readIds(recentFile, recent);
        favouriteCount = readIds(favouriteFile, favourites);
    }

    /** Reads ids into the array and returns how many were read. */
    private int readIds(String fileName, String[] target) {
        int count = 0;
        try {
            Scanner in = new Scanner(new File(fileName));
            while (in.hasNextLine() && count < target.length) {
                String id = in.nextLine().trim();
                if (!id.isEmpty()) {
                    target[count] = id;
                    count++;
                }
            }
            in.close();
        } catch (FileNotFoundException e) {
            // first run - nothing saved yet
        }
        return count;
    }

    private void writeIds(String fileName, String[] source, int count) {
        try {
            PrintWriter out = new PrintWriter(fileName);
            for (int i = 0; i < count; i++) {
                out.println(source[i]);
            }
            out.close();
        } catch (FileNotFoundException e) {
            System.out.println("Cannot save " + fileName);
        }
    }

    public int getRecentCount() { return recentCount; }
    public String getRecent(int i) { return recent[i]; }
    public int getFavouriteCount() { return favouriteCount; }
    public String getFavourite(int i) { return favourites[i]; }

    /** Puts the room at the front of the recent list (newest first, no duplicates). */
    public void addRecent(String roomId) {
        int index = indexOf(recent, recentCount, roomId);
        if (index == -1) {
            index = Math.min(recentCount, MAX_RECENT - 1);   // drop the oldest if full
            if (recentCount < MAX_RECENT) {
                recentCount++;
            }
        }
        for (int i = index; i > 0; i--) {                    // shift older items right
            recent[i] = recent[i - 1];
        }
        recent[0] = roomId;
        writeIds(recentFile, recent, recentCount);
    }

    public boolean isFavourite(String roomId) {
        return indexOf(favourites, favouriteCount, roomId) != -1;
    }

    /** Adds the room if it is not a favourite yet, otherwise removes it. Returns the new state. */
    public boolean toggleFavourite(String roomId) throws InvalidInputException {
        int index = indexOf(favourites, favouriteCount, roomId);
        if (index != -1) {
            removeAt(favourites, favouriteCount, index);
            favouriteCount--;
            writeIds(favouriteFile, favourites, favouriteCount);
            return false;
        }
        if (favouriteCount >= MAX_FAVOURITES) {
            throw new InvalidInputException("You can save up to " + MAX_FAVOURITES + " favourite rooms.");
        }
        favourites[favouriteCount] = roomId;
        favouriteCount++;
        writeIds(favouriteFile, favourites, favouriteCount);
        return true;
    }

    /** Removes a room id everywhere (used when Admin deletes or renames a room). */
    public void forget(String roomId) {
        int i = indexOf(recent, recentCount, roomId);
        if (i != -1) {
            removeAt(recent, recentCount, i);
            recentCount--;
            writeIds(recentFile, recent, recentCount);
        }
        i = indexOf(favourites, favouriteCount, roomId);
        if (i != -1) {
            removeAt(favourites, favouriteCount, i);
            favouriteCount--;
            writeIds(favouriteFile, favourites, favouriteCount);
        }
    }

    private int indexOf(String[] list, int count, String id) {
        for (int i = 0; i < count; i++) {
            if (list[i].equalsIgnoreCase(id)) {
                return i;
            }
        }
        return -1;
    }

    private void removeAt(String[] list, int count, int index) {
        for (int i = index; i < count - 1; i++) {
            list[i] = list[i + 1];
        }
        list[count - 1] = null;
    }
}
