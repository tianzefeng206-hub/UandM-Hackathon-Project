import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * RoomFinderPanel is the whole "Campus Map" screen for FSKTM students:
 * bilingual room search with typo suggestions, recent / saved rooms, campus map
 * with shortest walking route, numbered directions, accessibility info
 * and report export. (Handbooks live on their own Handbook screen.)
 * Admin mode adds: add / edit / delete rooms, add / edit / delete / drag
 * buildings on the map.
 *
 * Member A plugs this panel into MainFrame and calls setAdminMode(...).
 */
public class RoomFinderPanel extends JPanel {
    private static final String[] TRY_SEARCHES = {"DK1", "MM3", "BK2", "Kafe"};
    private static final String[] ACCESS_OPTIONS = {"Lift available", "Step-free", "Stairs only", "Check on site"};
    private static final Font HEADING_FONT = new Font("SansSerif", Font.BOLD, 14);
    private static final Font BODY_FONT = new Font("SansSerif", Font.PLAIN, 13);
    private static final Font SMALL_FONT = new Font("SansSerif", Font.PLAIN, 11);
    private static final Color MUTED = new Color(0x5F, 0x6B, 0x69);
    private static final Color LINE = new Color(0xC8, 0xCF, 0xCD);

    private RoomManager manager;
    private HandbookManager handbooks;
    private SavedPlaces saved;
    private boolean adminMode = false;
    private Room[] currentResults = new Room[0];
    private Room selectedRoom = null;

    // search area
    private JTextField searchField = new JTextField();
    private JPanel recentRow = chipRow();
    private JPanel savedRow = chipRow();
    private JLabel messageLabel = new JLabel(" ");
    private JList<String> resultList = new JList<String>();
    // map + details
    private MapPanel mapPanel;
    private JComboBox<String> startBox = new JComboBox<String>();
    private Building[] startChoices = new Building[RoomManager.MAX_BUILDINGS];   // on-map places in startBox
    private int startChoiceCount = 0;
    private JLabel roomTitleLabel = new JLabel("Search for a room to begin");
    private JLabel roomMalayLabel = new JLabel(" ");
    private JLabel facultyLabel = new JLabel(" ");
    private JLabel facultyMalayLabel = new JLabel(" ");
    private JLabel levelLabel = new JLabel(" ");
    private JTextArea stepsArea = new JTextArea(3, 30);
    private JLabel walkLabel = new JLabel(" ");
    private JButton favouriteButton = createButton("Save", false);
    // admin
    private JPanel adminPanel = new JPanel(new GridLayout(3, 1, 0, 5));

