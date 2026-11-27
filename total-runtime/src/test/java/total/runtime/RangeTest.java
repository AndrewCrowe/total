package total.runtime;

import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class RangeTest {
    @Test
    void hugeRangesFailAsTheJvmWouldInsteadOfOverflowing() {
        assertThrows(OutOfMemoryError.class, () -> Lists.range(Integer.MIN_VALUE, Integer.MAX_VALUE));
    }
}
