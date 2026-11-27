package total.runtime;

import java.util.AbstractMap;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The map class Total builds. Iterates in insertion order, follows the {@link Map} contract for {@code equals} and
 * {@code hashCode}, and throws {@link UnsupportedOperationException} from every mutating method.
 */
final class ImmutableMap<K, V> extends AbstractMap<K, V> {
    private static final ImmutableMap<?, ?> EMPTY = new ImmutableMap<>(new LinkedHashMap<>());

    private final Map<K, V> entries;

    /** Takes ownership of {@code entries}, which must be insertion-ordered and must not be modified later. */
    private ImmutableMap(LinkedHashMap<K, V> entries) {
        this.entries = Collections.unmodifiableMap(entries);
    }

    @SuppressWarnings("unchecked")
    static <K, V> ImmutableMap<K, V> empty() {
        return (ImmutableMap<K, V>) EMPTY;
    }

    /** Wraps a map the caller built and will not touch again. */
    static <K, V> ImmutableMap<K, V> wrap(LinkedHashMap<K, V> entries) {
        return entries.isEmpty() ? empty() : new ImmutableMap<>(entries);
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
