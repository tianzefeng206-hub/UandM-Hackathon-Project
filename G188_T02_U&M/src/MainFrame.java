import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * MainFrame is the app window. A CardLayout switches between the login screen
 * and the app. Inside the app, a second CardLayout switches between the feature
 * screens (Home, Calendar, Visa Guide, Handbook, Campus Map, AI Assistant)
 * when the user clicks the buttons in the top bar.
 */
public class MainFrame extends JFrame {
    public static final String HOME = "Home";
    public static final String CALENDAR = "Calendar";
    public static final String VISA = "Visa Guide";
    public static final String HANDBOOK = "Handbook";
    public static final String MAP = "Campus Map";
    public static final String AI = "AI Assistant";
    private static final String[] PAGES = {HOME, CALENDAR, VISA, HANDBOOK, MAP, AI};

    private AppData app;
    private User currentUser;

    private CardLayout rootCards = new CardLayout();
    private JPanel root = new JPanel(rootCards);
    private LoginPanel loginPanel;
    private CardLayout pageCards = new CardLayout();
    private JPanel pages = new JPanel(pageCards);
    private JButton[] navButtons = new JButton[PAGES.length];
    private int activePage = -1;
    private JLabel userLabel = new JLabel();

    // feature screens (created again at every login, for that user)
    private HomePanel homePanel;
    private CalendarPanel calendarPanel;
    private VisaPanel visaPanel;
    private HandbookPanel handbookPanel;
    private RoomFinderPanel mapPanel;
    private AIPanel aiPanel;

    public MainFrame(AppData app) {
        super("U&M - FSKTM");
        this.app = app;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1100, 720));
        setSize(1240, 800);
        setLocationRelativeTo(null);

        loginPanel = new LoginPanel(this, app.users);
        JPanel appArea = new JPanel(new BorderLayout());
        appArea.add(buildTopBar(), BorderLayout.NORTH);
        appArea.add(pages, BorderLayout.CENTER);
        root.add(loginPanel, "LOGIN");
        root.add(appArea, "APP");
        setContentPane(root);
        rootCards.show(root, "LOGIN");
    }

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(UITheme.TEAL);
        bar.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        JLabel name = new JLabel("U&M");
        name.setFont(new Font("SansSerif", Font.BOLD, 17));
        name.setForeground(Color.WHITE);
        bar.add(name, BorderLayout.WEST);

        JPanel nav = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
        nav.setOpaque(false);
        for (int i = 0; i < PAGES.length; i++) {
            final String page = PAGES[i];
            final int index = i;
            JButton b = new JButton(page);
            b.setFont(new Font("SansSerif", Font.BOLD, 12));
            b.setFocusPainted(false);
            b.setOpaque(true);
            b.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
            b.addActionListener(e -> showPage(page));
            b.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    if (activePage != index) {
                        b.setBackground(UITheme.TEAL);
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    if (activePage != index) {
                        b.setBackground(UITheme.TEAL_DARK);
                    }
                }
            });
            navButtons[i] = b;
            nav.add(b);
        }
        bar.add(nav, BorderLayout.CENTER);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        userLabel.setForeground(Color.WHITE);
        userLabel.setFont(UITheme.BODY);
        JButton logout = new JButton("Log out");
        logout.setFont(new Font("SansSerif", Font.BOLD, 12));
        logout.setFocusPainted(false);
        logout.addActionListener(e -> logout());
        right.add(userLabel);
        right.add(logout);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    /** Called by LoginPanel after a successful login: builds the screens for this user. */
    public void loginAs(User user) {
        currentUser = user;
        userLabel.setText(user.getFullName() + " (" + user.getRole() + ")");
        pages.removeAll();
        homePanel = new HomePanel(this, app, user);
        calendarPanel = new CalendarPanel(this, app, user);
        visaPanel = new VisaPanel(this, app, user);
        handbookPanel = new HandbookPanel(this, app, user);
        SavedPlaces saved = new SavedPlaces(AppData.DATA_FOLDER, user.getUsername());
        saved.load();
        mapPanel = new RoomFinderPanel(app.rooms, app.handbooks, saved, AppData.DATA_FOLDER);
        mapPanel.setAdminMode(user.isAdmin());
        aiPanel = new AIPanel(app, user);
        pages.add(homePanel, HOME);
        pages.add(calendarPanel, CALENDAR);
        pages.add(visaPanel, VISA);
        pages.add(handbookPanel, HANDBOOK);
        pages.add(mapPanel, MAP);
        pages.add(aiPanel, AI);
        rootCards.show(root, "APP");
        showPage(HOME);
    }

    public void logout() {
        currentUser = null;
        activePage = -1;
        pages.removeAll();
        loginPanel.reset();
        rootCards.show(root, "LOGIN");
    }

    /** Shows one feature screen and highlights its button in the top bar. */
    public void showPage(String page) {
        if (currentUser == null) {
            return;
        }
        if (page.equals(HOME)) {
            homePanel.refresh();
        } else if (page.equals(CALENDAR)) {
            calendarPanel.refresh();
        } else if (page.equals(VISA)) {
            visaPanel.refresh();
        }
        for (int i = 0; i < PAGES.length; i++) {
            boolean active = PAGES[i].equals(page);
            if (active) {
                activePage = i;
            }
            navButtons[i].setBackground(active ? Color.WHITE : UITheme.TEAL_DARK);
            navButtons[i].setForeground(active ? UITheme.TEAL : Color.WHITE);
        }
        pageCards.show(pages, page);
    }

    /** Opens the Campus Map and searches a room (used by the Calendar "Show on Map" button). */
    public void showOnMap(String location) {
        showPage(MAP);
        mapPanel.searchFor(location);
    }

    /** Opens the AI Assistant and asks a question (used by "Ask AI" buttons on other screens). */
    public void askAI(String question) {
        showPage(AI);
        aiPanel.ask(question);
    }
}
