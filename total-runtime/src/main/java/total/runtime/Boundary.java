package total.runtime;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Normalizes values that Java passes into Total, before any Total code runs.
 *
 * <ul>
 *   <li>A {@code null} anywhere throws {@link NullPointerException} naming its path, such as {@code lines[3]}.
 *   <li>Collections Java built are checked and copied once into Total's immutable classes, keeping the caller's
 *       iteration order. Collections Total built are returned as they are.
 *   <li>Total records are not walked: their constructors already rejected {@code null} and copied collections.
 * </ul>
 */
public final class Boundary {
    private Boundary() {}

    /** Normalizes one value found at {@code path}. */
    @FunctionalInterface
    public interface Element<T> {
        T normalize(T value, String path);
    }

    /** Rejects {@code null}. The element normalizer for strings, boxed numbers, {@link Bytes} and records. */
    public static <T> T notNull(T value, String path) {
        if (value == null) {
            throw new NullPointerException(path + " is null");
        }
        return value;
    }

    public static <T> List<T> list(List<T> value, String path, Element<T> element) {
        notNull(value, path);
        if (value instanceof ImmutableList<T> list) {
            return list;
        }
        Object[] result = new Object[value.size()];
        int i = 0;
        for (T item : value) {
            if (i == result.length) {
                throw new IllegalStateException(path + " changed size while it was being copied");
            }
            result[i] = element.normalize(item, path + "[" + i + "]");
            i++;
        }
        if (i != result.length) {
            throw new IllegalStateException(path + " changed size while it was being copied");
        }
        return ImmutableList.wrap(result);
    }

    public static <T> Set<T> set(Set<T> value, String path, Element<T> element) {
        notNull(value, path);
        if (value instanceof ImmutableSet<T> set) {
            return set;
        }
        LinkedHashSet<T> result = new LinkedHashSet<>();
        int i = 0;
        for (T item : value) {
            result.add(element.normalize(item, path + "[" + i + "]"));
            i++;
        }
        return ImmutableSet.wrap(result);
    }

    public static <K, V> Map<K, V> map(Map<K, V> value, String path, Element<K> key, Element<V> val) {
        notNull(value, path);
        if (value instanceof ImmutableMap<K, V> map) {
            return map;
        }
        LinkedHashMap<K, V> result = new LinkedHashMap<>();
        int i = 0;
        for (Map.Entry<K, V> entry : value.entrySet()) {
            K k = key.normalize(entry.getKey(), path + ".keys[" + i + "]");
            V v = val.normalize(entry.getValue(), path + ".values[" + i + "]");
            result.put(k, v);
            i++;
        }
        return ImmutableMap.wrap(result);
    }

    public static <T> Optional<T> option(Optional<T> value, String path, Element<T> element) {
        notNull(value, path);
        return value.isPresent() ? Optional.of(element.normalize(value.get(), path + ".get()")) : value;
    }

    public static <T, E> Result<T, E> result(Result<T, E> value, String path, Element<T> ok, Element<E> err) {
        notNull(value, path);
        if (value instanceof Result.Ok<T, E> o) {
            return Result.ok(ok.normalize(o.value(), path + ".value()"));
        }
        return Result.err(err.normalize(((Result.Err<T, E>) value).error(), path + ".error()"));
    }

    public static <A, B> Pair<A, B> pair(Pair<A, B> value, String path, Element<A> first, Element<B> second) {
        notNull(value, path);
        return Pair.of(first.normalize(value.first(), path + ".first()"),
                second.normalize(value.second(), path + ".second()"));
    }
}
