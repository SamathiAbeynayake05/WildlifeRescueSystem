package exception;

public class RescueException extends Exception {
    private final String errorCode;

    public RescueException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
    }

    public RescueException(String message) {
        this(message, "E00");
    }

    public String getErrorCode() {
        return errorCode;
    }
}
