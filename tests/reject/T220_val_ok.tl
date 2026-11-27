// expect: T220 at 5:13
package reject;

Result<int, String> one() {
    val r = Ok(1);
    return r;
}
