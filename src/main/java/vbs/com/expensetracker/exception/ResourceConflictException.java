package vbs.com.expensetracker.exception;

// A requested edit/delete would break a relationship with existing records.
public class ResourceConflictException extends RuntimeException {
    public ResourceConflictException(String message) { super(message); }
}
