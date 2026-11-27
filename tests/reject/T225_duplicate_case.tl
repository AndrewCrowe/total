// expect: T225 at 7:14
package reject;

String name(int x) {
    return switch (x) {
        case 1 -> "one";
        case 1 -> "uno";
        default -> "other";
    };
}
