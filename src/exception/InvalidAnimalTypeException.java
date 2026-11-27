package exception;

public class InvalidAnimalTypeException extends RescueException {
    public InvalidAnimalTypeException(String message) {
        super(message, "E01");
    }
}
