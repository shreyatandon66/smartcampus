package exception;

/** Thrown when a vehicle (or its active parking record) cannot be found. */
public class VehicleNotFoundException extends ParkingException {
    public VehicleNotFoundException(String message) {
        super(message);
    }

    public VehicleNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
