package exception;

public class FileOperationException extends RescueException {
    public FileOperationException(String message) {
        super(message, "E07");
    }
}
