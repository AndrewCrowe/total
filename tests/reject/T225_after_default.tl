// expect: T225 at 7:14
package reject;

String describe(Option<int> x) {
    return switch (x) {
        default -> "any";
        case None -> "none";
    };
}
