package exception;

public class TeamUnavailableException extends RescueException {
    public TeamUnavailableException(String message) {
        super(message, "E08");
    }
}
