package com.example;

/** One line of an order. Prices are in cents. */
record OrderLine(String productId, int quantity, long unitPriceCents) {}

/** The order total in cents, with tax at {@code rateBasisPoints} (825 means 8.25%). */
long totalCents(List<OrderLine> lines, int rateBasisPoints) {
    long subtotal = lines.reduce(0L, (acc, line) -> acc + lineTotal(line));
    return Rates.applyBasisPoints(subtotal, rateBasisPoints);
}

private long lineTotal(OrderLine line) {
    return line.quantity() * line.unitPriceCents();
}
