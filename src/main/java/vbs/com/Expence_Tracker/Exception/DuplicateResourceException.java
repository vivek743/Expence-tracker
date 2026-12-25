package vbs.com.Expence_Tracker.Exception;

// Signals a duplicate resource; the advice maps this to HTTP 409.
public class DuplicateResourceException extends RuntimeException {
    public DuplicateResourceException(String message) {
        super(message);
    }
}
