package total.runtime;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Map operations used by generated code. Maps iterate in insertion order; no method throws. */
public final class Maps {
    private Maps() {}

    /**
     * A map of the given entries in order. Unlike {@link Map#ofEntries}, duplicate keys are allowed: the first
     * entry is kept.
     */
    @SafeVarargs
    public static <K, V> Map<K, V> ofEntries(Map.Entry<K, V>... entries) {
        LinkedHashMap<K, V> result = new LinkedHashMap<>();
        for (Map.Entry<K, V> entry : entries) {
            result.putIfAbsent(Objects.requireNonNull(entry.getKey()), Objects.requireNonNull(entry.getValue()));
        }
        return ImmutableMap.wrap(result);
    }

    public static <K, V> Map<K, V> of() {
        return ImmutableMap.empty();
    }

    /** The value for {@code key}, or empty. Replaces {@link Map#get}, which returns {@code null}. */
    public static <K, V> Optional<V> get(Map<K, V> map, K key) {
        return Optional.ofNullable(map.get(key));
    }

    public static <K, V> Set<K> keySet(Map<K, V> map) {
        return ImmutableSet.wrap(new LinkedHashSet<>(map.keySet()));
    }

    public static <K, V> List<V> values(Map<K, V> map) {
        return ImmutableList.copyOf(map.values());
    }

    public static <K, V> List<Pair<K, V>> entries(Map<K, V> map) {
        Object[] result = new Object[map.size()];
        int i = 0;
        for (Map.Entry<K, V> entry : map.entrySet()) {
            result[i++] = Pair.of(entry.getKey(), entry.getValue());
        }
        return ImmutableList.wrap(result);
    }

    /** A copy with {@code key} mapped to {@code value}. An existing key keeps its position. Replaces {@code put}. */
    public static <K, V> Map<K, V> with(Map<K, V> map, K key, V value) {
        LinkedHashMap<K, V> result = new LinkedHashMap<>(map);
        result.put(Objects.requireNonNull(key), Objects.requireNonNull(value));
        return ImmutableMap.wrap(result);
    }

    /** A copy without {@code key}. Replaces {@code remove}. */
    public static <K, V> Map<K, V> without(Map<K, V> map, K key) {
        LinkedHashMap<K, V> result = new LinkedHashMap<>(map);
        result.remove(key);
        return ImmutableMap.wrap(result);
    }
}
