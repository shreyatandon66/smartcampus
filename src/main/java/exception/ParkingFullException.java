package exception;

/** Thrown when no free slot exists for the requested vehicle type. */
public class ParkingFullException extends ParkingException {
    public ParkingFullException(String message) {
        super(message);
    }

    public ParkingFullException(String message, Throwable cause) {
        super(message, cause);
    }
}
