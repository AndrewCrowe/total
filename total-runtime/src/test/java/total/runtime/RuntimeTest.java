package total.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RuntimeTest {

    @Test
    void resultApi() {
        Result<Integer, String> ok = Result.ok(2);
        Result<Integer, String> err = Result.err("bad");
        assertTrue(ok.isOk());
        assertTrue(err.isErr());
        assertEquals(Result.ok(3), ok.map(x -> x + 1));
        assertEquals(err, err.map(x -> x + 1));
        assertEquals(Result.err(3), err.mapErr(String::length));
        assertEquals(Result.ok(4), ok.flatMap(x -> Result.ok(x * 2)));
        assertEquals(7, err.orElse(7));
        assertEquals(Optional.of(2), ok.toOptional());
        assertEquals(Optional.of("bad"), err.toErrorOptional());
        TotalErrorException e = assertThrows(TotalErrorException.class, err::orElseThrow);
        assertEquals("bad", e.getMessage());
        assertThrows(IllegalStateException.class, () -> err.orElseThrow(IllegalStateException::new));
        assertEquals(Result.ok(Unit.VALUE), Result.<String>ok());
        assertThrows(NullPointerException.class, () -> Result.ok(null));
    }

    @Test
    void immutableCollectionsFollowJavaContracts() {
        List<Integer> list = Lists.of(1, 2, 3);
        assertEquals(List.of(1, 2, 3), list);
        assertEquals(List.of(1, 2, 3).hashCode(), list.hashCode());
        assertThrows(UnsupportedOperationException.class, () -> list.add(4));
        assertThrows(UnsupportedOperationException.class, () -> list.set(0, 4));
        assertThrows(UnsupportedOperationException.class, list::clear);

        Set<Integer> set = Sets.of(3, 1, 3, 2);
        assertEquals(List.of(3, 1, 2), new ArrayList<>(set));
        assertEquals(Set.of(1, 2, 3), set);
        assertThrows(UnsupportedOperationException.class, () -> set.remove(1));

        Map<String, Integer> map = Maps.ofEntries(Map.entry("b", 1), Map.entry("a", 2), Map.entry("b", 3));
        assertEquals(List.of("b", "a"), new ArrayList<>(map.keySet()));
        assertEquals(Map.of("b", 1, "a", 2), map);
        assertThrows(UnsupportedOperationException.class, () -> map.put("c", 1));
        assertThrows(UnsupportedOperationException.class, () -> map.entrySet().iterator().next().setValue(9));
    }

    @Test
    void listOperations() {
        List<Integer> xs = Lists.of(3, 1, 2);
        assertEquals(List.of(6, 2, 4), Lists.map(xs, x -> x * 2));
        assertEquals(List.of(3, 2), Lists.filter(xs, x -> x > 1));
        assertEquals(6L, Lists.reduce(xs, 0L, (acc, x) -> acc + x));
        assertEquals(List.of(3, 3, 1, 1, 2, 2), Lists.flatMap(xs, x -> List.of(x, x)));
        assertEquals(Optional.of(1), Lists.find(xs, x -> x < 2));
        assertTrue(Lists.any(xs, x -> x == 2));
        assertFalse(Lists.all(xs, x -> x > 1));
        assertEquals(Optional.of(3), Lists.first(xs));
        assertEquals(Optional.of(2), Lists.last(xs));
        assertEquals(Optional.empty(), Lists.first(Lists.of()));
        assertEquals(Optional.of(1), Lists.at(xs, 1));
        assertEquals(Optional.empty(), Lists.at(xs, 3));
        assertEquals(Optional.empty(), Lists.at(xs, -1));
        assertEquals(List.of(1, 2), Lists.rest(xs));
        assertEquals(List.of(), Lists.rest(Lists.of()));
        assertEquals(List.of(3, 1), Lists.take(xs, 2));
        assertEquals(List.of(), Lists.take(xs, -1));
        assertEquals(xs, Lists.take(xs, 10));
        assertEquals(List.of(2), Lists.drop(xs, 2));
        assertEquals(xs, Lists.drop(xs, -5));
        assertEquals(List.of(3, 1, 2, 9), Lists.append(xs, 9));
        assertEquals(List.of(9, 3, 1, 2), Lists.prepend(xs, 9));
        assertEquals(List.of(3, 1, 2, 3), Lists.concat(xs, Lists.of(3)));
        assertEquals(List.of(1, 2, 3), Lists.sortedBy(xs, x -> x));
        assertEquals(List.of(2, 1, 3), Lists.reversed(xs));
        assertEquals(List.of(1, 2), Lists.distinct(Lists.of(1, 2, 1)));
        assertEquals(List.of(0, 1, 2), Lists.range(0, 3));
        assertEquals(List.of(), Lists.range(3, 0));
        assertEquals(List.of(Pair.of(3, "a"), Pair.of(1, "b")), Lists.zip(xs, Lists.of("a", "b")));
    }

    @Test
    void sortedByIsStableAndTotalOnDoubles() {
        List<String> words = Lists.of("bb", "a", "cc", "d");
        assertEquals(List.of("a", "d", "bb", "cc"), Lists.sortedBy(words, String::length));
        List<Double> ds = Lists.of(Double.NaN, 1.0, -0.0, 0.0);
        assertEquals(List.of(-0.0, 0.0, 1.0, Double.NaN), Lists.sortedBy(ds, d -> d));
    }

    @Test
    void groupByKeepsFirstOccurrenceOrder() {
        Map<Integer, List<String>> groups = Lists.groupBy(Lists.of("bb", "a", "cc", "d"), String::length);
        assertEquals(List.of(2, 1), new ArrayList<>(groups.keySet()));
        assertEquals(List.of("bb", "cc"), groups.get(2));
    }

    @Test
    void mapOperations() {
        Map<String, Integer> m = Maps.ofEntries(Map.entry("a", 1), Map.entry("b", 2));
        assertEquals(Optional.of(1), Maps.get(m, "a"));
        assertEquals(Optional.empty(), Maps.get(m, "z"));
        Map<String, Integer> m2 = Maps.with(m, "a", 5);
        assertEquals(List.of("a", "b"), new ArrayList<>(m2.keySet()));
        assertEquals(5, m2.get("a"));
        assertEquals(1, m.get("a"));
        assertEquals(Map.of("b", 2), Maps.without(m, "a"));
        assertEquals(List.of(Pair.of("a", 1), Pair.of("b", 2)), Maps.entries(m));
        assertEquals(List.of(1, 2), Maps.values(m));
        assertEquals(Set.of("a", "b"), Maps.keySet(m));
    }

    @Test
    void mapsCombine() {
        Map<String, Integer> m = Maps.ofEntries(Map.entry("a", 1), Map.entry("b", 2));
        Map<String, Integer> other = Maps.ofEntries(Map.entry("c", 30), Map.entry("b", 20));

        Map<String, Integer> put = Maps.putAll(m, other);
        assertEquals(List.of(Pair.of("a", 1), Pair.of("b", 20), Pair.of("c", 30)), Maps.entries(put));

        Map<String, Integer> merged = Maps.merge(m, other, Integer::sum);
        assertEquals(List.of(Pair.of("a", 1), Pair.of("b", 22), Pair.of("c", 30)), Maps.entries(merged));
        assertEquals(Map.of("a", 1, "b", 2), m);

        assertEquals(Map.of("b", 2), Maps.withoutAll(m, Sets.of("a", "z")));
        assertEquals(m, Maps.withoutAll(m, Sets.of()));
    }

    @Test
    void stringOperations() {
        assertEquals(Optional.of(1), Strings.find("abc", "b"));
        assertEquals(Optional.empty(), Strings.find("abc", "z"));
        assertEquals(Optional.of("bc"), Strings.slice("abc", 1, 3));
        assertEquals(Optional.empty(), Strings.slice("abc", 2, 1));
        assertEquals(Optional.empty(), Strings.slice("abc", 0, 4));
    }

    @Test
    void numberOperations() {
        assertEquals(Optional.of(3), Numbers.divide(7, 2));
        assertEquals(Optional.empty(), Numbers.divide(7, 0));
        assertEquals(Optional.of(Integer.MIN_VALUE), Numbers.divide(Integer.MIN_VALUE, -1));
        assertEquals(Optional.of(1L), Numbers.remainder(7L, 2L));
        assertEquals(Optional.empty(), Numbers.remainder(7L, 0L));
        assertEquals(Optional.of(5), Numbers.toInt(5L));
        assertEquals(Optional.empty(), Numbers.toInt(1L << 40));
        assertEquals(Optional.of(-12), Numbers.parseInt("-12"));
        assertEquals(Optional.empty(), Numbers.parseInt("12x"));
        assertEquals(Optional.empty(), Numbers.parseLong(""));
        assertEquals(Optional.of(Result.ok(5)), Optional.of(Options.orErr(Optional.of(5), "missing")));
        assertEquals(Result.err("missing"), Options.orErr(Optional.empty(), "missing"));
    }

    @Test
    void bytesReadsAreBoundsChecked() {
        Bytes b = Bytes.of(0x89, 0x50, 0x4E, 0x47, 0xFF);
        assertEquals(5, b.size());
        assertEquals(Optional.of(0x89), b.getUint8(0));
        assertEquals(Optional.empty(), b.getUint8(5));
        assertEquals(Optional.empty(), b.getUint8(-1));
        assertEquals(Optional.of(0x8950), b.getUint16BE(0));
        assertEquals(Optional.of(0x5089), b.getUint16LE(0));
        assertEquals(Optional.of(0x89504E47L), b.getUint32BE(0));
        assertEquals(Optional.of(0x89504E47), b.getInt32BE(0));
        assertEquals(Optional.of(0xFF474E50L), b.getUint32LE(1));
        assertEquals(Optional.empty(), b.getUint32BE(2));
        assertEquals(Optional.empty(), b.getUint32BE(Integer.MAX_VALUE));
        assertEquals(Optional.of(Bytes.of(0x4E, 0x47)), b.slice(2, 2));
        assertEquals(Optional.empty(), b.slice(4, 2));
        assertEquals(Optional.empty(), b.slice(0, -1));
        assertEquals(List.of(0x89, 0x50, 0x4E, 0x47, 0xFF), b.toList());
        assertEquals(Bytes.of(1, 2, 3), Bytes.of(1).concat(Bytes.of(2, 3)));
        assertEquals(Optional.empty(), Bytes.fromList(List.of(1, 256)));
        assertEquals("Bytes[89 50 4e 47 ff]", b.toString());
        assertThrows(IllegalArgumentException.class, () -> Bytes.of(256));
    }

    @Test
    void bytesCopiesOnTheWayInAndOut() {
        byte[] raw = {1, 2};
        Bytes b = Bytes.copyOf(raw);
        raw[0] = 9;
        assertEquals(Optional.of(1), b.getUint8(0));
        b.toByteArray()[1] = 9;
        assertEquals(Optional.of(2), b.getUint8(1));
    }

    @Test
    void boundaryRejectsNullsWithAPath() {
        List<String> withNull = Arrays.asList("a", null);
        NullPointerException e = assertThrows(NullPointerException.class,
                () -> Boundary.list(withNull, "lines", Boundary::notNull));
        assertEquals("lines[1] is null", e.getMessage());

        List<List<String>> nested = List.of(List.of("a"), Arrays.asList("b", null));
        e = assertThrows(NullPointerException.class,
                () -> Boundary.list(nested, "rows", (row, path) -> Boundary.list(row, path, Boundary::notNull)));
        assertEquals("rows[1][1] is null", e.getMessage());

        Map<String, String> m = new HashMap<>();
        m.put("k", null);
        e = assertThrows(NullPointerException.class,
                () -> Boundary.map(m, "prices", Boundary::notNull, Boundary::notNull));
        assertEquals("prices.values[0] is null", e.getMessage());

        e = assertThrows(NullPointerException.class, () -> Boundary.notNull(null, "name"));
        assertEquals("name is null", e.getMessage());
    }

    @Test
    void boundaryCopiesJavaCollectionsAndKeepsTotalOnes() {
        List<String> mutable = new ArrayList<>(List.of("a", "b"));
        List<String> copy = Boundary.list(mutable, "xs", Boundary::notNull);
        mutable.set(0, "z");
        assertEquals(List.of("a", "b"), copy);
        assertSame(copy, Boundary.list(copy, "xs", Boundary::notNull));
        assertThrows(UnsupportedOperationException.class, () -> copy.add("c"));

        LinkedHashSet<Integer> ordered = new LinkedHashSet<>(List.of(5, 1, 3));
        assertEquals(List.of(5, 1, 3), new ArrayList<>(Boundary.set(ordered, "s", Boundary::notNull)));

        LinkedHashMap<String, Integer> accessOrdered = new LinkedHashMap<>(16, 0.75f, true);
        accessOrdered.put("a", 1);
        accessOrdered.put("b", 2);
        Map<String, Integer> m = Boundary.map(accessOrdered, "m", Boundary::notNull, Boundary::notNull);
        m.get("a");
        assertEquals(List.of("a", "b"), new ArrayList<>(m.keySet()));
    }

    @Test
    void helperResultsAreNotCopiedAgainAtTheBoundary() {
        List<Integer> mapped = Lists.map(Lists.range(0, 3), x -> x * 2);
        assertSame(mapped, Boundary.list(mapped, "xs", Boundary::notNull));
        Set<Integer> filtered = Sets.filter(Sets.of(1, 2, 3), x -> x > 1);
        assertSame(filtered, Boundary.set(filtered, "s", Boundary::notNull));
        Map<Boolean, List<Integer>> groups = Lists.groupBy(Lists.of(1, 2, 3), x -> x % 2 == 0);
        assertSame(groups, Boundary.map(groups, "m", Boundary::notNull, Boundary::notNull));
        assertSame(groups.get(false), Boundary.list(groups.get(false), "g", Boundary::notNull));
        assertThrows(UnsupportedOperationException.class, () -> {
            var it = filtered.iterator();
            it.next();
            it.remove();
        });
    }

    @Test
    void boundaryBuildsPathsOnlyOnFailure() {
        int[] built = {0};
        Boundary.list(List.of("a", "b"), "xs", (item, path) -> item);
        Boundary.list(List.of("a", "b"), () -> {
            built[0]++;
            return "xs";
        }, Boundary::notNull);
        assertEquals(0, built[0]);
    }
}
