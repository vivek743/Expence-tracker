package vbs.com.expensetracker.exception;

// Signals a duplicate resource; the advice maps this to HTTP 409.
public class DuplicateResourceException extends RuntimeException {
    public DuplicateResourceException(String message) {
        super(message);
    }
}
