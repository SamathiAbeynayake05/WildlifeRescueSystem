package exception;

public class InvalidCSVDataException extends RescueException {
    public InvalidCSVDataException(String message) {
        super(message, "E06");
    }
}
