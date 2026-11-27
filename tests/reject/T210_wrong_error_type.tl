// expect: T210 at 13:21
package reject;

record ParseError(String message) {}

record IoError(String message) {}

Result<int, ParseError> parse(String s) {
    return Err(ParseError(s));
}

Result<int, IoError> load(String s) {
    val n = parse(s)?;
    return Ok(n);
}
