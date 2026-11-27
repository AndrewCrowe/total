// expect: T223 at 7:31
package reject;

Option<int> pick(int k, String s) {
    val v = switch (k) {
        case 0 -> 0;
        default -> parseInt(s)?;
    };
    return Some(v);
}
