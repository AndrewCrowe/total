// expect: T215 at 14:5
package reject;

record Invalid(String reason) {}

Result<Unit, Invalid> validate(int x) {
    if (x < 0) {
        fail Invalid("negative");
    }
    return Ok();
}

Result<int, Invalid> check(int x) {
    validate(x);
    return Ok(x);
}
