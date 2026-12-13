package exception;

/** Thrown when the database connection cannot be configured or opened. */
public class DatabaseConnectionException extends ParkingException {
    public DatabaseConnectionException(String message) {
        super(message);
    }

    public DatabaseConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
