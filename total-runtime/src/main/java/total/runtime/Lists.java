package total.runtime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * List operations used by generated code. Every method returns a new immutable list and never throws.
 *
 * <p>Generated code calls these rather than emitting stream pipelines, so that every list Total builds is an
 * {@link ImmutableList} that {@link Boundary} will not copy again, and so each built-in has one fixed translation.
 */
public final class Lists {
    private Lists() {}

    @SafeVarargs
    public static <T> List<T> of(T... elements) {
        List<T> result = new ArrayList<>(elements.length);
        for (T element : elements) {
            result.add(Objects.requireNonNull(element));
        }
        return ImmutableList.copyOf(result);
    }

    /**
     * The integers from {@code startInclusive} up to {@code endExclusive}; empty if the range is empty. A range
     * too large to hold fails with the JVM's own {@link OutOfMemoryError}.
     */
    public static List<Integer> range(int startInclusive, int endExclusive) {
        if (endExclusive <= startInclusive) {
            return ImmutableList.empty();
        }
        List<Integer> values = new ArrayList<>((int) Math.min((long) endExclusive - startInclusive, Integer.MAX_VALUE));
        for (int i = startInclusive; i < endExclusive; i++) {
            values.add(i);
        }
        return ImmutableList.copyOf(values);
    }

    public static <T, R> List<R> map(List<T> list, Function<? super T, ? extends R> f) {
        return list.stream().<R>map(f).collect(ImmutableList.collector());
    }

    public static <T> List<T> filter(List<T> list, Predicate<? super T> keep) {
        return list.stream().filter(keep).collect(ImmutableList.collector());
    }

    public static <T, R> R reduce(List<T> list, R initial, BiFunction<? super R, ? super T, ? extends R> f) {
        R acc = initial;
        for (T element : list) {
            acc = f.apply(acc, element);
        }
        return acc;
    }

    public static <T, R> List<R> flatMap(List<T> list, Function<? super T, ? extends List<? extends R>> f) {
        return list.stream().<R>flatMap(element -> f.apply(element).stream()).collect(ImmutableList.collector());
    }

    public static <T> Optional<T> find(List<T> list, Predicate<? super T> matches) {
        return list.stream().filter(matches).findFirst();
    }

    public static <T> boolean any(List<T> list, Predicate<? super T> matches) {
        return list.stream().anyMatch(matches);
    }

    public static <T> boolean all(List<T> list, Predicate<? super T> matches) {
        return list.stream().allMatch(matches);
    }

    public static <T> Optional<T> first(List<T> list) {
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    public static <T> Optional<T> last(List<T> list) {
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(list.size() - 1));
    }

    /** The element at {@code index}, or empty if the index is out of range. Replaces {@code get(i)}. */
    public static <T> Optional<T> at(List<T> list, int index) {
        return index >= 0 && index < list.size() ? Optional.of(list.get(index)) : Optional.empty();
    }

    /** Every element but the first; empty for an empty list. */
    public static <T> List<T> rest(List<T> list) {
        return drop(list, 1);
    }

    /** The first {@code n} elements, or all of them if there are fewer; empty if {@code n <= 0}. */
    public static <T> List<T> take(List<T> list, int n) {
        int end = Math.max(0, Math.min(n, list.size()));
        return ImmutableList.copyOf(list.subList(0, end));
    }

    /** Every element after the first {@code n}; the whole list if {@code n <= 0}. */
    public static <T> List<T> drop(List<T> list, int n) {
        int start = Math.max(0, Math.min(n, list.size()));
        return ImmutableList.copyOf(list.subList(start, list.size()));
    }

    public static <T> List<T> append(List<T> list, T element) {
        List<T> result = new ArrayList<>(list.size() + 1);
        result.addAll(list);
        result.add(Objects.requireNonNull(element));
        return ImmutableList.copyOf(result);
    }

    public static <T> List<T> prepend(List<T> list, T element) {
        List<T> result = new ArrayList<>(list.size() + 1);
        result.add(Objects.requireNonNull(element));
        result.addAll(list);
        return ImmutableList.copyOf(result);
    }

    public static <T> List<T> concat(List<T> list, List<T> other) {
        List<T> result = new ArrayList<>(list.size() + other.size());
        result.addAll(list);
        result.addAll(other);
        return ImmutableList.copyOf(result);
    }

    /**
     * Sorts by a key computed once per element. Stable. Keys are {@code Integer}, {@code Long}, {@code Double} or
     * {@code String}; doubles use {@link Double#compare}, so the order is total and deterministic.
     */
    public static <T, K extends Comparable<? super K>> List<T> sortedBy(
            List<T> list, Function<? super T, ? extends K> key) {
        return list.stream()
                .map(element -> Pair.<K, T>of(key.apply(element), element))
                .sorted(Comparator.comparing(Pair::first))
                .map(Pair::second)
                .collect(ImmutableList.collector());
    }

    public static <T> List<T> reversed(List<T> list) {
        List<T> result = new ArrayList<>(list);
        Collections.reverse(result);
        return ImmutableList.copyOf(result);
    }

    /** The list without repeats, keeping the first occurrence of each element. */
    public static <T> List<T> distinct(List<T> list) {
        return list.stream().distinct().collect(ImmutableList.collector());
    }

    /** Groups elements by key. Keys keep the order of their first occurrence; groups keep list order. */
    public static <T, K> Map<K, List<T>> groupBy(List<T> list, Function<? super T, ? extends K> key) {
        return ImmutableMap.copyOf(list.stream().collect(
                Collectors.groupingBy(key, LinkedHashMap::new, ImmutableList.collector())));
    }

    /** Pairs elements by position, stopping at the end of the shorter list. */
    public static <T, U> List<Pair<T, U>> zip(List<T> list, List<U> other) {
        return IntStream.range(0, Math.min(list.size(), other.size()))
                .mapToObj(i -> Pair.of(list.get(i), other.get(i)))
                .collect(ImmutableList.collector());
    }
}
