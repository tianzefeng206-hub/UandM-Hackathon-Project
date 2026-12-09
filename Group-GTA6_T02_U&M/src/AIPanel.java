import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * AIPanel: a chat screen for the AI assistant. Questions are answered by
 * CampusAssistant (real AI through AIHelper, or offline answers when the AI is
 * not available). The AI call runs in a background thread (SwingWorker) so the
 * window does not freeze while waiting.
 */
public class AIPanel extends JPanel {
    private static final int BUBBLE_WIDTH = 560;
    private static final String[] QUICK = {"Plan my week", "Where is MM3?", "Visa: what next?", "Which handbook do I use?"};
    private static final String[] QUICK_QUESTIONS = {
            "Please make me a simple study plan for the next 7 days based on my classes, deadlines and exams.",
            "Where is MM3 and how do I get there?",
            "What is the next thing I should do to renew my Student Pass?",
            "Which FSKTM handbook should I follow and what can I find in it?"};

    private AppData app;
    private User user;
    private JPanel chat = new JPanel();
    private JScrollPane scroll;
    private JTextField input = new JTextField();
    private JButton sendButton = UITheme.button("Send", true);
    private boolean busy = false;

    public AIPanel(AppData app, User user) {
        this.app = app;
        this.user = user;
        setLayout(new BorderLayout(10, 10));
        setBackground(UITheme.CREAM);
        setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(UITheme.header("AI Assistant", "Ask about FSKTM rooms, your week, your Student Pass or the handbook"),
                BorderLayout.WEST);
        JLabel status = UITheme.label(app.ai.isConfigured()
                ? "AI connected - model " + app.ai.getModel() + " (key: " + app.ai.getKeySource() + ")"
                : "Offline mode - no API key found", new Font("SansSerif", Font.BOLD, 12),
                app.ai.isConfigured() ? UITheme.GREEN : UITheme.ORANGE);
        top.add(status, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        chat.setLayout(new BoxLayout(chat, BoxLayout.Y_AXIS));
        chat.setBackground(Color.WHITE);
        chat.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        scroll = new JScrollPane(chat);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(0, 8));
        bottom.setOpaque(false);
        JPanel quick = new JPanel(new GridLayout(1, QUICK.length, 6, 0));
        quick.setOpaque(false);
        for (int i = 0; i < QUICK.length; i++) {
            final String q = QUICK_QUESTIONS[i];
            JButton b = UITheme.button(QUICK[i], false);
            b.addActionListener(e -> ask(q));
            quick.add(b);
        }
        bottom.add(quick, BorderLayout.NORTH);
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        input.setFont(new Font("SansSerif", Font.PLAIN, 15));
        input.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.LINE, 1, true), BorderFactory.createEmptyBorder(6, 8, 6, 8)));
        row.add(input, BorderLayout.CENTER);
        sendButton.setPreferredSize(new Dimension(100, 36));
        row.add(sendButton, BorderLayout.EAST);
        bottom.add(row, BorderLayout.SOUTH);
        add(bottom, BorderLayout.SOUTH);

        sendButton.addActionListener(e -> ask(input.getText()));
        input.addActionListener(e -> ask(input.getText()));
        addBubble("Hi " + user.getFullName() + "! I am Campus Compass. Ask me where a room is, what is coming up "
                + "this week, or what to do next for your Student Pass.", false, "Assistant");
    }

    /** Sends a question (also called by "Ask AI" buttons on other screens). */
    public void ask(String question) {
        if (busy) {
            return;
        }
        if (question == null || question.trim().isEmpty()) {
            UITheme.error(this, "Please type a question first.");
            return;
        }
        final String q = question.trim();
        input.setText("");
        addBubble(q, true, "You");
        final JPanel thinking = addBubble("Thinking...", false, "Assistant");
        busy = true;
        sendButton.setEnabled(false);
        SwingWorker<CampusAssistant.Reply, Void> worker = new SwingWorker<CampusAssistant.Reply, Void>() {
            @Override
            protected CampusAssistant.Reply doInBackground() {
                return app.assistant.ask(user, q);          // runs in a background thread
            }

            @Override
            protected void done() {                         // back on the screen thread
                chat.remove(thinking);
                try {
                    CampusAssistant.Reply r = get();
                    addBubble(r.text, false, r.fromAI ? "AI Assistant" : "Offline answer");
                } catch (Exception e) {
                    addBubble("Sorry, something went wrong: " + e.getMessage(), false, "Assistant");
                }
                busy = false;
                sendButton.setEnabled(true);
                input.requestFocus();
            }
        };
        worker.execute();
    }

    /** Adds one chat bubble (right side for the user, left side for the assistant). */
    private JPanel addBubble(String text, boolean fromUser, String who) {
        JTextArea area = new JTextArea(text);
        area.setFont(new Font("SansSerif", Font.PLAIN, 14));
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        area.setOpaque(false);
        FontMetrics fm = area.getFontMetrics(area.getFont());
        int widest = 0;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            widest = Math.max(widest, fm.stringWidth(lines[i]));
        }
        int width = Math.min(BUBBLE_WIDTH, widest + 8);
        area.setSize(new Dimension(width, Short.MAX_VALUE));          // lets the text area work out its height
        area.setPreferredSize(new Dimension(width, area.getPreferredSize().height));

        JPanel bubble = new JPanel(new BorderLayout(0, 4));
        bubble.setBackground(fromUser ? new Color(0xDC, 0xEB, 0xE9) : new Color(0xF3, 0xF4, 0xF6));
        bubble.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(fromUser ? new Color(0xB8, 0xD3, 0xCF) : UITheme.CARD_LINE, 1, true),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        JLabel name = UITheme.label(who, new Font("SansSerif", Font.BOLD, 11),
                who.equals("Offline answer") ? UITheme.ORANGE : UITheme.TEAL);
        bubble.add(name, BorderLayout.NORTH);
        bubble.add(area, BorderLayout.CENTER);

        JPanel row = new JPanel(new FlowLayout(fromUser ? FlowLayout.RIGHT : FlowLayout.LEFT, 0, 0));
        row.setOpaque(false);
        row.add(bubble);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, bubble.getPreferredSize().height + 4));
        row.setAlignmentX(LEFT_ALIGNMENT);
        chat.add(row);
        chat.add(Box.createVerticalStrut(8));
        chat.revalidate();
        chat.repaint();
        SwingUtilities.invokeLater(() -> {
            JScrollBar bar = scroll.getVerticalScrollBar();
            bar.setValue(bar.getMaximum());
        });
        return row;
    }
}
