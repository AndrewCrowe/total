package total.runtime;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Normalizes values that Java passes into Total, before any Total code runs.
 *
 * <ul>
 *   <li>A {@code null} anywhere throws {@link NullPointerException} naming its path, such as {@code lines[3]}.
 *   <li>Collections Java built are checked and copied once into Total's immutable classes, keeping the caller's
 *       iteration order. Collections Total built are returned as they are.
 *   <li>Total records are not walked: their constructors already rejected {@code null} and copied collections.
 * </ul>
 *
 * <p>Generated code passes the top-level path as a string. Paths below it are built only if a check fails.
 */
public final class Boundary {
    private Boundary() {}

    /** Normalizes one value; {@code path} describes where it was found, for the error message. */
    @FunctionalInterface
    public interface Element<T> {
        T normalize(T value, Supplier<String> path);
    }

    /** Rejects {@code null}. The element normalizer for strings, boxed numbers, {@link Bytes} and records. */
    public static <T> T notNull(T value, Supplier<String> path) {
        if (value == null) {
            throw new NullPointerException(path.get() + " is null");
        }
        return value;
    }

    public static <T> T notNull(T value, String path) {
        return notNull(value, () -> path);
    }

    public static <T> List<T> list(List<T> value, String path, Element<T> element) {
        return list(value, () -> path, element);
    }

    public static <T> List<T> list(List<T> value, Supplier<String> path, Element<T> element) {
        notNull(value, path);
        if (value instanceof ImmutableList<T> list) {
            return list;
        }
        List<T> result = new ArrayList<>(value.size());
        for (T item : value) {
            int index = result.size();
            result.add(element.normalize(item, () -> path.get() + "[" + index + "]"));
        }
        return ImmutableList.copyOf(result);
    }

    public static <T> Set<T> set(Set<T> value, String path, Element<T> element) {
        return set(value, () -> path, element);
    }

    public static <T> Set<T> set(Set<T> value, Supplier<String> path, Element<T> element) {
        notNull(value, path);
        if (value instanceof ImmutableSet<T> set) {
            return set;
        }
        Set<T> result = new LinkedHashSet<>();
        int i = 0;
        for (T item : value) {
            int index = i++;
            result.add(element.normalize(item, () -> path.get() + "[" + index + "]"));
        }
        return ImmutableSet.copyOf(result);
    }

    public static <K, V> Map<K, V> map(Map<K, V> value, String path, Element<K> key, Element<V> val) {
        return map(value, () -> path, key, val);
    }

    public static <K, V> Map<K, V> map(Map<K, V> value, Supplier<String> path, Element<K> key, Element<V> val) {
        notNull(value, path);
        if (value instanceof ImmutableMap<K, V> map) {
            return map;
        }
        Map<K, V> result = new LinkedHashMap<>();
        int i = 0;
        for (Map.Entry<K, V> entry : value.entrySet()) {
            int index = i++;
            K k = key.normalize(entry.getKey(), () -> path.get() + ".keys[" + index + "]");
            V v = val.normalize(entry.getValue(), () -> path.get() + ".values[" + index + "]");
            result.put(k, v);
        }
        return ImmutableMap.copyOf(result);
    }

    public static <T> Optional<T> option(Optional<T> value, String path, Element<T> element) {
        return option(value, () -> path, element);
    }

    public static <T> Optional<T> option(Optional<T> value, Supplier<String> path, Element<T> element) {
        notNull(value, path);
        return value.isPresent() ? Optional.of(element.normalize(value.get(), () -> path.get() + ".get()")) : value;
    }

    public static <T, E> Result<T, E> result(Result<T, E> value, String path, Element<T> ok, Element<E> err) {
        return result(value, () -> path, ok, err);
    }

    public static <T, E> Result<T, E> result(
            Result<T, E> value, Supplier<String> path, Element<T> ok, Element<E> err) {
        notNull(value, path);
        if (value instanceof Result.Ok<T, E> o) {
            return Result.ok(ok.normalize(o.value(), () -> path.get() + ".value()"));
        }
        return Result.err(err.normalize(((Result.Err<T, E>) value).error(), () -> path.get() + ".error()"));
    }

    public static <A, B> Pair<A, B> pair(Pair<A, B> value, String path, Element<A> first, Element<B> second) {
        return pair(value, () -> path, first, second);
    }

    public static <A, B> Pair<A, B> pair(
            Pair<A, B> value, Supplier<String> path, Element<A> first, Element<B> second) {
        notNull(value, path);
        return Pair.of(first.normalize(value.first(), () -> path.get() + ".first()"),
                second.normalize(value.second(), () -> path.get() + ".second()"));
    }
}
