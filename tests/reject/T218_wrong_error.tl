// expect: T218 at 8:14
package reject;

record Invalid(String reason) {}

Result<int, Invalid> positive(int x) {
    if (x < 0) {
        fail "negative";
    }
    return Ok(x);
}
