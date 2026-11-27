package accept;

/** Why an input was rejected. */
sealed interface InputError permits Empty, TooLong, NotANumber {}

record Empty() implements InputError {}

record TooLong(int length, int max) implements InputError {}

record NotANumber(String text) implements InputError {}

int MAX_LENGTH = 6;

Result<Unit, InputError> validate(String s) {
    if (s.isEmpty()) {
        fail Empty();
    }
    if (s.length() > MAX_LENGTH) {
        fail TooLong(s.length(), MAX_LENGTH);
    }
    return Ok();
}

Result<int, NotANumber> number(String s) {
    return parseInt(s).orErr(NotANumber(s));
}

/** Validates, then parses; errors from both steps widen to InputError. */
Result<int, InputError> parse(String s) {
    validate(s)?;
    val n = number(s)?;
    return Ok(n);
}

Result<long, InputError> parseSum(String a, String b) {
    long x = parse(a)?;
    return Ok(x + parse(b)?);
}

String explain(Result<int, InputError> r) {
    return switch (r) {
        case Ok(val n) -> "ok " + n;
        case Err(Empty e) -> "empty";
        case Err(TooLong(val length, val max)) -> "too long: " + length + " > " + max;
        case Err(NotANumber(val text)) -> "not a number: " + text;
    };
}

Result<int, String> messages(String s) {
    return parse(s).mapErr(e -> explain(Err(e)));
}

int parsedOrDefault(String s) {
    return parse(s).map(n -> n * 10).orElse(-1);
}

Result<int, InputError> chain(String s) {
    return parse(s).flatMap(n -> parse("" + (n + 1)));
}

Result<long, String> widened(int x) {
    if (x < 0) {
        return Err("negative");
    }
    return Ok(x);
}
