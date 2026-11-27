package accept;

/** A shape is round or polygonal. */
sealed interface Shape permits Circle, Polygon {}

record Circle(double radius) implements Shape {}

sealed interface Polygon extends Shape permits Square, Rect {}

record Square(double side) implements Polygon {}

record Rect(double width, double height) implements Polygon {}

double PI = 3.141592653589793;

double area(Shape s) {
    return switch (s) {
        case Circle(val r) -> PI * r * r;
        case Square sq -> sq.side() * sq.side();
        case Rect(val w, val h) -> w * h;
    };
}

int corners(Shape s) {
    switch (s) {
        case Circle c -> {
            return 0;
        }
        case Polygon p -> {
            return 4;
        }
    }
}

String kind(Shape s) {
    val name = switch (s) {
        case Circle c -> "circle";
        case Polygon p -> polygonKind(p);
    };
    return name;
}

private String polygonKind(Polygon p) {
    return switch (p) {
        case Square s -> "square";
        case Rect(val w, val h) -> "rect " + w + "x" + h;
    };
}

List<double> areas(List<Shape> shapes) {
    return shapes.map(s -> switch (s) {
        case Circle c -> 0.0;
        default -> area(s);
    });
}

boolean sameShape(Shape a, Shape b) {
    return a == b;
}

Shape unit() {
    return Square(1.0);
}

List<Shape> mixed() {
    List<Shape> shapes = List.of(Circle(1.0), Square(2.0));
    return shapes.append(Rect(1.0, 2.0));
}