    public RoomFinderPanel(RoomManager manager, HandbookManager handbooks, SavedPlaces saved, String dataFolder) {
        this.manager = manager;
        this.handbooks = handbooks;
        this.saved = saved;
        this.mapPanel = new MapPanel(manager, this, dataFolder);

        setLayout(new BorderLayout(14, 14));
        setBackground(MapPanel.CREAM);
        setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        add(buildHeader(), BorderLayout.NORTH);
        add(buildLeftColumn(), BorderLayout.WEST);
        add(buildRightColumn(), BorderLayout.CENTER);

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { runSearch(); }
            @Override
            public void removeUpdate(DocumentEvent e) { runSearch(); }
            @Override
            public void changedUpdate(DocumentEvent e) { runSearch(); }
        });
        searchField.addActionListener(e -> rememberSelected());   // Enter key

        refreshStartBox("FSKTM-B");
        refreshChips();
        setAdminMode(false);
        showMessage("Type in English or Bahasa Melayu, e.g. \"Dewan Kuliah 1\" or \"Makmal Mikro 3\".");
    }

    // =================================================================== layout

    private JPanel buildHeader() {
        JPanel header = new JPanel(new GridLayout(2, 1));
        header.setOpaque(false);
        JLabel title = new JLabel("Campus Map");
        title.setFont(new Font("SansSerif", Font.BOLD, 20));
        title.setForeground(MapPanel.TEAL);
        JLabel subtitle = new JLabel("FSKTM, Universiti Malaya  -  find any room in English or Bahasa Melayu");
        subtitle.setFont(BODY_FONT);
        subtitle.setForeground(MUTED);
        header.add(title);
        header.add(subtitle);
        return header;
    }

    private JPanel buildLeftColumn() {
        JPanel left = new JPanel(new BorderLayout(0, 8));
        left.setOpaque(false);
        left.setPreferredSize(new Dimension(350, 600));

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setOpaque(false);
        top.add(leftAligned(heading("Room Search / Cari Bilik")));
        top.add(Box.createVerticalStrut(6));
        searchField.setFont(new Font("SansSerif", Font.PLAIN, 15));
        searchField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        searchField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE, 1, true), BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        top.add(leftAligned(searchField));
        top.add(Box.createVerticalStrut(6));
        top.add(leftAligned(recentRow));
        top.add(Box.createVerticalStrut(3));
        top.add(leftAligned(savedRow));
        top.add(Box.createVerticalStrut(5));
        messageLabel.setFont(new Font("SansSerif", Font.ITALIC, 12));
        messageLabel.setForeground(MUTED);
        top.add(leftAligned(messageLabel));
        left.add(top, BorderLayout.NORTH);

        resultList.setFont(BODY_FONT);
        resultList.setFixedCellHeight(30);
        resultList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        resultList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int index = resultList.getSelectedIndex();
                if (index >= 0 && index < currentResults.length) {
                    showRoom(currentResults[index]);
                }
            }
        });
        resultList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) { rememberSelected(); }
        });
        JScrollPane scroll = new JScrollPane(resultList);
        scroll.setBorder(BorderFactory.createLineBorder(LINE, 1, true));
        left.add(scroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel();
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.setOpaque(false);
        adminPanel.setOpaque(false);
        adminPanel.add(buttonRow("Rooms:", new String[]{"Add", "Edit", "Delete"},
                new Runnable[]{this::addRoom, this::editRoom, this::deleteRoom}));
        adminPanel.add(buttonRow("Map:", new String[]{"Add Place", "Edit Place", "Delete Place"},
                new Runnable[]{this::addBuilding, this::editBuilding, this::deleteBuilding}));
        JLabel dragHint = new JLabel("Drag a building on the map to move it.");
        dragHint.setFont(SMALL_FONT);
        dragHint.setForeground(new Color(0xB0, 0x40, 0x20));
        adminPanel.add(dragHint);
        adminPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
        bottom.add(leftAligned(adminPanel));
        bottom.add(Box.createVerticalStrut(8));
        JPanel exportRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        exportRow.setOpaque(false);
        exportRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        JButton exportButton = createButton("Export Report", false);
        exportButton.addActionListener(e -> exportReport());
        exportRow.add(exportButton);
        bottom.add(leftAligned(exportRow));
        left.add(bottom, BorderLayout.SOUTH);
        return left;
    }

    private JPanel buttonRow(String label, String[] texts, Runnable[] actions) {
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setFont(new Font("SansSerif", Font.BOLD, 12));
        l.setPreferredSize(new Dimension(52, 26));
        row.add(l, BorderLayout.WEST);
        JPanel buttons = new JPanel(new GridLayout(1, texts.length, 5, 0));
        buttons.setOpaque(false);
        for (int i = 0; i < texts.length; i++) {
            JButton b = createButton(texts[i], i == 0);
            final Runnable action = actions[i];
            b.addActionListener(e -> action.run());
            buttons.add(b);
        }
        row.add(buttons, BorderLayout.CENTER);
        return row;
    }

    private JPanel buildRightColumn() {
        JPanel right = new JPanel(new BorderLayout(0, 10));
        right.setOpaque(false);

        startBox.setFont(BODY_FONT);
        startBox.addActionListener(e -> {
            Building b = selectedStart();
            if (b != null) {
                mapPanel.setStart(b);
                updateWalkEstimate();
            }
        });
        JPanel fromRow = new JPanel(new BorderLayout(8, 0));
        fromRow.setOpaque(false);
        JLabel fromLabel = new JLabel("I am at / Saya di:");
        fromLabel.setFont(BODY_FONT);
        fromRow.add(fromLabel, BorderLayout.WEST);
        fromRow.add(startBox, BorderLayout.CENTER);
        right.add(fromRow, BorderLayout.NORTH);

        JPanel mapCard = card();
        mapCard.setLayout(new BorderLayout());
        mapCard.add(mapPanel, BorderLayout.CENTER);
        right.add(mapCard, BorderLayout.CENTER);

        JPanel info = card();
        info.setLayout(new BorderLayout(10, 0));
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        roomTitleLabel.setFont(new Font("SansSerif", Font.BOLD, 18));
        roomMalayLabel.setFont(new Font("SansSerif", Font.ITALIC, 13));
        roomMalayLabel.setForeground(MUTED);
        facultyLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        facultyLabel.setForeground(MapPanel.TEAL);
        facultyMalayLabel.setFont(BODY_FONT);
        facultyMalayLabel.setForeground(MUTED);
        levelLabel.setFont(BODY_FONT);
        stepsArea.setFont(BODY_FONT);
        stepsArea.setLineWrap(true);
        stepsArea.setWrapStyleWord(true);
        stepsArea.setEditable(false);
        stepsArea.setOpaque(false);
        walkLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        text.add(leftAligned(roomTitleLabel));
        text.add(leftAligned(roomMalayLabel));
        text.add(Box.createVerticalStrut(5));
        text.add(leftAligned(facultyLabel));
        text.add(leftAligned(facultyMalayLabel));
        text.add(leftAligned(levelLabel));
        text.add(Box.createVerticalStrut(4));
        text.add(leftAligned(stepsArea));
        text.add(Box.createVerticalStrut(4));
        text.add(leftAligned(walkLabel));
        info.add(text, BorderLayout.CENTER);
        favouriteButton.addActionListener(e -> toggleFavourite());
        favouriteButton.setVisible(false);
        JPanel favHolder = new JPanel(new BorderLayout());
        favHolder.setOpaque(false);
        favHolder.add(favouriteButton, BorderLayout.NORTH);
        info.add(favHolder, BorderLayout.EAST);
        right.add(info, BorderLayout.SOUTH);
        return right;
    }

    // =================================================================== search

    /** Puts text in the search box (chips and map clicks); the search runs automatically. */
    public void searchFor(String text) {
        searchField.setText(text);
    }

    private void runSearch() {
        String keyword = searchField.getText();
        if (keyword.trim().isEmpty()) {
            setResults(new Room[0]);
            showMessage("Type in English or Bahasa Melayu, e.g. \"Dewan Kuliah 1\" or \"Makmal Mikro 3\".");
            return;
        }
        try {
            Room[] found = manager.search(keyword);
            if (found.length > 0) {
                setResults(found);
                showMessage(found.length + " result(s) found.");
                resultList.setSelectedIndex(0);
                return;
            }
            // nothing found: try to fix a typo ("Did you mean ...?")
            String suggestion = manager.suggest(keyword);
            if (suggestion != null) {
                Room[] fixed = manager.search(suggestion);
                if (fixed.length > 0) {
                    setResults(fixed);
                    showMessage("No match for \"" + keyword.trim() + "\". Did you mean \"" + suggestion + "\"?");
                    resultList.setSelectedIndex(0);
                    return;
                }
            }
            setResults(new Room[0]);
            showMessage("No room found for \"" + keyword.trim() + "\". Try another English or Malay name.");
        } catch (InvalidInputException e) {
            setResults(new Room[0]);
            showMessage(e.getMessage());
        }
    }

    private void setResults(Room[] results) {
        currentResults = results;
        String[] labels = new String[results.length];
        for (int i = 0; i < results.length; i++) {
            labels[i] = results[i].getListLabel();
        }
        resultList.setListData(labels);
        if (results.length == 0) {
            clearDetails();
        }
    }

    /** Adds the selected room to "Recent" (when the student clicks it or presses Enter). */
    private void rememberSelected() {
        if (selectedRoom != null) {
            saved.addRecent(selectedRoom.getId());
            refreshChips();
        }
    }

    // =================================================================== recent + saved chips

    private void refreshChips() {
        recentRow.removeAll();
        if (saved.getRecentCount() > 0) {
            recentRow.add(chipLabel("Recent:"));
            for (int i = 0; i < saved.getRecentCount(); i++) {
                recentRow.add(chip(saved.getRecent(i)));
            }
        } else {
            recentRow.add(chipLabel("Try:"));
            for (int i = 0; i < TRY_SEARCHES.length; i++) {
                recentRow.add(chip(TRY_SEARCHES[i]));
            }
        }
        savedRow.removeAll();
        savedRow.setVisible(saved.getFavouriteCount() > 0);
        if (saved.getFavouriteCount() > 0) {
            savedRow.add(chipLabel("Saved:"));
            for (int i = 0; i < saved.getFavouriteCount(); i++) {
                savedRow.add(chip(saved.getFavourite(i)));
            }
        }
        recentRow.revalidate();
        recentRow.repaint();
        savedRow.revalidate();
        savedRow.repaint();
    }

    private JButton chip(String text) {
        JButton b = createButton(text, false);
        b.setFont(new Font("SansSerif", Font.BOLD, 11));
        b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE, 1, true),
                BorderFactory.createEmptyBorder(3, 7, 3, 7)));
        b.addActionListener(e -> searchFor(text));
        return b;
    }

    private JLabel chipLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(SMALL_FONT);
        l.setForeground(MUTED);
        l.setPreferredSize(new Dimension(48, 22));
        return l;
    }

    private static JPanel chipRow() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        return row;
    }

    private void toggleFavourite() {
        if (selectedRoom == null) {
            return;
        }
        try {
            saved.toggleFavourite(selectedRoom.getId());
            updateFavouriteButton();
            refreshChips();
        } catch (InvalidInputException e) {
            showError(e.getMessage());
        }
    }

    private void updateFavouriteButton() {
        favouriteButton.setVisible(selectedRoom != null);
        if (selectedRoom != null) {
            favouriteButton.setText(saved.isFavourite(selectedRoom.getId()) ? "Saved" : "Save");
        }
    }

    // =================================================================== details

    private void showRoom(Room room) {
        selectedRoom = room;
        Building b = manager.findBuilding(room.getBuildingCode());
        mapPanel.setTarget(b != null && b.isOnMap() ? b : null);
        mapPanel.setOutsideNotice(b != null && !b.isOnMap() ? b.getNameEN() : null);
        roomTitleLabel.setText(room.getNameEN() + "  (" + room.getId() + ")");
        roomMalayLabel.setText(room.getNameMS());
        if (b != null) {
            facultyLabel.setText((b.isFaculty() ? "Faculty: " : "Building: ") + b.getNameEN() + "  [" + b.getCode() + "]");
            facultyMalayLabel.setText((b.isFaculty() ? "Fakulti: " : "Bangunan: ") + b.getNameMS());
        } else {
            facultyLabel.setText("Building: " + room.getBuildingCode() + " (not on map)");
            facultyMalayLabel.setText(" ");
        }
        levelLabel.setText("Level / Aras: " + room.getFloor() + "      Access / Akses: " + room.getAccess());
        stepsArea.setText(room.getNumberedSteps());
        updateWalkEstimate();
        updateFavouriteButton();
    }

    private void updateWalkEstimate() {
        if (selectedRoom == null) {
            walkLabel.setText(" ");
            return;
        }
        Building target = manager.findBuilding(selectedRoom.getBuildingCode());
        Building start = selectedStart();
        if (target == null || start == null) {
            walkLabel.setText(" ");
        } else if (!target.isOnMap()) {
            walkLabel.setText("This place is outside the FSKTM area map - follow the directions above.");
        } else if (start == target) {
            walkLabel.setText("You are already in this building - follow the steps above.");
        } else {
            int metres = manager.routeMetres(start, target);
            walkLabel.setText("About " + manager.estimateMinutes(metres) + " min walk  -  ~" + metres
                    + " m from " + start.getCode() + " along the walkway (estimate)");
        }
    }

    private void clearDetails() {
        selectedRoom = null;
        mapPanel.setTarget(null);
        mapPanel.setOutsideNotice(null);
        roomTitleLabel.setText("Search for a room to begin");
        roomMalayLabel.setText(" ");
        facultyLabel.setText(" ");
        facultyMalayLabel.setText(" ");
        levelLabel.setText(" ");
        stepsArea.setText("");
        walkLabel.setText(" ");
        updateFavouriteButton();
    }

    private Building selectedStart() {
        int index = startBox.getSelectedIndex();
        return (index >= 0 && index < startChoiceCount) ? startChoices[index] : null;
    }

    /** Rebuilds the "I am at" list (after buildings change), keeping the chosen building if possible. */
    private void refreshStartBox(String preferredCode) {
        startChoiceCount = 0;
        int selectIndex = 0;
        for (int i = 0; i < manager.getBuildingCount(); i++) {
            Building b = manager.getBuilding(i);
            if (b.isOnMap()) {                       // you can only start from a place on the map
                if (preferredCode != null && b.getCode().equalsIgnoreCase(preferredCode)) {
                    selectIndex = startChoiceCount;
                }
                startChoices[startChoiceCount] = b;
                startChoiceCount++;
            }
        }
        startBox.removeAllItems();
        for (int i = 0; i < startChoiceCount; i++) {
            startBox.addItem(startChoices[i].getCode() + " - " + startChoices[i].getNameEN());
        }
        if (startChoiceCount > 0) {
            startBox.setSelectedIndex(selectIndex);
            mapPanel.setStart(startChoices[selectIndex]);
        }
    }

    /** Called by MapPanel after Admin moves a building. */
    public void mapChanged() {
        updateWalkEstimate();
        mapPanel.repaint();
    }

    // =================================================================== admin mode

    public void setAdminMode(boolean admin) {
        adminMode = admin;
        adminPanel.setVisible(admin);
        mapPanel.setEditMode(admin);
        revalidate();
        repaint();
    }

    public boolean isAdminMode() { return adminMode; }

    // ---------- rooms

    private void addRoom() {
        Room room = showRoomForm(null);
        if (room == null) {
            return;
        }
        try {
            manager.addRoom(room);
            showInfo("Room " + room.getId() + " added and saved.");
            searchFor(room.getId());
        } catch (InvalidInputException e) {
            showError(e.getMessage());
        }
    }

    private void editRoom() {
        if (selectedRoom == null) {
            showError("Please search and select a room first.");
            return;
        }
        String oldId = selectedRoom.getId();
        Room room = showRoomForm(selectedRoom);
        if (room == null) {
            return;
        }
        try {
            manager.updateRoom(oldId, room);
            if (!oldId.equalsIgnoreCase(room.getId())) {
                saved.forget(oldId);
                refreshChips();
            }
            showInfo("Room " + room.getId() + " updated and saved.");
            searchFor(room.getId());
            runSearch();
        } catch (InvalidInputException e) {
            showError(e.getMessage());
        }
    }

    private void deleteRoom() {
        if (selectedRoom == null) {
            showError("Please search and select a room first.");
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this, "Delete " + selectedRoom.getId() + " - "
                + selectedRoom.getNameEN() + "?", "Confirm delete", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            String id = selectedRoom.getId();
            manager.deleteRoom(id);
            saved.forget(id);
            refreshChips();
            showInfo("Room deleted.");
            runSearch();
        } catch (InvalidInputException e) {
            showError(e.getMessage());
        }
    }

    /** Pop-up form for adding/editing a room; returns null on Cancel. Each direction step is one line. */
    private Room showRoomForm(Room existing) {
        JTextField idField = new JTextField(existing == null ? "" : existing.getId());
        JTextField nameEnField = new JTextField(existing == null ? "" : existing.getNameEN());
        JTextField nameMsField = new JTextField(existing == null ? "" : existing.getNameMS());
        JTextField aliasField = new JTextField(existing == null ? "" : existing.getAliasText());
        JTextField floorField = new JTextField(existing == null ? "" : existing.getFloor());
        JComboBox<String> accessBox = new JComboBox<String>(ACCESS_OPTIONS);
        accessBox.setEditable(true);
        if (existing != null) {
            accessBox.setSelectedItem(existing.getAccess());
        }
        JComboBox<String> buildingBox = new JComboBox<String>(buildingCodes());
        if (existing != null) {
            buildingBox.setSelectedItem(existing.getBuildingCode());
        }
        JTextArea stepsField = new JTextArea(existing == null ? "" : existing.getStepsText().replace(";", "\n"), 4, 28);
        stepsField.setLineWrap(true);

        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel("Room ID:"));
        form.add(idField);
        form.add(new JLabel("English name:"));
        form.add(nameEnField);
        form.add(new JLabel("Malay name:"));
        form.add(nameMsField);
        form.add(new JLabel("Aliases (separate with ;):"));
        form.add(aliasField);
        form.add(new JLabel("Building:"));
        form.add(buildingBox);
        form.add(new JLabel("Level:"));
        form.add(floorField);
        form.add(new JLabel("Access:"));
        form.add(accessBox);
        JPanel wrapper = new JPanel(new BorderLayout(0, 6));
        wrapper.add(form, BorderLayout.NORTH);
        wrapper.add(new JLabel("Directions - one step per line:"), BorderLayout.CENTER);
        wrapper.add(new JScrollPane(stepsField), BorderLayout.SOUTH);

        int result = JOptionPane.showConfirmDialog(this, wrapper,
                existing == null ? "Add Room" : "Edit Room", JOptionPane.OK_CANCEL_OPTION);
        if (result != JOptionPane.OK_OPTION) {
            return null;
        }
        String building = buildingBox.getSelectedItem() == null ? "" : buildingBox.getSelectedItem().toString();
        String access = accessBox.getSelectedItem() == null ? "" : accessBox.getSelectedItem().toString().trim();
        return new Room(idField.getText().trim(), nameEnField.getText().trim(), nameMsField.getText().trim(),
                RoomManager.splitList(aliasField.getText()), building, floorField.getText().trim(),
                access.isEmpty() ? "Check on site" : access,
                RoomManager.splitList(stepsField.getText().replace('\n', ';')));
    }

    private String[] buildingCodes() {
        String[] codes = new String[manager.getBuildingCount()];
        for (int i = 0; i < codes.length; i++) {
            codes[i] = manager.getBuilding(i).getCode();
        }
        return codes;
    }

    // ---------- buildings (map)

    private void addBuilding() {
        Building b = showBuildingForm(null);
        if (b == null) {
            return;
        }
        try {
            manager.addBuilding(b);
            refreshStartBox(currentStartCode());
            mapPanel.repaint();
            showInfo(b.isOnMap() ? "Place " + b.getCode() + " added. Drag it on the map to the right position."
                    : "Place " + b.getCode() + " added (outside the map).");
        } catch (InvalidInputException e) {
            showError(e.getMessage());
        }
    }

    private void editBuilding() {
        Building old = chooseBuilding("Edit which place?");
        if (old == null) {
            return;
        }
        Building b = showBuildingForm(old);
        if (b == null) {
            return;
        }
        try {
            manager.updateBuilding(old.getCode(), b);
            refreshStartBox(currentStartCode());
            runSearch();
            mapPanel.repaint();
            showInfo("Place " + b.getCode() + " updated and saved.");
        } catch (InvalidInputException e) {
            showError(e.getMessage());
        }
    }

    private void deleteBuilding() {
        Building b = chooseBuilding("Delete which place?");
        if (b == null) {
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this, "Delete " + b.getCode() + " - " + b.getNameEN() + "?",
                "Confirm delete", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            manager.deleteBuilding(b.getCode());
            refreshStartBox(currentStartCode());
            runSearch();
            mapPanel.repaint();
            showInfo("Place deleted.");
        } catch (InvalidInputException e) {
            showError(e.getMessage());
        }
    }

    private String currentStartCode() {
        Building b = selectedStart();
        return b == null ? null : b.getCode();
    }

    private Building chooseBuilding(String question) {
        String[] codes = buildingCodes();
        if (codes.length == 0) {
            showError("There are no places on the map yet.");
            return null;
        }
        Object choice = JOptionPane.showInputDialog(this, question, "Choose place",
                JOptionPane.QUESTION_MESSAGE, null, codes, codes[0]);
        return choice == null ? null : manager.findBuilding(choice.toString());
    }

    /** Form for a building; returns null on Cancel or when a number is not valid. */
    private Building showBuildingForm(Building existing) {
        JTextField codeField = new JTextField(existing == null ? "" : existing.getCode());
        JTextField nameEnField = new JTextField(existing == null ? "" : existing.getNameEN());
        JTextField nameMsField = new JTextField(existing == null ? "" : existing.getNameMS());
        JComboBox<String> typeBox = new JComboBox<String>(new String[]{"Faculty", "Facility"});
        if (existing != null) {
            typeBox.setSelectedItem(existing.isFaculty() ? "Faculty" : "Facility");
        }
        javax.swing.JCheckBox onMapBox = new javax.swing.JCheckBox("Show on the map",
                existing == null || existing.isOnMap());
        JTextField widthField = new JTextField(existing == null ? "60" : "" + existing.getWidth());
        JTextField heightField = new JTextField(existing == null ? "30" : "" + existing.getHeight());

        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel("Code (no spaces):"));
        form.add(codeField);
        form.add(new JLabel("English name:"));
        form.add(nameEnField);
        form.add(new JLabel("Malay name:"));
        form.add(nameMsField);
        form.add(new JLabel("Type:"));
        form.add(typeBox);
        form.add(new JLabel("On map:"));
        form.add(onMapBox);
        form.add(new JLabel("Width on map (20-200):"));
        form.add(widthField);
        form.add(new JLabel("Height on map (15-150):"));
        form.add(heightField);

        int result = JOptionPane.showConfirmDialog(this, form,
                existing == null ? "Add Place" : "Edit Place", JOptionPane.OK_CANCEL_OPTION);
        if (result != JOptionPane.OK_OPTION) {
            return null;
        }
        try {
            int w = Integer.parseInt(widthField.getText().trim());
            int h = Integer.parseInt(heightField.getText().trim());
            int x = existing == null ? (MapPanel.MAP_W - w) / 2 : existing.getX();
            int y = existing == null ? (MapPanel.MAP_H - h) / 2 : existing.getY();
            return new Building(codeField.getText().trim(), nameEnField.getText().trim(),
                    nameMsField.getText().trim(), typeBox.getSelectedItem().toString(),
                    onMapBox.isSelected(), x, y, w, h);
        } catch (NumberFormatException e) {
            showError("Width and height must be whole numbers.");
            return null;
        }
    }

    // =================================================================== report

    private void exportReport() {
        try {
            String path = ReportGenerator.exportRoomDirectory(manager, handbooks, "reports");
            showInfo("Report saved to:\n" + path);
        } catch (IOException e) {
            showError("Could not save the report: " + e.getMessage());
        }
    }

    // =================================================================== helpers

    private void showMessage(String text) { messageLabel.setText(text); }

    private void showInfo(String text) {
        JOptionPane.showMessageDialog(this, text, "Campus Map", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showError(String text) {
        JOptionPane.showMessageDialog(this, text, "Invalid input", JOptionPane.ERROR_MESSAGE);
    }

    private static JLabel heading(String text) {
        JLabel label = new JLabel(text);
        label.setFont(HEADING_FONT);
        return label;
    }

    private static JPanel card() {
        JPanel card = new JPanel();
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xDD, 0xE2, 0xE0), 1, true),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        return card;
    }

    private static <T extends Component> T leftAligned(T component) {
        if (component instanceof JComponent) {
            ((JComponent) component).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        return component;
    }

    /** Flat button: filled teal (primary) or white with a border; both give hover feedback.
     *  Also used by UITheme.button on every screen. */
    public static JButton createButton(String text, boolean primary) {
        final JButton button = new JButton(text);
        button.setFont(new Font("SansSerif", Font.BOLD, 12));
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        final Color idle = primary ? MapPanel.TEAL : Color.WHITE;
        final Color hover = primary ? UITheme.TEAL_DARK : new Color(0xE4, 0xEC, 0xEA);
        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (button.isEnabled()) {
                    button.setBackground(hover);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (button.isEnabled()) {
                    button.setBackground(idle);
                }
            }
        });
        if (primary) {
            button.setBackground(MapPanel.TEAL);
            button.setForeground(Color.WHITE);
            button.setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
        } else {
            button.setBackground(Color.WHITE);
            button.setForeground(MapPanel.TEAL);
            button.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE, 1, true),
                    BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        }
        return button;
    }
}
