import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * ReportGenerator writes a "Campus Room Directory" report to the reports/ folder:
 * every building with its rooms (English + Malay names, floor, access, directions)
 * plus the list of student handbooks.
 */
public class ReportGenerator {

    public static String exportRoomDirectory(RoomManager manager, HandbookManager handbooks,
                                             String reportFolder) throws IOException {
        File folder = new File(reportFolder);
        if (!folder.exists()) {
            folder.mkdirs();
        }
        LocalDateTime now = LocalDateTime.now();
        File file = new File(folder, "room_directory_"
                + now.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt");

        PrintWriter out = new PrintWriter(file);
        out.println("==================================================");
        out.println(" UM CAMPUS COMPASS - FSKTM ROOM DIRECTORY");
        out.println(" Generated: " + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        out.println("==================================================");
        out.println();
        int total = 0;
        for (int b = 0; b < manager.getBuildingCount(); b++) {
            Building building = manager.getBuilding(b);
            out.println("[" + building.getCode() + "] " + building.getNameEN());
            out.println("    " + building.getNameMS());
            int countInBuilding = 0;
            for (int r = 0; r < manager.getRoomCount(); r++) {
                Room room = manager.getRoom(r);
                if (room.getBuildingCode().equalsIgnoreCase(building.getCode())) {
                    out.println("  - " + room.getId() + ": " + room.getNameEN() + " / " + room.getNameMS()
                            + " | Level " + room.getFloor() + " | " + room.getAccess());
                    if (room.getAliases().length > 0) {
                        out.println("      Also called: " + room.getAliasText().replace(";", ", "));
                    }
                    String[] steps = room.getSteps();
                    for (int s = 0; s < steps.length; s++) {
                        out.println("      " + (s + 1) + ". " + steps[s]);
                    }
                    countInBuilding++;
                }
            }
            if (countInBuilding == 0) {
                out.println("  (no rooms listed)");
            }
            total = total + countInBuilding;
            out.println();
        }
        out.println("Total buildings: " + manager.getBuildingCount());
        out.println("Total rooms    : " + total);
        out.println();
        out.println("STUDENT HANDBOOKS");
        for (int i = 0; i < handbooks.getCount(); i++) {
            HandbookEntry h = handbooks.get(i);
            out.println("  " + h.getSession() + "  " + h.getTitle());
            out.println("      Read online: " + h.getLink());
            if (h.hasDownload()) {
                out.println("      Download   : " + h.getDownloadLink());
            }
        }
        out.close();
        return file.getPath();
    }
}
