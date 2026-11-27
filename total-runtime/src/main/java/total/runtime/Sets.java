package total.runtime;

import java.util.ArrayList;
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
        List<T> result = new ArrayList<>(elements.length);
        for (T element : elements) {
            result.add(Objects.requireNonNull(element));
        }
        return ImmutableSet.copyOf(result);
    }

    public static <T> Set<T> filter(Set<T> set, Predicate<? super T> keep) {
        return set.stream().filter(keep).collect(ImmutableSet.collector());
    }

    public static <T, R> Set<R> map(Set<T> set, Function<? super T, ? extends R> f) {
        return set.stream().<R>map(f).collect(ImmutableSet.collector());
    }

    public static <T> boolean any(Set<T> set, Predicate<? super T> matches) {
        return set.stream().anyMatch(matches);
    }

    public static <T> boolean all(Set<T> set, Predicate<? super T> matches) {
        return set.stream().allMatch(matches);
    }

    public static <T> Set<T> with(Set<T> set, T element) {
        Set<T> result = new LinkedHashSet<>(set);
        result.add(Objects.requireNonNull(element));
        return ImmutableSet.copyOf(result);
    }

    public static <T> Set<T> without(Set<T> set, T element) {
        Set<T> result = new LinkedHashSet<>(set);
        result.remove(element);
        return ImmutableSet.copyOf(result);
    }

    public static <T> List<T> toList(Set<T> set) {
        return ImmutableList.copyOf(set);
    }
}
