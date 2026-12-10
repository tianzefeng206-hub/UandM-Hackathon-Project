import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

/**
 * UITheme keeps the colours, fonts and small helper methods shared by every screen,
 * so the whole app has the same look as the Campus Map.
 */
public class UITheme {
    public static final Color TEAL = MapPanel.TEAL;
    public static final Color TEAL_DARK = new Color(0x16, 0x37, 0x3B);
    public static final Color CREAM = MapPanel.CREAM;
    public static final Color MUTED = new Color(0x5F, 0x6B, 0x69);
    public static final Color LINE = new Color(0xC8, 0xCF, 0xCD);
    public static final Color CARD_LINE = new Color(0xDD, 0xE2, 0xE0);
    public static final Color RED = new Color(0xC6, 0x28, 0x28);
    public static final Color ORANGE = new Color(0xE0, 0x7B, 0x00);
    public static final Color GREEN = new Color(0x2E, 0x7D, 0x32);
    public static final Color BLUE = new Color(0x1A, 0x73, 0xE8);

    public static final Font TITLE = new Font("SansSerif", Font.BOLD, 22);
    public static final Font HEADING = new Font("SansSerif", Font.BOLD, 15);
    public static final Font BODY = new Font("SansSerif", Font.PLAIN, 13);
    public static final Font SMALL = new Font("SansSerif", Font.PLAIN, 11);

    /** Colour for each calendar item type. */
    public static Color typeColour(String type) {
        if (type.equals("Class")) {
            return BLUE;
        } else if (type.equals("Assignment")) {
            return ORANGE;
        } else if (type.equals("Exam")) {
            return RED;
        }
        return GREEN;      // Event
    }

    public static JButton button(String text, boolean primary) {
        return RoomFinderPanel.createButton(text, primary);
    }

    public static JPanel card() {
        JPanel card = new JPanel();
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CARD_LINE, 1, true),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)));
        return card;
    }

    public static JLabel label(String text, Font font, Color colour) {
        JLabel l = new JLabel(text);
        l.setFont(font);
        l.setForeground(colour);
        return l;
    }

    /** Page header: big title + grey subtitle. */
    public static JPanel header(String title, String subtitle) {
        JPanel p = new JPanel(new java.awt.GridLayout(2, 1));
        p.setOpaque(false);
        p.add(label(title, TITLE, TEAL));
        p.add(label(subtitle, BODY, MUTED));
        return p;
    }

    public static <T extends Component> T left(T c) {
        if (c instanceof JComponent) {
            ((JComponent) c).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        return c;
    }

    /** Escapes text for use inside an HTML label. */
    public static String html(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "UM Campus Compass", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Invalid input", JOptionPane.ERROR_MESSAGE);
    }
}
