package accept;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class BasicsTest {
    @Test
    void constantsAreInitializedInDependencyOrder() {
        assertEquals(2_000L, Basics.DOUBLE_LIMIT);
        assertEquals(2_000L, Basics.limits());
        assertEquals(255, Basics.MASK);
        assertEquals(10, Basics.FLAGS);
        assertEquals(Integer.MIN_VALUE, Basics.MIN);
    }

    @Test
    void arithmeticFollowsJava() {
        assertEquals(5, Basics.clamp(5, 0, 10));
        assertEquals(0, Basics.clamp(-3, 0, 10));
        assertEquals(10, Basics.clamp(30, 0, 10));
        assertEquals(2.5, Basics.average(5, 2));
        assertEquals(0.0, Basics.average(5, 0));
        assertEquals(7L, Basics.widen(7));
        assertEquals(4, Basics.halves(7));
        assertEquals(3L, Basics.overLimit(3_500L));
        assertEquals(44, Basics.masked(300));
        assertEquals(14, Basics.maths(3, 7));
        assertEquals(4L, Basics.rounded(2.5));
    }

    @Test
    void stringConcatenationAcceptsPrimitives() {
        assertEquals("Hello, Ada x2 true 0.5", Basics.greet("Ada", 2));
    }

    @Test
    void booleanOperatorsShortCircuitLikeJava() {
        assertTrue(Basics.between(5, 1, 10));
        assertFalse(Basics.between(11, 1, 10));
        assertTrue(Basics.between(Integer.MIN_VALUE, 1, 10));
    }

    @Test
    void failingArithmeticReturnsOption() {
        assertEquals(Optional.of(3), Basics.safeDivide(7, 2));
        assertEquals(Optional.empty(), Basics.safeDivide(7, 0));
        assertEquals(Optional.of(1L), Basics.safeRemainder(7L, 3));
        assertEquals(Optional.empty(), Basics.safeRemainder(7L, 0));
        assertEquals(Optional.of(5), Basics.narrow(5L));
        assertEquals(Optional.empty(), Basics.narrow(1L << 40));
    }
}
