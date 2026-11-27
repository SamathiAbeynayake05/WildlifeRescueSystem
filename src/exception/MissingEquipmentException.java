package exception;

public class MissingEquipmentException extends RescueException {
    public MissingEquipmentException(String message) {
        super(message, "E09");
    }
}
