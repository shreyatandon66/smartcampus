package exception;

/** Thrown when a registration number already exists or a vehicle is already parked. */
public class DuplicateVehicleException extends ParkingException {
    public DuplicateVehicleException(String message) {
        super(message);
    }

    public DuplicateVehicleException(String message, Throwable cause) {
        super(message, cause);
    }
}
