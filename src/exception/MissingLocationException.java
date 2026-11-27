package exception;

public class MissingLocationException extends RescueException {
    public MissingLocationException(String message) {
        super(message, "E03");
    }
}
