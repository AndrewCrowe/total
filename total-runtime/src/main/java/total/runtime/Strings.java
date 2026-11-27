package total.runtime;

import java.util.ArrayList;
import java.util.List;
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

    /**
     * Splits on a literal separator, keeping empty parts, so {@code "a,,b,"} gives {@code ["a", "", "b", ""]}.
     * An empty separator returns the whole string as the only part. Replaces {@code split}, which takes a regex
     * and drops trailing empty parts.
     */
    public static List<String> splitOn(String s, String separator) {
        if (separator.isEmpty()) {
            return Lists.of(s);
        }
        List<String> parts = new ArrayList<>();
        int start = 0;
        int index;
        while ((index = s.indexOf(separator, start)) >= 0) {
            parts.add(s.substring(start, index));
            start = index + separator.length();
        }
        parts.add(s.substring(start));
        return ImmutableList.copyOf(parts);
    }
}
