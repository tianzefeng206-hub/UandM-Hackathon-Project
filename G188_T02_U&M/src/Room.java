/**
 * Room represents one classroom / hall / lab that students search for.
 * A room has an English name, a Malay name and any number of aliases,
 * so students can find it with whatever name they know.
 * Directions are stored as steps separated by ";" and shown as a numbered list.
 *
 * File format (data/rooms.txt):
 * id|nameEN|nameMS|alias1;alias2|buildingCode|floor|access|step1;step2;step3
 */
public class Room {
    private String id;            // unique code, e.g. "DK1"
    private String nameEN;        // e.g. "Lecture Hall 1"
    private String nameMS;        // e.g. "Dewan Kuliah 1"
    private String[] aliases;     // other names, e.g. {"DK 1", "Lecture Theatre 1"}
    private String buildingCode;  // which building it is in, e.g. "FSKTM-B"
    private String floor;         // e.g. "1", "2", "3"
    private String access;        // accessibility note, e.g. "Lift available"
    private String[] steps;       // walking steps inside the building

    public Room(String id, String nameEN, String nameMS, String[] aliases,
                String buildingCode, String floor, String access, String[] steps) {
        this.id = id;
        this.nameEN = nameEN;
        this.nameMS = nameMS;
        this.aliases = aliases;
        this.buildingCode = buildingCode;
        this.floor = floor;
        this.access = access;
        this.steps = steps;
    }

    public String getId() { return id; }
    public String getNameEN() { return nameEN; }
    public String getNameMS() { return nameMS; }
    public String[] getAliases() { return aliases; }
    public String getBuildingCode() { return buildingCode; }
    public String getFloor() { return floor; }
    public String getAccess() { return access; }
    public String[] getSteps() { return steps; }

    /** Joins an array into one text with ";" between items (used for files and forms). */
    public static String join(String[] items) {
        String text = "";
        for (int i = 0; i < items.length; i++) {
            text = text + items[i];
            if (i < items.length - 1) {
                text = text + ";";
            }
        }
        return text;
    }

    public String getAliasText() { return join(aliases); }
    public String getStepsText() { return join(steps); }

    /** Directions as a numbered list: "1. ...\n2. ...". */
    public String getNumberedSteps() {
        String text = "";
        for (int i = 0; i < steps.length; i++) {
            text = text + (i + 1) + ". " + steps[i];
            if (i < steps.length - 1) {
                text = text + "\n";
            }
        }
        return text;
    }

    /**
     * Builds one long text containing every name this room can be found by:
     * id, English name, Malay name, aliases and its building's names.
     * Searching a faculty name therefore also finds all rooms in that faculty.
     */
    public String getSearchText(Building building) {
        String text = id + " " + nameEN + " " + nameMS + " " + getAliasText().replace(';', ' ');
        if (building != null) {
            text = text + " " + building.getCode() + " " + building.getNameEN() + " " + building.getNameMS();
        }
        return text;
    }

    /** Text shown in the result list (HTML = two lines: English name, then Malay name + building). */
    public String getListLabel() {
        return "<html><b>" + id + "</b>&nbsp;&nbsp;" + nameEN
                + "<br><font color='#5F6B69'>" + nameMS + "  -  " + buildingCode + "</font></html>";
    }

    /** Converts this room to one line of rooms.txt. */
    public String toFileLine() {
        return id + "|" + nameEN + "|" + nameMS + "|" + getAliasText() + "|"
                + buildingCode + "|" + floor + "|" + access + "|" + getStepsText();
    }
}
