package total.runtime;

import java.util.AbstractSet;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collector;
import java.util.stream.Collectors;

/**
 * The set class Total builds. Iterates in insertion order, follows the {@link Set} contract for {@code equals} and
 * {@code hashCode}, and throws {@link UnsupportedOperationException} from every mutating method.
 *
 * <p>Total cannot use {@link Set#copyOf}, which does not keep insertion order.
 */
final class ImmutableSet<E> extends AbstractSet<E> {
    private static final ImmutableSet<?> EMPTY = new ImmutableSet<>(new LinkedHashSet<>());

    /** An unmodifiable view of a set no one else holds: every factory copies into a fresh set. */
    private final Set<E> elements;

    private ImmutableSet(LinkedHashSet<E> elements) {
        this.elements = Collections.unmodifiableSet(elements);
    }

    @SuppressWarnings("unchecked")
    static <E> ImmutableSet<E> empty() {
        return (ImmutableSet<E>) EMPTY;
    }

    /**
     * A copy of {@code source} in its iteration order, which must contain no {@code null}; an {@code ImmutableSet}
     * is returned as is. Repeated elements keep their first position.
     */
    static <E> ImmutableSet<E> copyOf(Collection<? extends E> source) {
        if (source instanceof ImmutableSet<? extends E> set) {
            @SuppressWarnings("unchecked")
            ImmutableSet<E> same = (ImmutableSet<E>) set;
            return same;
        }
        return source.isEmpty() ? empty() : new ImmutableSet<>(new LinkedHashSet<>(source));
    }

    /** Collects a stream of non-null elements, in encounter order. */
    static <E> Collector<E, ?, Set<E>> collector() {
        return Collectors.collectingAndThen(Collectors.toCollection(LinkedHashSet::new), ImmutableSet::copyOf);
    }

    @Override
    public Iterator<E> iterator() {
        return elements.iterator();
    }

    @Override
    public int size() {
        return elements.size();
    }

    @Override
    public boolean contains(Object o) {
        return elements.contains(o);
    }
}
