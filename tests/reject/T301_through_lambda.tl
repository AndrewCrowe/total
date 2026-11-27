// expect: T301 at 5:24
package reject;

int depth(List<int> xs) {
    return xs.map(x -> depth(xs.drop(1))).size();
}
