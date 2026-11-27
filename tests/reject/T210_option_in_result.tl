// expect: T210 at 7:23
package reject;

record Missing(String what) {}

Result<int, Missing> first(List<int> xs) {
    val x = xs.first()?;
    return Ok(x);
}
