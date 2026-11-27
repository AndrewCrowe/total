// expect: T223 at 5:37
package reject;

Option<boolean> bothPositive(boolean first, String s) {
    return Some(first && parseInt(s)? > 0);
}
