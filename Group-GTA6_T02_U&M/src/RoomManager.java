import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.util.Scanner;

/**
 * RoomManager stores all buildings and rooms in plain arrays (with a counter
 * for each array), loads/saves them from text files, runs the bilingual
 * (English + Malay) search with typo suggestions, and calculates walking routes.
 */
public class RoomManager {
    public static final int MAX_BUILDINGS = 50;
    public static final int MAX_ROOMS = 300;
    /** Map units -> metres (the FSKTM map picture is about 900 m wide). */
    public static final double METRES_PER_UNIT = 1.5;
    /** Average walking speed in metres per minute. */
    public static final int WALK_METRES_PER_MIN = 80;

    private Building[] buildings = new Building[MAX_BUILDINGS];
    private int buildingCount = 0;
    private Room[] rooms = new Room[MAX_ROOMS];
    private int roomCount = 0;
    private TermDictionary dictionary = new TermDictionary();
    private RouteFinder routeFinder = new RouteFinder();
    private String dataFolder;

    public RoomManager(String dataFolder) {
        this.dataFolder = dataFolder;
    }

    /** Loads buildings, rooms, walkways and the Malay-English dictionary. Call once at start-up. */
    public void loadAll() {
        loadBuildings();
        loadRooms();
        dictionary.loadFromFile(dataFolder + "/terms.txt");
        routeFinder.loadFromFile(dataFolder + "/paths.txt");
    }

    public RouteFinder getRouteFinder() { return routeFinder; }

    // ================================================================== loading / saving

