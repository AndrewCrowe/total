// expect: T209 at 5:12
package reject;

String name(int colorType) {
    return switch (colorType) {
        case 0 -> "Grayscale";
        case 2 -> "Color";
    };
}
