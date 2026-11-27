// expect: T201 at 5:48
package reject;

int total(List<int> xs) {
    return xs.reduce(0, (acc, x) -> acc + x) + Other.helper();
}
