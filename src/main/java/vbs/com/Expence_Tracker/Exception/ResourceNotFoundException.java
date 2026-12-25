package vbs.com.Expence_Tracker.Exception;

// Signals that a requested database record does not exist; the advice maps this to HTTP 404.
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
