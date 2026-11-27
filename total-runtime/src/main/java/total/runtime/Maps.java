package total.runtime;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BinaryOperator;

/** Map operations used by generated code. Maps iterate in insertion order; no method throws. */
public final class Maps {
    private Maps() {}

    /**
     * A map of the given entries in order. Unlike {@link Map#ofEntries}, duplicate keys are allowed: the first
     * entry is kept.
     */
    @SafeVarargs
    public static <K, V> Map<K, V> ofEntries(Map.Entry<K, V>... entries) {
        Map<K, V> result = new LinkedHashMap<>();
        for (Map.Entry<K, V> entry : entries) {
            result.putIfAbsent(Objects.requireNonNull(entry.getKey()), Objects.requireNonNull(entry.getValue()));
        }
        return ImmutableMap.copyOf(result);
    }

    public static <K, V> Map<K, V> of() {
        return ImmutableMap.empty();
    }

    /** The value for {@code key}, or empty. Replaces {@link Map#get}, which returns {@code null}. */
    public static <K, V> Optional<V> get(Map<K, V> map, K key) {
        return Optional.ofNullable(map.get(key));
    }

    public static <K, V> Set<K> keySet(Map<K, V> map) {
        return ImmutableSet.copyOf(map.keySet());
    }

    public static <K, V> List<V> values(Map<K, V> map) {
        return ImmutableList.copyOf(map.values());
    }

    public static <K, V> List<Pair<K, V>> entries(Map<K, V> map) {
        return map.entrySet().stream()
                .map(entry -> Pair.of(entry.getKey(), entry.getValue()))
                .collect(ImmutableList.collector());
    }

    /** A copy with {@code key} mapped to {@code value}. An existing key keeps its position. Replaces {@code put}. */
    public static <K, V> Map<K, V> with(Map<K, V> map, K key, V value) {
        Map<K, V> result = new LinkedHashMap<>(map);
        result.put(Objects.requireNonNull(key), Objects.requireNonNull(value));
        return ImmutableMap.copyOf(result);
    }

    /** A copy without {@code key}. Replaces {@code remove}. */
    public static <K, V> Map<K, V> without(Map<K, V> map, K key) {
        Map<K, V> result = new LinkedHashMap<>(map);
        result.remove(key);
        return ImmutableMap.copyOf(result);
    }

    /**
     * A copy with every entry of {@code other} added. Where both maps have a key, the value from {@code other}
     * wins and the key keeps its position in {@code map}; new keys follow in {@code other}'s order.
     */
    public static <K, V> Map<K, V> putAll(Map<K, V> map, Map<K, V> other) {
        Map<K, V> result = new LinkedHashMap<>(map);
        result.putAll(other);
        return ImmutableMap.copyOf(result);
    }

    /** A copy without any of {@code keys}. */
    public static <K, V> Map<K, V> withoutAll(Map<K, V> map, Set<K> keys) {
        Map<K, V> result = new LinkedHashMap<>(map);
        result.keySet().removeAll(keys);
        return ImmutableMap.copyOf(result);
    }

    /**
     * A copy with every entry of {@code other} added. Where both maps have a key, its value is
     * {@code resolve(valueInMap, valueInOther)} and the key keeps its position in {@code map}; new keys follow in
     * {@code other}'s order.
     */
    public static <K, V> Map<K, V> merge(Map<K, V> map, Map<K, V> other, BinaryOperator<V> resolve) {
        Map<K, V> result = new LinkedHashMap<>(map);
        for (Map.Entry<K, V> entry : other.entrySet()) {
            result.merge(entry.getKey(), entry.getValue(), (a, b) -> Objects.requireNonNull(resolve.apply(a, b)));
        }
        return ImmutableMap.copyOf(result);
    }
}
