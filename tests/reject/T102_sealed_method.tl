// expect: T102 at 5:5
package reject;

sealed interface Shape permits Circle {
    double area();
}

record Circle(double radius) implements Shape {}
