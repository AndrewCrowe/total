// expect: T220 at 5:16
package reject;

Option<int> nothing() {
    val none = None;
    return none;
}
