// expect: T303 at 8:5
package reject;

int f(int x) {
    return x;
}

int f(long x) {
    return 1;
}
