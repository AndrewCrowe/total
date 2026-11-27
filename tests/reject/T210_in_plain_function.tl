// expect: T210 at 5:14
package reject;

int orZero(Option<int> x) {
    val v = x?;
    return v;
}
