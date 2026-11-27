package accept;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import accept.model.Order;
import accept.model.OrderLine;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OrdersTest {
    @Test
    void recordsCopyTheirCollections() {
        List<OrderLine> lines = new ArrayList<>(List.of(new OrderLine("a", 2, 150)));
        Order order = new Order("o1", lines, Optional.empty(), Map.of());
        lines.add(new OrderLine("b", 1, 1));
        assertEquals(1, order.lines().size());
        assertThrows(UnsupportedOperationException.class, () -> order.lines().add(new OrderLine("c", 1, 1)));
        assertEquals(300L, Orders.total(order));
    }

    @Test
    void recordsRejectNullComponents() {
        NullPointerException e = assertThrows(NullPointerException.class, () -> new OrderLine(null, 1, 1));
        assertEquals("sku", e.getMessage());
        assertThrows(NullPointerException.class, () -> new Order("o", null, Optional.empty(), Map.of()));
    }

    @Test
    void crossPackageCalls() {
        Order order = Orders.withLine(Orders.blank(), new OrderLine("x", 3, 10));
        assertEquals("blank", order.id());
        assertEquals(30L, Orders.total(order));
        assertEquals("none", Orders.noteOr(order, "none"));
        assertEquals(3, Orders.tagCount(Map.of("a", Set.of(1, 2), "b", Set.of(3)), List.of()));
    }
}
