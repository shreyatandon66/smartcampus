package exception;

/** Wraps a SQLException raised inside the DAO layer. */
public class DataAccessException extends ParkingException {
    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
