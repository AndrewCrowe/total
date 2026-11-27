// expect: T001 at 6:9
package reject;

int check(int x) {
    if (x < 0) {
        throw IllegalArgument("negative");
    }
    return x;
}
