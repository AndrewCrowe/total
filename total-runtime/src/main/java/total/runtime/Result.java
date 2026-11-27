package total.runtime;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * The outcome of a Total function that can fail: either {@link Ok} with a value or {@link Err} with an error.
 *
 * <p>Java callers can use the methods below, or pattern-match on Java 21:
 * {@code case Result.Ok(var value) -> ...}.
 *
 * @param <T> the value type
 * @param <E> the error type
 */
public sealed interface Result<T, E> permits Result.Ok, Result.Err {

    /** A successful result. */
    record Ok<T, E>(T value) implements Result<T, E> {
        public Ok {
            Objects.requireNonNull(value, "value");
        }
    }

    /** A failed result. */
    record Err<T, E>(E error) implements Result<T, E> {
        public Err {
            Objects.requireNonNull(error, "error");
        }
    }

    static <T, E> Result<T, E> ok(T value) {
        return new Ok<>(value);
    }

    /** Shorthand for {@code ok(Unit.VALUE)}, used by functions that return {@code Result<Unit, E>}. */
    static <E> Result<Unit, E> ok() {
        return new Ok<>(Unit.VALUE);
    }

    static <T, E> Result<T, E> err(E error) {
        return new Err<>(error);
    }

    default boolean isOk() {
        return this instanceof Ok;
    }

    default boolean isErr() {
        return this instanceof Err;
    }

    default <U> Result<U, E> map(Function<? super T, ? extends U> f) {
        if (this instanceof Ok<T, E> ok) {
            return new Ok<>(f.apply(ok.value()));
        }
        return new Err<>(((Err<T, E>) this).error());
    }

    default <U> Result<U, E> flatMap(Function<? super T, Result<U, E>> f) {
        if (this instanceof Ok<T, E> ok) {
            return f.apply(ok.value());
        }
        return new Err<>(((Err<T, E>) this).error());
    }

    default <F> Result<T, F> mapErr(Function<? super E, ? extends F> f) {
        if (this instanceof Err<T, E> err) {
            return new Err<>(f.apply(err.error()));
        }
        return new Ok<>(((Ok<T, E>) this).value());
    }

    default T orElse(T other) {
        return this instanceof Ok<T, E> ok ? ok.value() : other;
    }

    /** Returns the value, or throws an unchecked {@link TotalErrorException} whose message is the error's text. */
    default T orElseThrow() {
        if (this instanceof Ok<T, E> ok) {
            return ok.value();
        }
        throw new TotalErrorException(String.valueOf(((Err<T, E>) this).error()));
    }

    /** Returns the value, or throws the exception that {@code f} builds from the error. */
    default <X extends Throwable> T orElseThrow(Function<? super E, ? extends X> f) throws X {
        if (this instanceof Ok<T, E> ok) {
            return ok.value();
        }
        throw f.apply(((Err<T, E>) this).error());
    }

    default Optional<T> toOptional() {
        return this instanceof Ok<T, E> ok ? Optional.of(ok.value()) : Optional.empty();
    }

    /** The error, if this is an {@link Err}. */
    default Optional<E> toErrorOptional() {
        return this instanceof Err<T, E> err ? Optional.of(err.error()) : Optional.empty();
    }
}
