import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Scanner;
import javax.imageio.ImageIO;
import javax.swing.JPanel;

/**
 * MapPanel draws the campus map in a Google-Maps-like style: green areas,
 * white walkways, building footprints, a red pin on the destination, a blue
 * "You are here" dot and a dotted blue walking route. It also draws a scale
 * bar, a north arrow and +/- zoom buttons.
 *
 * Mouse:  scroll = zoom, drag empty space = move the map, double-click = reset view,
 *         click a building = list its rooms (Student) / drag a building = move it (Admin).
 * data/campus_map.png (an OpenStreetMap screenshot of the FSKTM area) is drawn as the
 * background; without it a simple drawn map is used. Places with onMap = false
 * (outside the picture) are not drawn.
 */
public class MapPanel extends JPanel {
    /**
     * Map coordinate space (map units). 600 x 539 has the same shape as the
     * OpenStreetMap picture data/campus_map.png (1452 x 1305 pixels).
     */
    public static final int MAP_W = 600;
    public static final int MAP_H = 539;
    public static final double MIN_ZOOM = 1.0;
    public static final double MAX_ZOOM = 5.0;

    public static final Color TEAL = new Color(0x1F, 0x4A, 0x4F);
    public static final Color CREAM = new Color(0xF2, 0xF1, 0xEC);
    // Google-Maps-like colours
    private static final Color LAND = new Color(0xF1, 0xF3, 0xF4);
    private static final Color PARK = new Color(0xCE, 0xEA, 0xD6);
    private static final Color FIELD = new Color(0xDD, 0xEF, 0xD3);
    private static final Color ROAD_EDGE = new Color(0xD6, 0xDA, 0xDF);
    private static final Color ROAD = Color.WHITE;
    private static final Color BUILDING = new Color(0xE8, 0xE4, 0xDC);
    private static final Color BUILDING_EDGE = new Color(0xD3, 0xCC, 0xBF);
    private static final Color TARGET_FILL = new Color(0xFC, 0xE8, 0xE6);
    private static final Color PIN_RED = new Color(0xEA, 0x43, 0x35);
    private static final Color PIN_DARK = new Color(0xB3, 0x26, 0x1E);
    private static final Color BLUE = new Color(0x1A, 0x73, 0xE8);
    private static final Color LABEL = new Color(0x3C, 0x40, 0x43);
    private static final Color ADMIN = new Color(0xB0, 0x40, 0x20);

    private RoomManager manager;
    private RoomFinderPanel owner;
    private Building target;
    private Building start;
    private BufferedImage background;
    private boolean editMode = false;
    private String outsideName = null;   // name of a selected place that is outside the map picture

    // decorative areas from data/areas.txt (plain arrays + counter)
    private static final int MAX_AREAS = 30;
    private String[] areaType = new String[MAX_AREAS];
    private int[][] areaBox = new int[MAX_AREAS][4];   // x, y, width, height
    private int areaCount = 0;

    // view: fit-to-panel scale/offset, plus the user's zoom and pan
    private double baseScale = 1.0;
    private double baseOffX = 0;
    private double baseOffY = 0;
    private double zoom = 1.0;
    private double panX = 0;
    private double panY = 0;

    // mouse state
    private Building dragging = null;        // Admin: building being moved
    private Building pressedBuilding = null; // Student: building under the mouse when pressed
    private double grabOffsetX;
    private double grabOffsetY;
    private int lastMouseX;
    private int lastMouseY;
    private boolean mouseMoved = false;

