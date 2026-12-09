/**
 * AppData creates and loads every manager once, so all screens (and the text
 * menu) share the same data. All data files live in the "data" folder; the AI
 * settings are in config.txt in the project folder.
 */
public class AppData {
    public static final String DATA_FOLDER = "data";
    public static final String CONFIG_FILE = "config.txt";

    public final UserManager users;
    public final RoomManager rooms;
    public final CalendarManager calendar;
    public final VisaManager visa;
    public final HandbookManager handbooks;
    public final AIHelper ai;
    public final CampusAssistant assistant;

    public AppData() {
        users = new UserManager(DATA_FOLDER);
        users.load();
        rooms = new RoomManager(DATA_FOLDER);
        rooms.loadAll();
        calendar = new CalendarManager(DATA_FOLDER);
        calendar.load();
        visa = new VisaManager(DATA_FOLDER);
        visa.load();
        handbooks = new HandbookManager(DATA_FOLDER);
        handbooks.load();
        ai = new AIHelper(CONFIG_FILE);
        assistant = new CampusAssistant(ai, rooms, calendar, visa, handbooks, DATA_FOLDER);
    }
}
