// expect: T209 at 11:12
package reject;

sealed interface ParseError permits Truncated, BadSignature {}

record Truncated(int offset) implements ParseError {}

record BadSignature() implements ParseError {}

String explain(Result<int, ParseError> r) {
    return switch (r) {
        case Ok(val v) -> "ok";
        case Err(Truncated t) -> "truncated";
    };
}
