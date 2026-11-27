package accept;

String ESCAPES = "tab\tquote\" backslash\\ newline\n unicode é snowman ☃";

Option<String> between(String s, String open, String close) {
    val start = s.find(open)?;
    val rest = s.slice(start + open.length(), s.length())?;
    val end = rest.find(close)?;
    return rest.slice(0, end);
}

List<String> fields(String line) {
    return line.splitOn(",").map(f -> f.strip());
}

String shout(String s) {
    return s.toUpperCase() + "!" + s.toLowerCase().replace("a", "4");
}

boolean affixes(String s) {
    return s.startsWith("ab") && s.endsWith("yz") && s.contains("m");
}

String joined(List<String> parts) {
    return String.join("-", parts);
}

String escapes() {
    return ESCAPES;
}

Option<long> parseBig(String s) {
    return parseLong(s);
}
