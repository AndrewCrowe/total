// expect: T212 at 5:29
package reject;

Option<int> plusOne(String s) {
    return Some(parseInt(s) ? + 1);
}
