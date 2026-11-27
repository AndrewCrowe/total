package total.runtime;

import java.util.AbstractMap;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The map class Total builds. Iterates in insertion order, follows the {@link Map} contract for {@code equals} and
 * {@code hashCode}, and throws {@link UnsupportedOperationException} from every mutating method.
 *
 * <p>Total cannot use {@link Map#copyOf}, which does not keep insertion order.
 */
final class ImmutableMap<K, V> extends AbstractMap<K, V> {
    private static final ImmutableMap<?, ?> EMPTY = new ImmutableMap<>(new LinkedHashMap<>());

    /** An unmodifiable view of a map no one else holds: every factory copies into a fresh map. */
    private final Map<K, V> entries;

    private ImmutableMap(LinkedHashMap<K, V> entries) {
        this.entries = Collections.unmodifiableMap(entries);
    }

    @SuppressWarnings("unchecked")
    static <K, V> ImmutableMap<K, V> empty() {
        return (ImmutableMap<K, V>) EMPTY;
    }

    /**
     * A copy of {@code source} in its iteration order, with no {@code null} keys or values; an
     * {@code ImmutableMap} is returned as is.
     */
    static <K, V> ImmutableMap<K, V> copyOf(Map<? extends K, ? extends V> source) {
        if (source instanceof ImmutableMap<? extends K, ? extends V> map) {
            @SuppressWarnings("unchecked")
            ImmutableMap<K, V> same = (ImmutableMap<K, V>) map;
            return same;
        }
        return source.isEmpty() ? empty() : new ImmutableMap<>(new LinkedHashMap<>(source));
    }

    @Override
    public Set<Entry<K, V>> entrySet() {
        return entries.entrySet();
    }

    @Override
    public int size() {
        return entries.size();
    }

    @Override
    public boolean containsKey(Object key) {
        return entries.containsKey(key);
    }

    @Override
    public V get(Object key) {
        return entries.get(key);
    }
}
