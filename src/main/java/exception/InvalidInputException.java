package exception;

/**
 * UNCHECKED exception for invalid user input (bad registration number, phone, menu choice...).
 */
public class InvalidInputException extends IllegalArgumentException {
    public InvalidInputException(String message) {
        super(message);
    }
}
