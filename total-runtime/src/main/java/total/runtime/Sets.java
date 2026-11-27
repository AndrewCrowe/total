package total.runtime;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/** Set operations used by generated code. Sets iterate in insertion order; no method throws. */
public final class Sets {
    private Sets() {}

    /** A set of the given elements in order. Unlike {@link Set#of}, duplicates are allowed: the first one is kept. */
    @SafeVarargs
    public static <T> Set<T> of(T... elements) {
        LinkedHashSet<T> result = new LinkedHashSet<>();
        for (T element : elements) {
            result.add(Objects.requireNonNull(element));
        }
        return ImmutableSet.wrap(result);
    }

    public static <T> Set<T> filter(Set<T> set, Predicate<? super T> keep) {
        LinkedHashSet<T> result = new LinkedHashSet<>();
        for (T element : set) {
            if (keep.test(element)) {
                result.add(element);
            }
        }
        return ImmutableSet.wrap(result);
    }

    public static <T, R> Set<R> map(Set<T> set, Function<? super T, ? extends R> f) {
        LinkedHashSet<R> result = new LinkedHashSet<>();
        for (T element : set) {
            result.add(f.apply(element));
        }
        return ImmutableSet.wrap(result);
    }

    public static <T> boolean any(Set<T> set, Predicate<? super T> matches) {
        for (T element : set) {
            if (matches.test(element)) {
                return true;
            }
        }
        return false;
    }

    public static <T> boolean all(Set<T> set, Predicate<? super T> matches) {
        for (T element : set) {
            if (!matches.test(element)) {
                return false;
            }
        }
        return true;
    }

    public static <T> Set<T> with(Set<T> set, T element) {
        LinkedHashSet<T> result = new LinkedHashSet<>(set);
        result.add(Objects.requireNonNull(element));
        return ImmutableSet.wrap(result);
    }

    public static <T> Set<T> without(Set<T> set, T element) {
        LinkedHashSet<T> result = new LinkedHashSet<>(set);
        result.remove(element);
        return ImmutableSet.wrap(result);
    }

    public static <T> List<T> toList(Set<T> set) {
        return ImmutableList.copyOf(set);
    }
}
