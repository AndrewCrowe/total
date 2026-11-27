package accept;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ShapesTest {
    @Test
    void sealedSwitches() {
        assertEquals(4.0, Shapes.area(new Square(2.0)));
        assertEquals(6.0, Shapes.area(new Rect(2.0, 3.0)));
        assertEquals(Math.PI, Shapes.area(new Circle(1.0)), 1e-12);
        assertEquals(0, Shapes.corners(new Circle(1.0)));
        assertEquals(4, Shapes.corners(new Rect(1.0, 1.0)));
        assertEquals("circle", Shapes.kind(new Circle(1.0)));
        assertEquals("square", Shapes.kind(new Square(1.0)));
        assertEquals("rect 1.0x2.0", Shapes.kind(new Rect(1.0, 2.0)));
        assertEquals(List.of(0.0, 4.0), Shapes.areas(List.of(new Circle(5.0), new Square(2.0))));
    }

    @Test
    void recordsCompareByValue() {
        assertTrue(Shapes.sameShape(new Square(1.0), Shapes.unit()));
        assertFalse(Shapes.sameShape(new Square(1.0), new Rect(1.0, 1.0)));
        assertEquals(List.of(new Circle(1.0), new Square(2.0), new Rect(1.0, 2.0)), Shapes.mixed());
    }

    @Test
    void recordsRejectNull() {
        assertThrows(NullPointerException.class, () -> Shapes.area(null));
    }
}
