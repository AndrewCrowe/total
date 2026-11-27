package com.example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class TaxTest {
    @Test
    void totalsLinesAndAppliesTax() {
        List<OrderLine> lines = List.of(new OrderLine("apple", 3, 50), new OrderLine("pear", 1, 125));
        assertEquals(275, Tax.totalCents(lines, 0));
        assertEquals(298, Tax.totalCents(lines, 825));
    }

    @Test
    void roundsHalfUp() {
        assertEquals(101, Rates.applyBasisPoints(100, 50));
        assertEquals(100, Rates.applyBasisPoints(100, 49));
    }

    @Test
    void javaCallersPassMutableListsSafely() {
        Checkout checkout = new Checkout().add("apple", 2, 100);
        assertEquals(200, checkout.totalCents(0));
        checkout.add("pear", 1, 50);
        assertEquals(250, checkout.totalCents(0));
    }

    @Test
    void nullsAreRejectedAtTheBoundaryWithAPath() {
        NullPointerException e = assertThrows(NullPointerException.class,
                () -> Tax.totalCents(Arrays.asList(new OrderLine("a", 1, 1), null), 0));
        assertEquals("lines[1] is null", e.getMessage());
        assertThrows(NullPointerException.class, () -> new OrderLine(null, 1, 1));
    }
}
