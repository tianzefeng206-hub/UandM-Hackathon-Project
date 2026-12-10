import java.util.Locale;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Main: the only starting point of UM Campus Compass.
 * The user chooses the graphical app (recommended) or the text menu (Scanner).
 * Start with argument "gui" or "console" to skip the question.
 */
public class Main {
    public static void main(String[] args) {
        useEnglish();
        String mode = args.length > 0 ? args[0] : "";
        if (mode.isEmpty()) {
            Object[] options = {"Graphical App", "Text Menu (console)"};
            int choice = JOptionPane.showOptionDialog(null,
                    "How do you want to start U&M?", "U&M",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
            if (choice == -1) {
                return;                                 // window closed
            }
            mode = choice == 1 ? "console" : "gui";
        }
        final AppData app = new AppData();
        if (mode.equalsIgnoreCase("console")) {
            new ConsoleApp(app).run();
            System.exit(0);
        } else {
            SwingUtilities.invokeLater(() -> {
                try {
                    UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
                } catch (Exception e) {
                    // keep the default look
                }
                useEnglish();
                new MainFrame(app).setVisible(true);
            });
        }
    }

    /**
     * Makes Java's built-in dialogs use English (OK / Cancel / Yes / No)
     * even when the computer's language is Chinese, Malay, etc.
     */
    private static void useEnglish() {
        Locale.setDefault(Locale.ENGLISH);
        JComponent.setDefaultLocale(Locale.ENGLISH);
        UIManager.put("OptionPane.okButtonText", "OK");
        UIManager.put("OptionPane.cancelButtonText", "Cancel");
        UIManager.put("OptionPane.yesButtonText", "Yes");
        UIManager.put("OptionPane.noButtonText", "No");
        UIManager.put("OptionPane.titleText", "Select an Option");
        UIManager.put("OptionPane.inputDialogTitle", "Input");
        UIManager.put("OptionPane.messageDialogTitle", "Message");
    }
}