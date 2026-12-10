/**
 * Thrown when a login attempt fails (unknown username or wrong password).
 */
public class LoginFailedException extends Exception {
    public LoginFailedException(String message) {
        super(message);
    }
}
