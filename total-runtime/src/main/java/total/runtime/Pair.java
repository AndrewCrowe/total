package total.runtime;

import java.util.Objects;

/** Two values, as returned by {@code zip} and {@code entries}. */
public record Pair<A, B>(A first, B second) {
    public Pair {
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(second, "second");
    }

    public static <A, B> Pair<A, B> of(A first, B second) {
        return new Pair<>(first, second);
    }
}
