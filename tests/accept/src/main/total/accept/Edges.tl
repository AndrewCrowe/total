package accept;

/** A constant whose name a compiler temporary could otherwise take. */
int parseIntOpt = 7;

/** Boxed values on both sides of == must compare by value, not by reference. */
List<boolean> pairsEqual(List<int> xs, List<int> ys) {
    return xs.zip(ys).map(p -> p.first() == p.second());
}

Option<boolean> firstsEqual(List<long> xs, List<long> ys) {
    return Some(xs.first()? == ys.first()?);
}

boolean reducedEqual(List<int> xs, List<int> ys) {
    return xs.reduce(0, (acc, x) -> acc + x) == ys.reduce(0, (acc, y) -> acc + y);
}

/** ? in an else-if condition runs only when the earlier conditions are false. */
Option<String> classify(String s, String t) {
    if (s.isEmpty()) {
        return Some("empty");
    } else if (parseInt(t)? > 10) {
        return Some("big");
    } else {
        return Some("small");
    }
}

Option<int> shadowedConstant(String s) {
    val n = parseInt(s)?;
    return Some(n + parseIntOpt);
}

/** Doc comments may mention \u002a/ without ending the generated Javadoc. */
int documented() {
    return 1;
}
