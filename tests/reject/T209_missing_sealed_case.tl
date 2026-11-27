// expect: T209 at 11:12
package reject;

sealed interface Shape permits Circle, Square {}

record Circle(double radius) implements Shape {}

record Square(double side) implements Shape {}

double area(Shape s) {
    return switch (s) {
        case Circle c -> 3.14159 * c.radius() * c.radius();
    };
}
