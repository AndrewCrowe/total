package accept;

/** Parses both numbers and adds them; None if either is not a number. */
Option<int> addParsed(String a, String b) {
    val x = parseInt(a)?;
    int y = parseInt(b)?;
    return Some(x + y);
}

Option<long> widenSome(int x) {
    return Some(x);
}

Option<int> firstPositive(List<int> xs) {
    return xs.find(x -> x > 0);
}

int orZero(Option<int> x) {
    return x.orElse(0);
}

Option<int> doubledIfSmall(Option<int> x) {
    return x.filter(v -> v < 100).map(v -> v * 2);
}

Option<int> parseThenHalve(String s) {
    return parseInt(s).flatMap(v -> divide(v, 2));
}

String describe(Option<int> x) {
    return switch (x) {
        case Some(val v) -> "some " + v;
        case None -> "none";
    };
}

String describeStatement(Option<String> x) {
    switch (x) {
        case None -> {
            return "nothing";
        }
        case Some(val s) -> {
            return "got " + s;
        }
    }
}

Option<int> nested(Option<Option<int>> x) {
    return switch (x) {
        case Some(Some(val v)) -> Some(v);
        case Some(None) -> Some(-1);
        case None -> None;
    };
}

boolean isNone(Option<int> x) {
    return x == None;
}

Option<int> sumOfParsed(List<String> xs) {
    val total = parseInt(String.join("", xs))?;
    if (total > 1000) {
        return None;
    }
    return Some(total);
}
