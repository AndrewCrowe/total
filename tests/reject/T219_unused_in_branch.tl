// expect: T219 at 6:13
package reject;

int clamp(int x) {
    if (x > 100) {
        val capped = 100;
        return 100;
    }
    return x;
}
