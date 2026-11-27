// expect: T303 at 4:5
package reject;

int abs(int x) {
    if (x < 0) {
        return -x;
    }
    return x;
}