    public MapPanel(RoomManager manager, RoomFinderPanel owner, String dataFolder) {
        this.manager = manager;
        this.owner = owner;
        setBackground(LAND);
        setPreferredSize(new Dimension(MAP_W, MAP_H));
        loadAreas(dataFolder + "/areas.txt");
        File imageFile = new File(dataFolder + "/campus_map.png");
        if (imageFile.exists()) {
            try {
                background = ImageIO.read(imageFile);
                setBackground(new Color(0xAD, 0xD1, 0x9E));   // OpenStreetMap forest green around the picture
            } catch (IOException e) {
                System.out.println("Could not read campus_map.png - using drawn map.");
            }
        }
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) { handlePress(e.getX(), e.getY(), e.getClickCount()); }
            @Override
            public void mouseDragged(MouseEvent e) { handleDrag(e.getX(), e.getY()); }
            @Override
            public void mouseReleased(MouseEvent e) { handleRelease(); }
            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                zoomAt(e.getX(), e.getY(), e.getWheelRotation() < 0 ? 1.2 : 1 / 1.2);
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);
    }

    /** Reads green areas / fields: type|x|y|width|height. They are only decoration. */
    private void loadAreas(String fileName) {
        try {
            Scanner in = new Scanner(new File(fileName));
            while (in.hasNextLine() && areaCount < MAX_AREAS) {
                String line = in.nextLine().trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] p = line.split("\\|");
                if (p.length != 5) {
                    continue;
                }
                try {
                    areaType[areaCount] = p[0].trim();
                    for (int i = 0; i < 4; i++) {
                        areaBox[areaCount][i] = Integer.parseInt(p[i + 1].trim());
                    }
                    areaCount++;
                } catch (NumberFormatException e) {
                    System.out.println("Skipped bad area line: " + line);
                }
            }
            in.close();
        } catch (FileNotFoundException e) {
            // areas are optional
        }
    }

    public void setTarget(Building target) { this.target = target; repaint(); }
    public void setStart(Building start) { this.start = start; repaint(); }

    /** Shows a notice on the map when the selected place is outside the map picture (null = hide). */
    public void setOutsideNotice(String placeName) {
        this.outsideName = placeName;
        repaint();
    }

    public void setEditMode(boolean editMode) {
        this.editMode = editMode;
        repaint();
    }

    /** Back to the whole map. */
    public void resetView() {
        zoom = 1.0;
        panX = 0;
        panY = 0;
        repaint();
    }

    // ================================================================ coordinates

    private double scaleNow() { return baseScale * zoom; }
    private double toMapX(double sx) { return (sx - baseOffX - panX) / scaleNow(); }
    private double toMapY(double sy) { return (sy - baseOffY - panY) / scaleNow(); }
    private int toScreenX(double mx) { return (int) Math.round(baseOffX + panX + mx * scaleNow()); }
    private int toScreenY(double my) { return (int) Math.round(baseOffY + panY + my * scaleNow()); }

    /** Zooms in/out while keeping the map point under (sx, sy) in the same place. */
    private void zoomAt(int sx, int sy, double factor) {
        double mapX = toMapX(sx);
        double mapY = toMapY(sy);
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * factor));
        panX = sx - baseOffX - mapX * scaleNow();
        panY = sy - baseOffY - mapY * scaleNow();
        if (zoom == MIN_ZOOM) {
            panX = 0;
            panY = 0;
        }
        repaint();
    }

    // zoom buttons, in screen pixels (top-right corner)
    private int zoomButtonX() { return getWidth() - 40; }
    private static final int ZOOM_IN_Y = 56;
    private static final int ZOOM_OUT_Y = 88;
    private static final int BUTTON_SIZE = 30;

    private boolean inBox(int x, int y, int bx, int by) {
        return x >= bx && x <= bx + BUTTON_SIZE && y >= by && y <= by + BUTTON_SIZE;
    }

    private Building buildingAt(double mapX, double mapY) {
        for (int i = manager.getBuildingCount() - 1; i >= 0; i--) {
            Building b = manager.getBuilding(i);
            if (b.isOnMap() && b.contains(mapX, mapY)) {
                return b;
            }
        }
        return null;
    }

    // ================================================================ mouse

    private void handlePress(int x, int y, int clickCount) {
        if (inBox(x, y, zoomButtonX(), ZOOM_IN_Y)) {
            zoomAt(getWidth() / 2, getHeight() / 2, 1.4);
            return;
        }
        if (inBox(x, y, zoomButtonX(), ZOOM_OUT_Y)) {
            zoomAt(getWidth() / 2, getHeight() / 2, 1 / 1.4);
            return;
        }
        if (clickCount == 2) {
            resetView();
            return;
        }
        Building b = buildingAt(toMapX(x), toMapY(y));
        lastMouseX = x;
        lastMouseY = y;
        mouseMoved = false;
        if (editMode && b != null) {
            dragging = b;
            grabOffsetX = toMapX(x) - b.getX();
            grabOffsetY = toMapY(y) - b.getY();
        } else {
            pressedBuilding = b;
        }
    }

    private void handleDrag(int x, int y) {
        if (Math.abs(x - lastMouseX) + Math.abs(y - lastMouseY) > 2) {
            mouseMoved = true;
        }
        if (dragging != null) {
            int newX = (int) Math.round(toMapX(x) - grabOffsetX);
            int newY = (int) Math.round(toMapY(y) - grabOffsetY);
            newX = Math.max(0, Math.min(newX, MAP_W - dragging.getWidth()));
            newY = Math.max(0, Math.min(newY, MAP_H - dragging.getHeight()));
            dragging.setPosition(newX, newY);
        } else {                      // move (pan) the map
            panX = panX + (x - lastMouseX);
            panY = panY + (y - lastMouseY);
            lastMouseX = x;
            lastMouseY = y;
            setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        }
        repaint();
    }

    private void handleRelease() {
        setCursor(Cursor.getDefaultCursor());
        if (dragging != null) {
            manager.moveBuilding(dragging, dragging.getX(), dragging.getY());   // saves the file
            dragging = null;
            owner.mapChanged();
        } else if (!mouseMoved && pressedBuilding != null && !editMode) {
            owner.searchFor(pressedBuilding.getCode());
        }
        pressedBuilding = null;
    }

    // ================================================================ painting

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        baseScale = Math.min(getWidth() / (double) MAP_W, getHeight() / (double) MAP_H);
        baseOffX = (getWidth() - MAP_W * baseScale) / 2;
        baseOffY = (getHeight() - MAP_H * baseScale) / 2;

        // ---- 1. things that zoom with the map (drawn in map units)
        AffineTransform screen = g2.getTransform();
        g2.translate(baseOffX + panX, baseOffY + panY);
        g2.scale(scaleNow(), scaleNow());
        if (background != null) {
            g2.drawImage(background, 0, 0, MAP_W, MAP_H, null);
        } else {
            g2.setColor(LAND);
            g2.fillRect(0, 0, MAP_W, MAP_H);
            drawAreas(g2);
            drawWalkways(g2);
            drawFsktmBridge(g2);
        }
        for (int i = 0; i < manager.getBuildingCount(); i++) {
            if (manager.getBuilding(i).isOnMap()) {
                drawBuildingShape(g2, manager.getBuilding(i));
            }
        }
        g2.setTransform(screen);

        // ---- 2. things that keep the same size on screen (pixels)
        drawRoute(g2);
        for (int i = 0; i < manager.getBuildingCount(); i++) {
            if (manager.getBuilding(i).isOnMap()) {
                drawBuildingLabel(g2, manager.getBuilding(i));
            }
        }
        if (start != null && start.isOnMap()) {
            drawBlueDot(g2, start);
        }
        if (target != null && target.isOnMap()) {
            drawRedPin(g2, target);
        }
        drawOutsideNotice(g2);
        drawNorthArrow(g2);
        drawZoomButtons(g2);
        drawScaleBar(g2);
        drawHint(g2);
        g2.dispose();
    }

    private void drawAreas(Graphics2D g2) {
        for (int i = 0; i < areaCount; i++) {
            g2.setColor(areaType[i].equalsIgnoreCase("field") ? FIELD : PARK);
            g2.fillRoundRect(areaBox[i][0], areaBox[i][1], areaBox[i][2], areaBox[i][3], 14, 14);
        }
    }

    private void drawWalkways(Graphics2D g2) {
        RouteFinder rf = manager.getRouteFinder();
        float[] widths = {12f, 9f};
        Color[] colours = {ROAD_EDGE, ROAD};
        for (int layer = 0; layer < 2; layer++) {          // grey edge first, white road on top
            g2.setColor(colours[layer]);
            g2.setStroke(new BasicStroke(widths[layer], BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int a = 0; a < rf.getNodeCount(); a++) {
                for (int b = a + 1; b < rf.getNodeCount(); b++) {
                    if (rf.isConnected(a, b)) {
                        g2.drawLine(rf.getNodeX(a), rf.getNodeY(a), rf.getNodeX(b), rf.getNodeY(b));
                    }
                }
            }
        }
    }

    /** FSKTM Block A and Block B are joined by a covered bridge. */
    private void drawFsktmBridge(Graphics2D g2) {
        Building a = manager.findBuilding("FSKTM-A");
        Building b = manager.findBuilding("FSKTM-B");
        if (a == null || b == null) {
            return;
        }
        g2.setColor(BUILDING_EDGE);
        g2.setStroke(new BasicStroke(7, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g2.drawLine(a.getCenterX(), a.getCenterY(), b.getCenterX(), b.getCenterY());
    }

    private void drawBuildingShape(Graphics2D g2, Building b) {
        boolean isTarget = (b == target);
        if (background != null) {          // real map: the picture already shows the building
            if (isTarget || b == dragging || editMode) {
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, isTarget ? 0.30f : 0.15f));
                g2.setColor(isTarget ? PIN_RED : ADMIN);
                g2.fillRoundRect(b.getX(), b.getY(), b.getWidth(), b.getHeight(), 8, 8);
                g2.setComposite(AlphaComposite.SrcOver);
                g2.setStroke(new BasicStroke(isTarget ? 2f : 1.2f));
                g2.setColor(isTarget ? PIN_RED : ADMIN);
                g2.drawRoundRect(b.getX(), b.getY(), b.getWidth(), b.getHeight(), 8, 8);
            }
            return;
        }
        // soft shadow
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.12f));
        g2.setColor(Color.BLACK);
        g2.fillRoundRect(b.getX() + 2, b.getY() + 3, b.getWidth(), b.getHeight(), 8, 8);
        g2.setComposite(AlphaComposite.SrcOver);
        // footprint
        g2.setColor(isTarget ? TARGET_FILL : BUILDING);
        g2.fillRoundRect(b.getX(), b.getY(), b.getWidth(), b.getHeight(), 8, 8);
        g2.setStroke(new BasicStroke(b == dragging ? 2.5f : 1.2f));
        g2.setColor(b == dragging ? ADMIN : (isTarget ? PIN_RED : BUILDING_EDGE));
        g2.drawRoundRect(b.getX(), b.getY(), b.getWidth(), b.getHeight(), 8, 8);
    }

    /** Text with a white outline, so it is readable on any background (like Google Maps labels). */
    private void drawHaloText(Graphics2D g2, String text, int x, int y, Color colour) {
        g2.setColor(Color.WHITE);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                if (dx != 0 || dy != 0) {
                    g2.drawString(text, x + dx, y + dy);
                }
            }
        }
        g2.setColor(colour);
        g2.drawString(text, x, y);
    }

    private void drawBuildingLabel(Graphics2D g2, Building b) {
        boolean isTarget = (b == target);
        g2.setFont(new Font("SansSerif", Font.BOLD, isTarget ? 13 : 11));
        FontMetrics fm = g2.getFontMetrics();
        String text = b.getCode();
        int cx = toScreenX(b.getCenterX());
        int bottom = toScreenY(b.getY() + b.getHeight());
        drawHaloText(g2, text, cx - fm.stringWidth(text) / 2, bottom + fm.getAscent() + 2,
                isTarget ? PIN_DARK : LABEL);
        if (zoom >= 1.8) {                   // zoomed in: also show the full English name
            g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
            FontMetrics small = g2.getFontMetrics();
            String name = b.getNameEN().length() > 38 ? b.getNameEN().substring(0, 36) + "..." : b.getNameEN();
            drawHaloText(g2, name, cx - small.stringWidth(name) / 2, bottom + fm.getAscent() + small.getAscent() + 4, LABEL);
        }
    }

    /** Dotted blue walking route, like Google Maps walking directions. */
    private void drawRoute(Graphics2D g2) {
        if (start == null || target == null || start == target || !start.isOnMap() || !target.isOnMap()) {
            return;
        }
        RouteFinder rf = manager.getRouteFinder();
        rf.findRoute(start, target);
        double spacing = 11;          // pixels between dots
        double leftover = 0;
        for (int i = 0; i < rf.getRouteLength() - 1; i++) {
            double x1 = toScreenX(rf.getRouteX(i));
            double y1 = toScreenY(rf.getRouteY(i));
            double x2 = toScreenX(rf.getRouteX(i + 1));
            double y2 = toScreenY(rf.getRouteY(i + 1));
            double length = Math.sqrt((x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1));
            double d = leftover;
            while (d <= length) {
                double t = length == 0 ? 0 : d / length;
                int px = (int) Math.round(x1 + (x2 - x1) * t);
                int py = (int) Math.round(y1 + (y2 - y1) * t);
                g2.setColor(Color.WHITE);
                g2.fillOval(px - 5, py - 5, 10, 10);
                g2.setColor(BLUE);
                g2.fillOval(px - 4, py - 4, 8, 8);
                d = d + spacing;
            }
            leftover = d - length;
        }
    }

    /** Blue "You are here" dot with a light halo. */
    private void drawBlueDot(Graphics2D g2, Building b) {
        int x = toScreenX(b.getCenterX());
        int y = toScreenY(b.getCenterY());
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.18f));
        g2.setColor(BLUE);
        g2.fillOval(x - 20, y - 20, 40, 40);
        g2.setComposite(AlphaComposite.SrcOver);
        g2.setColor(Color.WHITE);
        g2.fillOval(x - 10, y - 10, 20, 20);
        g2.setColor(BLUE);
        g2.fillOval(x - 7, y - 7, 14, 14);
        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        drawHaloText(g2, "You are here", x + 14, y - 10, BLUE);
    }

    /** Red teardrop pin standing on the destination building. */
    private void drawRedPin(Graphics2D g2, Building b) {
        int x = toScreenX(b.getCenterX());
        int tipY = toScreenY(b.getCenterY());
        int r = 11;
        int cy = tipY - 26;
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.25f));
        g2.setColor(Color.BLACK);
        g2.fillOval(x - 6, tipY - 3, 12, 6);                       // shadow on the ground
        g2.setComposite(AlphaComposite.SrcOver);
        Polygon tail = new Polygon(new int[]{x - r + 2, x + r - 2, x}, new int[]{cy + 5, cy + 5, tipY}, 3);
        g2.setColor(PIN_RED);
        g2.fillPolygon(tail);
        g2.fillOval(x - r, cy - r, 2 * r, 2 * r);
        g2.setColor(PIN_DARK);
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawOval(x - r, cy - r, 2 * r, 2 * r);
        g2.fillOval(x - 4, cy - 4, 8, 8);
    }

    /** A card in the middle of the map: "<place> is outside this map". */
    private void drawOutsideNotice(Graphics2D g2) {
        if (outsideName == null) {
            return;
        }
        String line1 = outsideName + " is outside this FSKTM area map";
        String line2 = "Follow the directions below the map.";
        g2.setFont(new Font("SansSerif", Font.BOLD, 13));
        FontMetrics big = g2.getFontMetrics();
        int w = Math.max(big.stringWidth(line1), 220) + 40;
        int h = 58;
        int x = (getWidth() - w) / 2;
        int y = (getHeight() - h) / 2;
        g2.setColor(new Color(0, 0, 0, 40));
        g2.fillRoundRect(x + 2, y + 3, w, h, 14, 14);
        g2.setColor(Color.WHITE);
        g2.fillRoundRect(x, y, w, h, 14, 14);
        g2.setColor(PIN_RED);
        g2.fillOval(x + 14, y + 20, 14, 14);
        g2.setColor(LABEL);
        g2.drawString(line1, x + 36, y + 25);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 12));
        g2.setColor(new Color(0x70, 0x75, 0x7A));
        g2.drawString(line2, x + 36, y + 43);
    }

    private void drawNorthArrow(Graphics2D g2) {
        int x = getWidth() - 25;
        int y = 26;
        g2.setColor(Color.WHITE);
        g2.fillOval(x - 15, y - 15, 30, 30);
        g2.setColor(ROAD_EDGE);
        g2.drawOval(x - 15, y - 15, 30, 30);
        g2.setColor(PIN_RED);
        g2.fillPolygon(new int[]{x - 5, x + 5, x}, new int[]{y + 1, y + 1, y - 11}, 3);
        g2.setColor(new Color(0x9A, 0xA0, 0xA6));
        g2.fillPolygon(new int[]{x - 5, x + 5, x}, new int[]{y + 1, y + 1, y + 11}, 3);
        g2.setFont(new Font("SansSerif", Font.BOLD, 9));
        g2.setColor(LABEL);
        g2.drawString("N", x + 7, y - 6);
    }

    private void drawZoomButtons(Graphics2D g2) {
        int x = zoomButtonX();
        String[] labels = {"+", "-"};
        int[] ys = {ZOOM_IN_Y, ZOOM_OUT_Y};
        for (int i = 0; i < 2; i++) {
            g2.setColor(new Color(0, 0, 0, 30));
            g2.fillRoundRect(x + 1, ys[i] + 2, BUTTON_SIZE, BUTTON_SIZE, 6, 6);
            g2.setColor(Color.WHITE);
            g2.fillRoundRect(x, ys[i], BUTTON_SIZE, BUTTON_SIZE, 6, 6);
            g2.setColor(ROAD_EDGE);
            g2.drawRoundRect(x, ys[i], BUTTON_SIZE, BUTTON_SIZE, 6, 6);
            g2.setColor(LABEL);
            g2.setFont(new Font("SansSerif", Font.BOLD, 18));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(labels[i], x + (BUTTON_SIZE - fm.stringWidth(labels[i])) / 2, ys[i] + 22);
        }
    }

    /** Scale bar: how many pixels are 100 metres at the current zoom. */
    private void drawScaleBar(Graphics2D g2) {
        int metres = zoom >= 2.5 ? 25 : 50;
        int pixels = (int) Math.round(metres / RoomManager.METRES_PER_UNIT * scaleNow());
        int x = 12;
        int y = getHeight() - 24;
        g2.setColor(new Color(255, 255, 255, 200));
        g2.fillRoundRect(x - 4, y - 14, pixels + 40, 22, 6, 6);
        g2.setColor(LABEL);
        g2.setStroke(new BasicStroke(2f));
        g2.drawLine(x, y, x + pixels, y);
        g2.drawLine(x, y - 5, x, y);
        g2.drawLine(x + pixels, y - 5, x + pixels, y);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
        g2.drawString(metres + " m", x + pixels + 5, y + 4);
    }

    private void drawHint(Graphics2D g2) {
        String text = editMode ? "ADMIN: drag a building to move it (saved automatically)"
                : "Scroll to zoom - drag to move - double-click to reset - click a building to see its rooms";
        g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
        FontMetrics fm = g2.getFontMetrics();
        int x = getWidth() - fm.stringWidth(text) - 10;
        int y = getHeight() - 10;
        drawHaloText(g2, text, x, y, editMode ? ADMIN : new Color(0x70, 0x75, 0x7A));
        String note = background == null ? "Campus map (schematic, positions approximate)"
                : "Map data (c) OpenStreetMap contributors";
        drawHaloText(g2, note, x, y - 14, new Color(0x70, 0x75, 0x7A));
    }
}
