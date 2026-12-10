/**
 * Thrown by AIHelper when the AI service cannot be used: no API key in
 * config.txt, no internet connection, or the service returned an error.
 * The caller catches it, shows a fallback message and keeps the app running.
 */
public class AIServiceException extends Exception {
    public AIServiceException(String message) {
        super(message);
    }
}
