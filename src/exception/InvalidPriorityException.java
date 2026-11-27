package exception;

public class InvalidPriorityException extends RescueException {
    public InvalidPriorityException(String message) {
        super(message, "E02");
    }
}
