package exception;

public class DuplicateIncidentException extends RescueException {
    public DuplicateIncidentException(String message) {
        super(message, "E05");
    }
}
