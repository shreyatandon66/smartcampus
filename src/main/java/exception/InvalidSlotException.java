package exception;

/** Thrown when a manually chosen slot does not exist, is occupied or has the wrong type. */
public class InvalidSlotException extends ParkingException {
    public InvalidSlotException(String message) {
        super(message);
    }

    public InvalidSlotException(String message, Throwable cause) {
        super(message, cause);
    }
}
