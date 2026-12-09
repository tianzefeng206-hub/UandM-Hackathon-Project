/**
 * Thrown when the user enters invalid data (empty search, duplicate room id, etc.).
 * NOTE: shared class - if Member D already has this file, keep only one copy.
 */
public class InvalidInputException extends Exception {
    public InvalidInputException(String message) {
        super(message);
    }
}
