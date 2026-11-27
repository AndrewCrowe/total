// expect: T212 at 5:15
package reject;

Option<int> next(Option<int> x) {
    val v = x ?;
    return Some(v + 1);
}
