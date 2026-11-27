package total.runtime;

/**
 * Thrown by {@link Result#orElseThrow()} when the result is an error. The message is the error value's text.
 *
 * <p>The error value itself is not attached: Java code that needs its structure should call
 * {@link Result#orElseThrow(java.util.function.Function)} with its own exception type, which keeps type checking
 * when the error type changes.
 */
public final class TotalErrorException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public TotalErrorException(String message) {
        super(message);
    }
}
