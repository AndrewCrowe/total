package accept;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MaybeTest {
    @Test
    void questionMarkReturnsNoneEarly() {
        assertEquals(Optional.of(5), Maybe.addParsed("2", "3"));
        assertEquals(Optional.empty(), Maybe.addParsed("x", "3"));
        assertEquals(Optional.empty(), Maybe.addParsed("2", "y"));
        assertEquals(Optional.of(12), Maybe.sumOfParsed(List.of("1", "2")));
        assertEquals(Optional.empty(), Maybe.sumOfParsed(List.of("99", "99")));
    }

    @Test
    void optionOperations() {
        assertEquals(Optional.of(4L), Maybe.widenSome(4));
        assertEquals(Optional.of(3), Maybe.firstPositive(List.of(-1, 0, 3, 4)));
        assertEquals(0, Maybe.orZero(Optional.empty()));
        assertEquals(Optional.of(20), Maybe.doubledIfSmall(Optional.of(10)));
        assertEquals(Optional.empty(), Maybe.doubledIfSmall(Optional.of(100)));
        assertEquals(Optional.of(4), Maybe.parseThenHalve("8"));
        assertTrue(Maybe.isNone(Optional.empty()));
        assertFalse(Maybe.isNone(Optional.of(1)));
    }

    @Test
    void switchOverOption() {
        assertEquals("some 3", Maybe.describe(Optional.of(3)));
        assertEquals("none", Maybe.describe(Optional.empty()));
        assertEquals("got x", Maybe.describeStatement(Optional.of("x")));
        assertEquals("nothing", Maybe.describeStatement(Optional.empty()));
        assertEquals(Optional.of(7), Maybe.nested(Optional.of(Optional.of(7))));
        assertEquals(Optional.of(-1), Maybe.nested(Optional.of(Optional.empty())));
        assertEquals(Optional.empty(), Maybe.nested(Optional.empty()));
    }

    @Test
    void boundaryRejectsNull() {
        NullPointerException e = assertThrows(NullPointerException.class, () -> Maybe.describe(null));
        assertEquals("x is null", e.getMessage());
        assertThrows(NullPointerException.class, () -> Maybe.addParsed(null, "1"));
        assertThrows(NullPointerException.class, () -> Maybe.firstPositive(java.util.Arrays.asList(1, null)));
    }
}
