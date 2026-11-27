package total.runtime;

import java.util.Optional;

/** Arithmetic used by generated code, replacing Java operations that throw. */
public final class Numbers {
    private Numbers() {}

    /** {@code a / b}, or empty if {@code b} is zero. */
    public static Optional<Integer> divide(int a, int b) {
        return b == 0 ? Optional.empty() : Optional.of(a / b);
    }

    /** {@code a / b}, or empty if {@code b} is zero. */
    public static Optional<Long> divide(long a, long b) {
        return b == 0 ? Optional.empty() : Optional.of(a / b);
    }

    /** {@code a % b}, or empty if {@code b} is zero. */
    public static Optional<Integer> remainder(int a, int b) {
        return b == 0 ? Optional.empty() : Optional.of(a % b);
    }

    /** {@code a % b}, or empty if {@code b} is zero. */
    public static Optional<Long> remainder(long a, long b) {
        return b == 0 ? Optional.empty() : Optional.of(a % b);
    }

    /** The value as an {@code int}, or empty if it is out of range. */
    public static Optional<Integer> toInt(long value) {
        return value < Integer.MIN_VALUE || value > Integer.MAX_VALUE ? Optional.empty() : Optional.of((int) value);
    }

    /** Parses a decimal {@code int}, or returns empty. Replaces {@link Integer#parseInt}. */
    public static Optional<Integer> parseInt(String s) {
        try {
            return Optional.of(Integer.parseInt(s));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    /** Parses a decimal {@code long}, or returns empty. Replaces {@link Long#parseLong}. */
    public static Optional<Long> parseLong(String s) {
        try {
            return Optional.of(Long.parseLong(s));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
