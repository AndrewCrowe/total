package total.runtime;

import java.util.Optional;

/**
 * String operations used by generated code, replacing Java methods that throw or return a sentinel. Positions and
 * lengths count UTF-16 code units, as in Java.
 */
public final class Strings {
    private Strings() {}

    /** The position of the first occurrence of {@code part}, or empty. Replaces {@code indexOf}. */
    public static Optional<Integer> find(String s, String part) {
        int index = s.indexOf(part);
        return index < 0 ? Optional.empty() : Optional.of(index);
    }

    /** The characters from {@code start} up to {@code end}, or empty if out of range. Replaces {@code substring}. */
    public static Optional<String> slice(String s, int start, int end) {
        if (start < 0 || end < start || end > s.length()) {
            return Optional.empty();
        }
        return Optional.of(s.substring(start, end));
    }
}
