// expect: T219 at 5:9
package reject;

int area(int w, int h) {
    val perimeter = 2 * (w + h);
    return w * h;
}
