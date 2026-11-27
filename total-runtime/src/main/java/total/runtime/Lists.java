package total.runtime;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/** List operations used by generated code. Every method returns a new immutable list and never throws. */
public final class Lists {
    private Lists() {}

    @SafeVarargs
    public static <T> List<T> of(T... elements) {
        for (T element : elements) {
            Objects.requireNonNull(element);
        }
        return ImmutableList.wrap(Arrays.copyOf(elements, elements.length, Object[].class));
    }

    /** The largest list Total builds; larger ones fail as the JVM would, with {@link OutOfMemoryError}. */
    private static final int MAX_SIZE = Integer.MAX_VALUE - 8;

    /** The integers from {@code startInclusive} up to {@code endExclusive}; empty if the range is empty. */
    public static List<Integer> range(int startInclusive, int endExclusive) {
        if (endExclusive <= startInclusive) {
            return ImmutableList.empty();
        }
        long size = (long) endExclusive - startInclusive;
        if (size > MAX_SIZE) {
            throw new OutOfMemoryError("List.range(" + startInclusive + ", " + endExclusive + ") has " + size
                    + " elements, more than a Java list can hold");
        }
        Object[] values = new Object[(int) size];
        for (int i = 0; i < values.length; i++) {
            values[i] = startInclusive + i;
        }
        return ImmutableList.wrap(values);
    }

    public static <T, R> List<R> map(List<T> list, Function<? super T, ? extends R> f) {
        Object[] result = new Object[list.size()];
        int i = 0;
        for (T element : list) {
            result[i++] = f.apply(element);
        }
        return ImmutableList.wrap(result);
    }

    public static <T> List<T> filter(List<T> list, Predicate<? super T> keep) {
        List<T> result = new ArrayList<>();
        for (T element : list) {
            if (keep.test(element)) {
                result.add(element);
            }
        }
        return ImmutableList.copyOf(result);
    }

    public static <T, R> R reduce(List<T> list, R initial, BiFunction<? super R, ? super T, ? extends R> f) {
        R acc = initial;
        for (T element : list) {
            acc = f.apply(acc, element);
        }
        return acc;
    }

    public static <T, R> List<R> flatMap(List<T> list, Function<? super T, ? extends List<? extends R>> f) {
        List<R> result = new ArrayList<>();
        for (T element : list) {
            result.addAll(f.apply(element));
        }
        return ImmutableList.copyOf(result);
    }

    public static <T> Optional<T> find(List<T> list, Predicate<? super T> matches) {
        for (T element : list) {
            if (matches.test(element)) {
                return Optional.of(element);
            }
        }
        return Optional.empty();
    }

    public static <T> boolean any(List<T> list, Predicate<? super T> matches) {
        for (T element : list) {
            if (matches.test(element)) {
                return true;
            }
        }
        return false;
    }

    public static <T> boolean all(List<T> list, Predicate<? super T> matches) {
        for (T element : list) {
            if (!matches.test(element)) {
                return false;
            }
        }
        return true;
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
        Object[] result = Arrays.copyOf(list.toArray(), list.size() + 1);
        result[list.size()] = Objects.requireNonNull(element);
        return ImmutableList.wrap(result);
    }

    public static <T> List<T> prepend(List<T> list, T element) {
        Object[] result = new Object[list.size() + 1];
        result[0] = Objects.requireNonNull(element);
        System.arraycopy(list.toArray(), 0, result, 1, list.size());
        return ImmutableList.wrap(result);
    }

    public static <T> List<T> concat(List<T> list, List<T> other) {
        Object[] result = Arrays.copyOf(list.toArray(), list.size() + other.size());
        System.arraycopy(other.toArray(), 0, result, list.size(), other.size());
        return ImmutableList.wrap(result);
    }

    /**
     * Sorts by a key computed once per element. Stable. Keys are {@code Integer}, {@code Long}, {@code Double} or
     * {@code String}; doubles use {@link Double#compare}, so the order is total and deterministic.
     */
    public static <T, K extends Comparable<? super K>> List<T> sortedBy(
            List<T> list, Function<? super T, ? extends K> key) {
        List<Pair<K, T>> keyed = new ArrayList<>(list.size());
        for (T element : list) {
            keyed.add(Pair.of(key.apply(element), element));
        }
        keyed.sort(Comparator.comparing(Pair::first));
        Object[] result = new Object[keyed.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = keyed.get(i).second();
        }
        return ImmutableList.wrap(result);
    }

    public static <T> List<T> reversed(List<T> list) {
        Object[] result = new Object[list.size()];
        int i = result.length;
        for (T element : list) {
            result[--i] = element;
        }
        return ImmutableList.wrap(result);
    }

    /** The list without repeats, keeping the first occurrence of each element. */
    public static <T> List<T> distinct(List<T> list) {
        return ImmutableList.copyOf(new LinkedHashSet<>(list));
    }

    /** Groups elements by key. Keys keep the order of their first occurrence; groups keep list order. */
    public static <T, K> Map<K, List<T>> groupBy(List<T> list, Function<? super T, ? extends K> key) {
        LinkedHashMap<K, List<T>> groups = new LinkedHashMap<>();
        for (T element : list) {
            groups.computeIfAbsent(key.apply(element), k -> new ArrayList<>()).add(element);
        }
        LinkedHashMap<K, List<T>> result = new LinkedHashMap<>();
        for (Map.Entry<K, List<T>> group : groups.entrySet()) {
            result.put(group.getKey(), ImmutableList.copyOf(group.getValue()));
        }
        return ImmutableMap.wrap(result);
    }

    /** Pairs elements by position, stopping at the end of the shorter list. */
    public static <T, U> List<Pair<T, U>> zip(List<T> list, List<U> other) {
        Object[] result = new Object[Math.min(list.size(), other.size())];
        for (int i = 0; i < result.length; i++) {
            result[i] = Pair.of(list.get(i), other.get(i));
        }
        return ImmutableList.wrap(result);
    }
}
