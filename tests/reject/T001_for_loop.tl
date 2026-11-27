// expect: T001 at 6:5
package reject;

int sum(List<int> xs) {
    long total = 0;
    for (int x : xs) {
        total = total + x;
    }
    return total;
}
