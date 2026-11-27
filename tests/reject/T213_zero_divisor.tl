// expect: T213 at 5:14
package reject;

int broken(int x) {
    return x / 0;
}
