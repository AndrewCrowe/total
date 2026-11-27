package total.runtime;

import java.util.AbstractList;
import java.util.Collection;
import java.util.List;
import java.util.RandomAccess;

/**
 * The list class Total builds. Follows the {@link List} contract for {@code equals} and {@code hashCode}; every
 * mutating method throws {@link UnsupportedOperationException}. Elements are never {@code null}.
 */
final class ImmutableList<E> extends AbstractList<E> implements RandomAccess {
    private static final ImmutableList<?> EMPTY = new ImmutableList<>(new Object[0]);

    private final Object[] elements;

    /** Takes ownership of {@code elements}, which must contain no {@code null} and must not be modified later. */
    private ImmutableList(Object[] elements) {
        this.elements = elements;
    }

    @SuppressWarnings("unchecked")
    static <E> ImmutableList<E> empty() {
        return (ImmutableList<E>) EMPTY;
    }

    /** Wraps an array the caller built and will not touch again. */
    static <E> ImmutableList<E> wrap(Object[] elements) {
        return elements.length == 0 ? empty() : new ImmutableList<>(elements);
    }

    static <E> ImmutableList<E> copyOf(Collection<? extends E> elements) {
        if (elements instanceof ImmutableList<? extends E> list) {
            @SuppressWarnings("unchecked")
            ImmutableList<E> same = (ImmutableList<E>) list;
            return same;
        }
        return wrap(elements.toArray());
    }

    @Override
    @SuppressWarnings("unchecked")
    public E get(int index) {
        return (E) elements[index];
    }

    @Override
    public int size() {
        return elements.length;
    }

    @Override
    public Object[] toArray() {
        return elements.clone();
    }
}
