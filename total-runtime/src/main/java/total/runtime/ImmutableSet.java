package total.runtime;

import java.util.AbstractSet;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The set class Total builds. Iterates in insertion order, follows the {@link Set} contract for {@code equals} and
 * {@code hashCode}, and throws {@link UnsupportedOperationException} from every mutating method.
 */
final class ImmutableSet<E> extends AbstractSet<E> {
    private static final ImmutableSet<?> EMPTY = new ImmutableSet<>(new LinkedHashSet<>());

    private final Set<E> elements;

    /** Takes ownership of {@code elements}, which must not be modified later. */
    private ImmutableSet(LinkedHashSet<E> elements) {
        this.elements = Collections.unmodifiableSet(elements);
    }

    @SuppressWarnings("unchecked")
    static <E> ImmutableSet<E> empty() {
        return (ImmutableSet<E>) EMPTY;
    }

    /** Wraps a set the caller built and will not touch again. */
    static <E> ImmutableSet<E> wrap(LinkedHashSet<E> elements) {
        return elements.isEmpty() ? empty() : new ImmutableSet<>(elements);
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