    private void loadBuildings() {
        buildingCount = 0;
        try {
            Scanner in = new Scanner(new File(dataFolder + "/buildings.txt"));
            while (in.hasNextLine()) {
                String line = in.nextLine().trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] p = line.split("\\|");
                if (p.length != 9 || buildingCount >= MAX_BUILDINGS) {
                    System.out.println("Skipped bad building line: " + line);
                    continue;
                }
                try {
                    buildings[buildingCount] = new Building(p[0], p[1], p[2], p[3],
                            p[4].trim().equalsIgnoreCase("yes"),
                            Integer.parseInt(p[5].trim()), Integer.parseInt(p[6].trim()),
                            Integer.parseInt(p[7].trim()), Integer.parseInt(p[8].trim()));
                    buildingCount++;
                } catch (NumberFormatException e) {
                    System.out.println("Skipped building with bad numbers: " + line);
                }
            }
            in.close();
        } catch (FileNotFoundException e) {
            System.out.println("buildings.txt not found.");
        }
    }

    private void loadRooms() {
        roomCount = 0;
        try {
            Scanner in = new Scanner(new File(dataFolder + "/rooms.txt"));
            while (in.hasNextLine()) {
                String line = in.nextLine().trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] p = line.split("\\|", -1);   // -1 keeps empty fields (e.g. no aliases)
                if (p.length != 8 || roomCount >= MAX_ROOMS) {
                    System.out.println("Skipped bad room line: " + line);
                    continue;
                }
                rooms[roomCount] = new Room(p[0], p[1], p[2], splitList(p[3]), p[4], p[5], p[6], splitList(p[7]));
                roomCount++;
            }
            in.close();
        } catch (FileNotFoundException e) {
            System.out.println("rooms.txt not found.");
        }
    }

    /** Turns "BK1; LH1" into {"BK1", "LH1"}, ignoring empty parts. */
    public static String[] splitList(String text) {
        String[] raw = text.split(";");
        String[] temp = new String[raw.length];
        int count = 0;
        for (int i = 0; i < raw.length; i++) {
            if (!raw[i].trim().isEmpty()) {
                temp[count] = raw[i].trim();
                count++;
            }
        }
        String[] result = new String[count];
        for (int i = 0; i < count; i++) {
            result[i] = temp[i];
        }
        return result;
    }

    public void saveRooms() {
        try {
            PrintWriter out = new PrintWriter(dataFolder + "/rooms.txt");
            out.println("# id|nameEN|nameMS|alias1;alias2|buildingCode|floor|access|step1;step2;step3");
            for (int i = 0; i < roomCount; i++) {
                out.println(rooms[i].toFileLine());
            }
            out.close();
        } catch (FileNotFoundException e) {
            System.out.println("Cannot save rooms.txt: " + e.getMessage());
        }
    }

    public void saveBuildings() {
        try {
            PrintWriter out = new PrintWriter(dataFolder + "/buildings.txt");
            out.println("# code|nameEN|nameMS|type|onMap(yes/no)|x|y|width|height   (map is "
                    + MapPanel.MAP_W + " x " + MapPanel.MAP_H + " units)");
            for (int i = 0; i < buildingCount; i++) {
                out.println(buildings[i].toFileLine());
            }
            out.close();
        } catch (FileNotFoundException e) {
            System.out.println("Cannot save buildings.txt: " + e.getMessage());
        }
    }

    // ================================================================== getters / finding

    public int getBuildingCount() { return buildingCount; }
    public Building getBuilding(int index) { return buildings[index]; }
    public int getRoomCount() { return roomCount; }
    public Room getRoom(int index) { return rooms[index]; }

    public Building findBuilding(String code) {
        for (int i = 0; i < buildingCount; i++) {
            if (buildings[i].getCode().equalsIgnoreCase(code.trim())) {
                return buildings[i];
            }
        }
        return null;
    }

    private int indexOfBuilding(String code) {
        for (int i = 0; i < buildingCount; i++) {
            if (buildings[i].getCode().equalsIgnoreCase(code.trim())) {
                return i;
            }
        }
        return -1;
    }

    private int indexOfRoom(String id) {
        for (int i = 0; i < roomCount; i++) {
            if (rooms[i].getId().equalsIgnoreCase(id.trim())) {
                return i;
            }
        }
        return -1;
    }

    public Room findRoomById(String id) {
        int index = indexOfRoom(id);
        return index == -1 ? null : rooms[index];
    }

    /** Number of rooms inside a building (a building with rooms cannot be deleted). */
    public int countRoomsIn(String buildingCode) {
        int count = 0;
        for (int i = 0; i < roomCount; i++) {
            if (rooms[i].getBuildingCode().equalsIgnoreCase(buildingCode)) {
                count++;
            }
        }
        return count;
    }

    // ================================================================== search

    /**
     * Bilingual search. The keyword and every room's names are split into words
     * and Malay words are translated to English, then a room matches when EVERY
     * keyword word is the start of one of the room's words ("dk" finds "DK1");
     * numbers and single letters must match a whole word.
     * Rooms whose id, name or alias equals the keyword exactly are listed first.
     */
    public Room[] search(String keyword) throws InvalidInputException {
        if (keyword == null || keyword.trim().isEmpty()) {
            throw new InvalidInputException("Please type a room, building or faculty name.");
        }
        String[] keyWords = dictionary.tokenize(keyword);
        if (keyWords.length == 0) {
            throw new InvalidInputException("Please type letters or numbers to search.");
        }

        Room[] exact = new Room[roomCount];
        int exactCount = 0;
        Room[] partial = new Room[roomCount];
        int partialCount = 0;
        for (int i = 0; i < roomCount; i++) {
            Room room = rooms[i];
            String[] roomWords = dictionary.tokenize(room.getSearchText(findBuilding(room.getBuildingCode())));
            if (allWordsMatch(keyWords, roomWords)) {
                if (isExactName(room, keyword.trim())) {
                    exact[exactCount] = room;
                    exactCount++;
                } else {
                    partial[partialCount] = room;
                    partialCount++;
                }
            }
        }
        Room[] result = new Room[exactCount + partialCount];
        for (int i = 0; i < exactCount; i++) {
            result[i] = exact[i];
        }
        for (int i = 0; i < partialCount; i++) {
            result[exactCount + i] = partial[i];
        }
        return result;
    }

    private boolean allWordsMatch(String[] keyWords, String[] roomWords) {
        for (int k = 0; k < keyWords.length; k++) {
            boolean found = false;
            // numbers and single letters must match exactly ("1" should not find "103")
            boolean mustBeExact = keyWords[k].length() == 1 || keyWords[k].matches("\\d+");
            for (int r = 0; r < roomWords.length; r++) {
                boolean match = mustBeExact ? roomWords[r].equals(keyWords[k])
                                            : roomWords[r].startsWith(keyWords[k]);
                if (match) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    private boolean isExactName(Room room, String keyword) {
        if (room.getId().equalsIgnoreCase(keyword) || room.getNameEN().equalsIgnoreCase(keyword)
                || room.getNameMS().equalsIgnoreCase(keyword)) {
            return true;
        }
        String[] aliases = room.getAliases();
        for (int i = 0; i < aliases.length; i++) {
            if (aliases[i].equalsIgnoreCase(keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * "Did you mean...?" - fixes small typos. Each word of the keyword that is
     * not a known word is replaced by the known word with the smallest edit
     * distance (at most 1 change for short words, 2 for longer words).
     * Returns the corrected keyword, or null if nothing could be corrected.
     */
    public String suggest(String keyword) {
        String[] words = keyword.toLowerCase().trim().split("[^a-z0-9]+");
        String[] vocabulary = buildVocabulary();
        String corrected = "";
        boolean changed = false;
        for (int w = 0; w < words.length; w++) {
            String word = words[w];
            if (word.isEmpty()) {
                continue;
            }
            String best = word;
            if (!contains(vocabulary, word)) {
                int limit = word.length() <= 4 ? 1 : 2;
                int bestDistance = limit + 1;
                for (int v = 0; v < vocabulary.length; v++) {
                    int d = editDistance(word, vocabulary[v]);
                    if (d < bestDistance) {
                        bestDistance = d;
                        best = vocabulary[v];
                    }
                }
                if (!best.equals(word)) {
                    changed = true;
                }
            }
            corrected = corrected.isEmpty() ? best : corrected + " " + best;
        }
        return changed ? corrected : null;
    }

    /** Every lowercase word used in any room or building name. */
    private String[] buildVocabulary() {
        String all = "";
        for (int i = 0; i < roomCount; i++) {
            all = all + " " + rooms[i].getSearchText(findBuilding(rooms[i].getBuildingCode()));
        }
        String[] raw = all.toLowerCase().split("[^a-z0-9]+");
        String[] temp = new String[raw.length];
        int count = 0;
        for (int i = 0; i < raw.length; i++) {
            if (!raw[i].isEmpty() && !contains(temp, raw[i], count)) {
                temp[count] = raw[i];
                count++;
            }
        }
        String[] result = new String[count];
        for (int i = 0; i < count; i++) {
            result[i] = temp[i];
        }
        return result;
    }

    private boolean contains(String[] list, String word) {
        return contains(list, word, list.length);
    }

    private boolean contains(String[] list, String word, int count) {
        for (int i = 0; i < count; i++) {
            if (list[i].equals(word)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Levenshtein edit distance: the smallest number of single-letter
     * insertions, deletions or replacements to turn a into b.
     * table[i][j] = distance between the first i letters of a and the first j letters of b.
     */
    public static int editDistance(String a, String b) {
        int[][] table = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            table[i][0] = i;
        }
        for (int j = 0; j <= b.length(); j++) {
            table[0][j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int cost = (a.charAt(i - 1) == b.charAt(j - 1)) ? 0 : 1;
                int delete = table[i - 1][j] + 1;
                int insert = table[i][j - 1] + 1;
                int replace = table[i - 1][j - 1] + cost;
                table[i][j] = Math.min(delete, Math.min(insert, replace));
            }
        }
        return table[a.length()][b.length()];
    }

    // ================================================================== admin: rooms

    private void validateRoom(Room room, String ignoreId) throws InvalidInputException {
        if (room.getId().trim().isEmpty() || room.getNameEN().trim().isEmpty()
                || room.getNameMS().trim().isEmpty() || room.getFloor().trim().isEmpty()) {
            throw new InvalidInputException("Room ID, English name, Malay name and floor are required.");
        }
        if (room.getSteps().length == 0) {
            throw new InvalidInputException("Please enter at least one direction step.");
        }
        if (room.toFileLine().split("\\|", -1).length != 8) {
            throw new InvalidInputException("Fields cannot contain the | character.");
        }
        if (findBuilding(room.getBuildingCode()) == null) {
            throw new InvalidInputException("Building '" + room.getBuildingCode() + "' does not exist.");
        }
        int existing = indexOfRoom(room.getId());
        if (existing != -1 && (ignoreId == null || !rooms[existing].getId().equalsIgnoreCase(ignoreId))) {
            throw new InvalidInputException("Room ID '" + room.getId() + "' already exists.");
        }
    }

    public void addRoom(Room room) throws InvalidInputException {
        validateRoom(room, null);
        if (roomCount >= MAX_ROOMS) {
            throw new InvalidInputException("Room list is full (max " + MAX_ROOMS + ").");
        }
        rooms[roomCount] = room;
        roomCount++;
        saveRooms();
    }

    public void updateRoom(String oldId, Room newRoom) throws InvalidInputException {
        int index = indexOfRoom(oldId);
        if (index == -1) {
            throw new InvalidInputException("Room '" + oldId + "' not found.");
        }
        validateRoom(newRoom, oldId);
        rooms[index] = newRoom;
        saveRooms();
    }

    public void deleteRoom(String id) throws InvalidInputException {
        int index = indexOfRoom(id);
        if (index == -1) {
            throw new InvalidInputException("Room '" + id + "' not found.");
        }
        for (int i = index; i < roomCount - 1; i++) {
            rooms[i] = rooms[i + 1];
        }
        rooms[roomCount - 1] = null;
        roomCount--;
        saveRooms();
    }

    // ================================================================== admin: buildings (map)

    private void validateBuilding(Building b, String ignoreCode) throws InvalidInputException {
        if (b.getCode().trim().isEmpty() || b.getNameEN().trim().isEmpty() || b.getNameMS().trim().isEmpty()) {
            throw new InvalidInputException("Code, English name and Malay name are required.");
        }
        if (b.getCode().contains(" ")) {
            throw new InvalidInputException("Building code cannot contain spaces (use - instead).");
        }
        if (b.toFileLine().split("\\|", -1).length != 9) {
            throw new InvalidInputException("Fields cannot contain the | character.");
        }
        // places outside the map picture do not need a valid position or size
        if (b.isOnMap() && (b.getWidth() < 20 || b.getWidth() > 200 || b.getHeight() < 15 || b.getHeight() > 150)) {
            throw new InvalidInputException("Width must be 20-200 and height 15-150 map units.");
        }
        if (b.isOnMap() && (b.getX() < 0 || b.getY() < 0 || b.getX() + b.getWidth() > MapPanel.MAP_W
                || b.getY() + b.getHeight() > MapPanel.MAP_H)) {
            throw new InvalidInputException("The building must stay inside the map.");
        }
        int existing = indexOfBuilding(b.getCode());
        if (existing != -1 && (ignoreCode == null || !buildings[existing].getCode().equalsIgnoreCase(ignoreCode))) {
            throw new InvalidInputException("Building code '" + b.getCode() + "' already exists.");
        }
    }

    public void addBuilding(Building b) throws InvalidInputException {
        validateBuilding(b, null);
        if (buildingCount >= MAX_BUILDINGS) {
            throw new InvalidInputException("Building list is full (max " + MAX_BUILDINGS + ").");
        }
        buildings[buildingCount] = b;
        buildingCount++;
        saveBuildings();
    }

    /** Replaces a building; if its code changed, rooms inside are moved to the new code. */
    public void updateBuilding(String oldCode, Building newBuilding) throws InvalidInputException {
        int index = indexOfBuilding(oldCode);
        if (index == -1) {
            throw new InvalidInputException("Building '" + oldCode + "' not found.");
        }
        validateBuilding(newBuilding, oldCode);
        buildings[index] = newBuilding;
        if (!oldCode.equalsIgnoreCase(newBuilding.getCode())) {
            for (int i = 0; i < roomCount; i++) {
                Room r = rooms[i];
                if (r.getBuildingCode().equalsIgnoreCase(oldCode)) {
                    rooms[i] = new Room(r.getId(), r.getNameEN(), r.getNameMS(), r.getAliases(),
                            newBuilding.getCode(), r.getFloor(), r.getAccess(), r.getSteps());
                }
            }
            saveRooms();
        }
        saveBuildings();
    }

    /** Business rule: a building that still has rooms cannot be deleted. */
    public void deleteBuilding(String code) throws InvalidInputException {
        int index = indexOfBuilding(code);
        if (index == -1) {
            throw new InvalidInputException("Building '" + code + "' not found.");
        }
        int roomsInside = countRoomsIn(code);
        if (roomsInside > 0) {
            throw new InvalidInputException("Cannot delete " + code + ": it still has " + roomsInside
                    + " room(s). Delete or move those rooms first.");
        }
        for (int i = index; i < buildingCount - 1; i++) {
            buildings[i] = buildings[i + 1];
        }
        buildings[buildingCount - 1] = null;
        buildingCount--;
        saveBuildings();
    }

    /** Moves a building (Admin drag on the map), keeping it inside the map, then saves. */
    public void moveBuilding(Building b, int newX, int newY) {
        int x = Math.max(0, Math.min(newX, MapPanel.MAP_W - b.getWidth()));
        int y = Math.max(0, Math.min(newY, MapPanel.MAP_H - b.getHeight()));
        b.setPosition(x, y);
        saveBuildings();
    }

    // ================================================================== walking estimate

    /** Finds the walking route (stored inside routeFinder) and returns its length in metres. */
    public int routeMetres(Building from, Building to) {
        return (int) Math.round(routeFinder.findRoute(from, to) * METRES_PER_UNIT);
    }

    public int estimateMinutes(int metres) {
        return Math.max(1, (int) Math.ceil(metres / (double) WALK_METRES_PER_MIN));
    }
}
