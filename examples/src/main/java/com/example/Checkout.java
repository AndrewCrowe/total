package com.example;

import java.util.ArrayList;
import java.util.List;

/** A Java caller with mutable state of its own, passing it to Total. */
public final class Checkout {
    private final List<OrderLine> lines = new ArrayList<>();

    public Checkout add(String productId, int quantity, long unitPriceCents) {
        lines.add(new OrderLine(productId, quantity, unitPriceCents));
        return this;
    }

    public long totalCents(int rateBasisPoints) {
        return Tax.totalCents(lines, rateBasisPoints);
    }
}
