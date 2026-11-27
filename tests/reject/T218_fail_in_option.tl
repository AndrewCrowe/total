// expect: T218 at 6:9
package reject;

Option<int> positive(int x) {
    if (x < 0) {
        fail "negative";
    }
    return Some(x);
}
