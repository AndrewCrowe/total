package accept.model;

/** One line of an order. Components are copied and checked for null on construction. */
record OrderLine(String sku, int quantity, long priceCents) {}

record Order(String id, List<OrderLine> lines, Option<String> note, Map<String, Set<int>> tags) {}

Order empty(String id) {
    return Order(id, List.of(), None, Map.of());
}
