package total.runtime;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.RandomAccess;
import java.util.stream.Collector;
import java.util.stream.Collectors;

/**
 * The list class Total builds. Follows the {@link List} contract for {@code equals} and {@code hashCode}; every
 * mutating method throws {@link UnsupportedOperationException}. Elements are never {@code null}.
 *
 * <p>{@link Boundary} recognizes this class and does not copy it again, which is why Total does not use
 * {@link java.util.Collections#unmodifiableList}: a view like that may be backed by a list its creator still
 * changes.
 */
final class ImmutableList<E> extends AbstractList<E> implements RandomAccess {
    private static final ImmutableList<?> EMPTY = new ImmutableList<>(new ArrayList<>());

    /** Never shared: every factory copies into a fresh list. */
    private final ArrayList<E> elements;

    private ImmutableList(ArrayList<E> elements) {
        this.elements = elements;
    }

    @SuppressWarnings("unchecked")
    static <E> ImmutableList<E> empty() {
        return (ImmutableList<E>) EMPTY;
    }

    /** A copy of {@code source}, which must contain no {@code null}; an {@code ImmutableList} is returned as is. */
    static <E> ImmutableList<E> copyOf(Collection<? extends E> source) {
        if (source instanceof ImmutableList<? extends E> list) {
            @SuppressWarnings("unchecked")
            ImmutableList<E> same = (ImmutableList<E>) list;
            return same;
        }
        return source.isEmpty() ? empty() : new ImmutableList<>(new ArrayList<>(source));
    }

    /** Collects a stream of non-null elements, in encounter order. */
    static <E> Collector<E, ?, List<E>> collector() {
        return Collectors.collectingAndThen(Collectors.toCollection(ArrayList::new), ImmutableList::copyOf);
    }

    @Override
    public E get(int index) {
        return elements.get(index);
    }

    @Override
    public int size() {
        return elements.size();
    }

    @Override
    public Object[] toArray() {
        return elements.toArray();
    }
}
