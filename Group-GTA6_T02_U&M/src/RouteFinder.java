import java.io.File;
import java.io.FileNotFoundException;
import java.util.Scanner;

/**
 * RouteFinder stores the campus walkways as a small graph (points + paths)
 * and finds the shortest walking route between two buildings with
 * Dijkstra's algorithm, using only plain arrays.
 *
 * File format (data/paths.txt):
 * NODE|id|x|y        a point on a walkway (junction or bend)
 * EDGE|idA|idB       a walkway between two points
 */
public class RouteFinder {
    public static final int MAX_NODES = 80;

    private String[] nodeIds = new String[MAX_NODES];
    private int[] nodeX = new int[MAX_NODES];
    private int[] nodeY = new int[MAX_NODES];
    private int nodeCount = 0;
    /** connected[a][b] is true when there is a walkway between node a and node b. */
    private boolean[][] connected = new boolean[MAX_NODES][MAX_NODES];

    // result of the last route search (map points from start to end)
    private int[] routeX = new int[MAX_NODES + 2];
    private int[] routeY = new int[MAX_NODES + 2];
    private int routeLength = 0;

    public void loadFromFile(String fileName) {
        nodeCount = 0;
        connected = new boolean[MAX_NODES][MAX_NODES];
        try {
            Scanner in = new Scanner(new File(fileName));
            while (in.hasNextLine()) {
                String line = in.nextLine().trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] p = line.split("\\|");
                try {
                    if (p[0].equals("NODE") && p.length == 4 && nodeCount < MAX_NODES) {
                        nodeIds[nodeCount] = p[1].trim();
                        nodeX[nodeCount] = Integer.parseInt(p[2].trim());
                        nodeY[nodeCount] = Integer.parseInt(p[3].trim());
                        nodeCount++;
                    } else if (p[0].equals("EDGE") && p.length == 3) {
                        int a = indexOf(p[1].trim());
                        int b = indexOf(p[2].trim());
                        if (a != -1 && b != -1) {
                            connected[a][b] = true;
                            connected[b][a] = true;
                        }
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Skipped bad path line: " + line);
                }
            }
            in.close();
        } catch (FileNotFoundException e) {
            System.out.println("paths.txt not found - routes will be straight lines.");
        }
    }

    private int indexOf(String id) {
        for (int i = 0; i < nodeCount; i++) {
            if (nodeIds[i].equals(id)) {
                return i;
            }
        }
        return -1;
    }

    public int getNodeCount() { return nodeCount; }
    public int getNodeX(int i) { return nodeX[i]; }
    public int getNodeY(int i) { return nodeY[i]; }
    public boolean isConnected(int a, int b) { return connected[a][b]; }

    private double distance(int x1, int y1, int x2, int y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        return Math.sqrt(dx * dx + dy * dy);
    }

    /** The walkway point closest to a building (where the student joins the path). */
    private int nearestNode(Building b) {
        int best = -1;
        double bestDistance = Double.MAX_VALUE;
        for (int i = 0; i < nodeCount; i++) {
            double d = distance(b.getCenterX(), b.getCenterY(), nodeX[i], nodeY[i]);
            if (d < bestDistance) {
                bestDistance = d;
                best = i;
            }
        }
        return best;
    }

    /**
     * Finds the shortest route from one building to another.
     * Returns the route length in map units; the route points can then be
     * read with getRouteLength(), getRouteX(i), getRouteY(i).
     */
    public double findRoute(Building from, Building to) {
        routeLength = 0;
        int start = nearestNode(from);
        int end = nearestNode(to);
        if (start == -1 || end == -1) {        // no paths loaded: straight line
            addPoint(from.getCenterX(), from.getCenterY());
            addPoint(to.getCenterX(), to.getCenterY());
            return distance(from.getCenterX(), from.getCenterY(), to.getCenterX(), to.getCenterY());
        }

        // ---- Dijkstra: dist[i] = shortest known distance from start to node i
        double[] dist = new double[nodeCount];
        int[] previous = new int[nodeCount];
        boolean[] done = new boolean[nodeCount];
        for (int i = 0; i < nodeCount; i++) {
            dist[i] = Double.MAX_VALUE;
            previous[i] = -1;
        }
        dist[start] = 0;
        for (int round = 0; round < nodeCount; round++) {
            int current = -1;                          // closest node not finished yet
            for (int i = 0; i < nodeCount; i++) {
                if (!done[i] && dist[i] != Double.MAX_VALUE && (current == -1 || dist[i] < dist[current])) {
                    current = i;
                }
            }
            if (current == -1 || current == end) {
                break;
            }
            done[current] = true;
            for (int next = 0; next < nodeCount; next++) {
                if (connected[current][next] && !done[next]) {
                    double newDist = dist[current]
                            + distance(nodeX[current], nodeY[current], nodeX[next], nodeY[next]);
                    if (newDist < dist[next]) {
                        dist[next] = newDist;
                        previous[next] = current;
                    }
                }
            }
        }

        if (dist[end] == Double.MAX_VALUE) {          // paths not connected: straight line
            addPoint(from.getCenterX(), from.getCenterY());
            addPoint(to.getCenterX(), to.getCenterY());
            return distance(from.getCenterX(), from.getCenterY(), to.getCenterX(), to.getCenterY());
        }

        // ---- walk back from end to start using previous[], then reverse into the route
        int[] backwards = new int[nodeCount];
        int count = 0;
        int node = end;
        while (node != -1) {
            backwards[count] = node;
            count++;
            node = previous[node];
        }
        addPoint(from.getCenterX(), from.getCenterY());
        for (int i = count - 1; i >= 0; i--) {
            addPoint(nodeX[backwards[i]], nodeY[backwards[i]]);
        }
        addPoint(to.getCenterX(), to.getCenterY());

        double total = 0;
        for (int i = 0; i < routeLength - 1; i++) {
            total = total + distance(routeX[i], routeY[i], routeX[i + 1], routeY[i + 1]);
        }
        return total;
    }

    private void addPoint(int x, int y) {
        routeX[routeLength] = x;
        routeY[routeLength] = y;
        routeLength++;
    }

    public int getRouteLength() { return routeLength; }
    public int getRouteX(int i) { return routeX[i]; }
    public int getRouteY(int i) { return routeY[i]; }
}
