package exception;

public class InvalidTeamException extends RescueException {
    public InvalidTeamException(String message) {
        super(message, "E04");
    }
}
