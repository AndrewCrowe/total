package accept;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import total.runtime.Pair;

class CollectionsTest {
    @Test
    void listOperations() {
        assertEquals(List.of(0, 1, 4, 9), Collections.squares(4));
        assertEquals(6L, Collections.sumLong(List.of(1, 2, 3)));
        assertEquals(List.of(8, 4, 2), Collections.evensDescending(List.of(4, 1, 8, 2, 3)));
        assertEquals(List.of("b", "a"), Collections.pipeline(List.of(" a", "b ", "  ", "a")));
        assertEquals(List.of(1, 1, 2, 2), Collections.repeatEach(List.of(1, 2)));
        assertTrue(Collections.checks(List.of(1, 3)));
        assertFalse(Collections.checks(List.of(1, 2)));
        assertEquals(List.of(2, 99, 7), Collections.edits(List.of(1, 2)));
        assertEquals(Optional.of(1 + 3 + 2), Collections.ends(List.of(1, 2, 3)));
        assertEquals(Optional.empty(), Collections.ends(List.of(1)));
    }

    @Test
    void grouping() {
        Map<Integer, List<String>> groups = Collections.byLength(List.of("bb", "a", "cc"));
        assertEquals(List.of(2, 1), new ArrayList<>(groups.keySet()));
        assertEquals(List.of("bb", "cc"), groups.get(2));
        assertEquals(List.of(Pair.of("x", 0), Pair.of("y", 1)), Collections.indexed(List.of("x", "y")));
        assertEquals("x0", Collections.firstOfPair(Pair.of("x", 0)));
    }

    @Test
    void mapsKeepTheFirstDuplicateAndInsertionOrder() {
        Map<String, Integer> m = Collections.inventory();
        assertEquals(Map.of("apples", 3, "pears", 5), m);
        assertEquals(List.of("apples", "pears"), new ArrayList<>(m.keySet()));
        assertEquals(8, Collections.stock(m, "apples"));
        assertEquals(5, Collections.stock(m, "kiwis"));
        Map<String, Integer> restocked = Collections.restock(m);
        assertEquals(List.of("apples", "plums"), new ArrayList<>(restocked.keySet()));
        assertEquals(1, restocked.get("apples"));
        assertEquals(List.of("apples", "pears", "3", "5", "apples=3", "pears=5"), Collections.keysAndValues(m));
        assertEquals(List.of(), Collections.keysAndValues(Map.of()));

        Map<String, Integer> delivery = new LinkedHashMap<>();
        delivery.put("kiwis", 2);
        delivery.put("apples", 4);
        assertEquals(List.of("apples", "pears", "kiwis"), new ArrayList<>(Collections.combined(m, delivery).keySet()));
        assertEquals(Map.of("apples", 7, "pears", 5, "kiwis", 2), Collections.combined(m, delivery));
        assertEquals(Map.of("apples", 4, "kiwis", 2), Collections.overlaid(m, delivery));
    }

    @Test
    void boundaryPreservesTheCallersIterationOrder() {
        LinkedHashMap<String, Integer> ordered = new LinkedHashMap<>();
        ordered.put("z", 1);
        ordered.put("a", 2);
        assertEquals(List.of("z", "a", "1", "2", "z=1", "a=2"), Collections.keysAndValues(ordered));
        Map<String, Integer> withNull = new HashMap<>();
        withNull.put("k", null);
        NullPointerException e = assertThrows(NullPointerException.class, () -> Collections.stock(withNull, "k"));
        assertEquals("m.values[0] is null", e.getMessage());
    }

    @Test
    void sets() {
        Set<Integer> result = Collections.setOps(new LinkedHashSet<>(List.of(1, 2, 60)));
        assertEquals(List.of(600, 1000), new ArrayList<>(result));
        assertEquals(Set.of(0, 1), Collections.setOps(Set.of(1)));
    }

    @Test
    void literalsAndEmptyCollections() {
        assertEquals(List.of(1L, 2L, 3L), Collections.widenedElements());
        assertEquals(List.of(Optional.of(1), Optional.empty()), Collections.options());
        assertEquals(List.of(1), Collections.emptyThenAppend());
        assertEquals(List.of(List.of(), List.of(0), List.of(0, 1)), Collections.nestedLists(3));
    }

    @Test
    void returnedCollectionsAreImmutable() {
        List<Integer> squares = Collections.squares(3);
        assertThrows(UnsupportedOperationException.class, () -> squares.add(1));
    }
}
