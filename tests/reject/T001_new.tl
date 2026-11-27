// expect: T001 at 7:12
package reject;

record Point(int x, int y) {}

Point origin() {
    return new Point(0, 0);
}
