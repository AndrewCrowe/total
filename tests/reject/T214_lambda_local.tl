// expect: T214 at 5:13
package reject;

int apply(int x) {
    return (y -> y * 2) + x;
}
