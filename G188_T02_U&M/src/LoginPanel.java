import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/**
 * LoginPanel: the first screen. The user logs in as Student or Admin (the role is
 * stored with the account), or registers a new Student account.
 */
public class LoginPanel extends JPanel {
    private static final String[] PROGRAMMES = {"Software Engineering", "Artificial Intelligence",
            "Computer System and Network", "Information Systems", "Multimedia Computing", "Data Science"};

    private MainFrame frame;
    private UserManager users;
    private JTextField usernameField = new JTextField();
    private JPasswordField passwordField = new JPasswordField();
    private JLabel messageLabel = new JLabel(" ");

    public LoginPanel(MainFrame frame, UserManager users) {
        this.frame = frame;
        this.users = users;
        setLayout(new GridBagLayout());           // centres the card
        setBackground(UITheme.CREAM);

        JPanel card = UITheme.card();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.CARD_LINE, 1, true),
                BorderFactory.createEmptyBorder(28, 34, 24, 34)));
        card.setPreferredSize(new Dimension(400, 470));

        JLabel logo = UITheme.label("U&M", new Font("SansSerif", Font.BOLD, 26), UITheme.TEAL);
        JLabel sub = UITheme.label("Your FSKTM student helper", UITheme.BODY, UITheme.MUTED);
        JLabel track = UITheme.label("Campus Life & Student Service  -  SDG 4 Quality Education",
                UITheme.SMALL, UITheme.MUTED);
        card.add(UITheme.left(logo));
        card.add(UITheme.left(sub));
        card.add(UITheme.left(track));
        card.add(Box.createVerticalStrut(22));

        card.add(UITheme.left(UITheme.label("Username", UITheme.HEADING, Color.DARK_GRAY)));
        card.add(Box.createVerticalStrut(4));
        style(usernameField);
        card.add(UITheme.left(usernameField));
        card.add(Box.createVerticalStrut(12));
        card.add(UITheme.left(UITheme.label("Password", UITheme.HEADING, Color.DARK_GRAY)));
        card.add(Box.createVerticalStrut(4));
        style(passwordField);
        card.add(UITheme.left(passwordField));
        card.add(Box.createVerticalStrut(8));
        messageLabel.setFont(UITheme.BODY);
        messageLabel.setForeground(UITheme.RED);
        card.add(UITheme.left(messageLabel));
        card.add(Box.createVerticalStrut(10));

        JButton loginButton = UITheme.button("Log in", true);
        JButton registerButton = UITheme.button("New student? Register", false);
        JPanel buttons = new JPanel(new GridLayout(2, 1, 0, 8));
        buttons.setOpaque(false);
        buttons.add(loginButton);
        buttons.add(registerButton);
        buttons.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
        card.add(UITheme.left(buttons));
        card.add(Box.createVerticalStrut(16));
        card.add(UITheme.left(UITheme.label("Demo accounts:  student / student123   -   admin / admin123",
                UITheme.SMALL, UITheme.MUTED)));

        loginButton.addActionListener(e -> doLogin());
        passwordField.addActionListener(e -> doLogin());      // Enter key
        usernameField.addActionListener(e -> passwordField.requestFocus());
        registerButton.addActionListener(e -> doRegister());
        add(card);
    }

    private void style(JTextField field) {
        field.setFont(new Font("SansSerif", Font.PLAIN, 15));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.LINE, 1, true), BorderFactory.createEmptyBorder(5, 8, 5, 8)));
    }

    /** Clears the form (called after logout). */
    public void reset() {
        usernameField.setText("");
        passwordField.setText("");
        messageLabel.setText(" ");
    }

    private void doLogin() {
        try {
            User user = users.login(usernameField.getText(), new String(passwordField.getPassword()));
            reset();
            frame.loginAs(user);
        } catch (LoginFailedException e) {
            messageLabel.setText(e.getMessage());
            passwordField.setText("");
        }
    }

    private void doRegister() {
        JTextField name = new JTextField();
        JTextField username = new JTextField();
        JPasswordField password = new JPasswordField();
        JComboBox<String> programme = new JComboBox<String>(PROGRAMMES);
        programme.setEditable(true);
        JPanel form = new JPanel(new GridLayout(0, 1, 4, 4));
        form.add(new JLabel("Full name:"));
        form.add(name);
        form.add(new JLabel("Username (3-20 letters/digits):"));
        form.add(username);
        form.add(new JLabel("Password (at least 4 characters):"));
        form.add(password);
        form.add(new JLabel("Programme:"));
        form.add(programme);
        int answer = JOptionPane.showConfirmDialog(this, form, "Register new student", JOptionPane.OK_CANCEL_OPTION);
        if (answer != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            Student s = users.registerStudent(username.getText(), new String(password.getPassword()),
                    name.getText(), programme.getSelectedItem() == null ? "" : programme.getSelectedItem().toString());
            UITheme.info(this, "Account created. Welcome, " + s.getFullName() + "!");
            frame.loginAs(s);
        } catch (InvalidInputException e) {
            UITheme.error(this, e.getMessage());
        }
    }
}
