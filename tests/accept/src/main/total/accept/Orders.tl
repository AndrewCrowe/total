package accept;

import accept.model.Order;
import accept.model.OrderLine;
import accept.model.Model;

long total(Order order) {
    return order.lines().reduce(0L, (acc, line) -> acc + line.quantity() * line.priceCents());
}

Order withLine(Order order, OrderLine line) {
    return Order(order.id(), order.lines().append(line), order.note(), order.tags());
}

Order blank() {
    return Model.empty("blank");
}

String noteOr(Order order, String fallback) {
    return order.note().orElse(fallback);
}

int tagCount(Map<String, Set<int>> tags, List<List<String>> unused) {
    return tags.values().reduce(0, (acc, s) -> acc + s.size());
}
