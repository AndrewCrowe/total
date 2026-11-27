package total.runtime;

/**
 * Thrown by {@link Result#orElseThrow()} when the result is an error. Unchecked and non-generic, because Java
 * forbids generic subclasses of {@link Throwable}; {@link #error()} returns the error value.
 */
public final class TotalErrorException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final transient Object error;

    public TotalErrorException(Object error) {
        super("Total error: " + error);
        this.error = error;
    }

    /** The error value carried by the failed {@link Result}. */
    public Object error() {
        return error;
    }
}
