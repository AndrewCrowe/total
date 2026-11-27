// expect: T302 at 4:13
package reject;

int LIMIT = compute();

int compute() {
    return LIMIT * 2;
}
