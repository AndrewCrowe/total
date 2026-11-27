package total.runtime;

import java.util.Optional;

/** {@code Option} operations that {@link Optional} lacks. */
public final class Options {
    private Options() {}

    /** Converts absence into a specific error. */
    public static <T, E> Result<T, E> orErr(Optional<T> option, E error) {
        return option.isPresent() ? Result.ok(option.get()) : Result.err(error);
    }
}
