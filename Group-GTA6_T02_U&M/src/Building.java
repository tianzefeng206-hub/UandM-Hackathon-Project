/**
 * Building represents one place on the campus map, such as an FSKTM block,
 * another faculty or a facility (library, hall). Every Room belongs to one Building.
 * Admin can add, edit, delete and move buildings on the map.
 *
 * Places outside the map picture (e.g. the Main Library) have onMap = false:
 * they can still be searched, but are not drawn.
 *
 * File format (data/buildings.txt):
 * code|nameEN|nameMS|type|onMap(yes/no)|x|y|width|height
 */
public class Building {
    private String code;     // short code, e.g. "FSKTM-B"
    private String nameEN;   // English name
    private String nameMS;   // Malay (Bahasa Melayu) name
    private String type;     // "Faculty" or "Facility"
    private boolean onMap;   // false = outside the map picture (not drawn)
    private int x;           // top-left position on the map (600 x 400 map units)
    private int y;
    private int width;
    private int height;

    public Building(String code, String nameEN, String nameMS, String type, boolean onMap,
                    int x, int y, int width, int height) {
        this.code = code;
        this.nameEN = nameEN;
        this.nameMS = nameMS;
        this.type = type;
        this.onMap = onMap;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public String getCode() { return code; }
    public String getNameEN() { return nameEN; }
    public String getNameMS() { return nameMS; }
    public String getType() { return type; }
    public boolean isOnMap() { return onMap; }
    public int getX() { return x; }
    public int getY() { return y; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }

    /** Moves the building (used when Admin drags it on the map). */
    public void setPosition(int newX, int newY) {
        this.x = newX;
        this.y = newY;
    }

    /** Centre point of the building, used for drawing the walking route. */
    public int getCenterX() { return x + width / 2; }
    public int getCenterY() { return y + height / 2; }

    /** Returns true if the map point (px, py) is inside this building's box. */
    public boolean contains(double px, double py) {
        return px >= x && px <= x + width && py >= y && py <= y + height;
    }

    /** "Faculty" buildings are shown as Faculty / Fakulti, others as Building / Bangunan. */
    public boolean isFaculty() {
        return type.equalsIgnoreCase("Faculty");
    }

    /** Converts this building to one line of buildings.txt. */
    public String toFileLine() {
        return code + "|" + nameEN + "|" + nameMS + "|" + type + "|" + (onMap ? "yes" : "no") + "|"
                + x + "|" + y + "|" + width + "|" + height;
    }
}
