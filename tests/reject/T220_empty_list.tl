// expect: T220 at 5:14
package reject;

int count() {
    val xs = List.of();
    return xs.size();
}
