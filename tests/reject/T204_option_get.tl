// expect: T204 at 5:14
package reject;

int unwrap(Option<int> x) {
    return x.get();
}
