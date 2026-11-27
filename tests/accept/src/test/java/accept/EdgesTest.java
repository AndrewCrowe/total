package accept;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EdgesTest {
    @Test
    void boxedEqualityComparesValues() {
        // 1000 is outside the Integer cache, so reference comparison would say false.
        assertEquals(List.of(true, false), Edges.pairsEqual(List.of(1000, 5), List.of(1000, 6)));
        assertEquals(Optional.of(true), Edges.firstsEqual(List.of(100_000L), List.of(100_000L)));
        assertTrue(Edges.reducedEqual(List.of(600, 400), List.of(1000)));
        assertFalse(Edges.reducedEqual(List.of(600), List.of(1000)));
    }

    @Test
    void questionMarkInElseIfIsConditional() {
        assertEquals(Optional.of("empty"), Edges.classify("", "not a number"));
        assertEquals(Optional.empty(), Edges.classify("x", "not a number"));
        assertEquals(Optional.of("big"), Edges.classify("x", "11"));
        assertEquals(Optional.of("small"), Edges.classify("x", "3"));
    }

    @Test
    void temporariesDoNotHideConstants() {
        assertEquals(Optional.of(10), Edges.shadowedConstant("3"));
        assertEquals(1, Edges.documented());
    }
}
