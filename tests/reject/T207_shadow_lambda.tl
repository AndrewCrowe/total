// expect: T207 at 5:19
package reject;

List<int> scale(List<int> xs, int x) {
    return xs.map(x -> x * 2);
}
