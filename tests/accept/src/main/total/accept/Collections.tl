package accept;

List<int> squares(int n) {
    return List.range(0, n).map(i -> i * i);
}

long sumLong(List<int> xs) {
    return xs.reduce(0L, (acc, x) -> acc + x);
}

List<int> evensDescending(List<int> xs) {
    return xs.filter(x -> x % 2 == 0).sortedBy(x -> -x);
}

List<String> pipeline(List<String> words) {
    return words.map(w -> w.strip()).filter(w -> !w.isEmpty()).distinct().reversed();
}

List<int> repeatEach(List<int> xs) {
    return xs.flatMap(x -> List.of(x, x));
}

boolean checks(List<int> xs) {
    return xs.any(x -> x > 10) || xs.all(x -> x < 0) || xs.contains(3) || xs.isEmpty();
}

List<int> edits(List<int> xs) {
    return xs.append(99).prepend(-1).concat(List.of(7, 8)).take(5).drop(1).rest();
}

Option<int> ends(List<int> xs) {
    val first = xs.first()?;
    val last = xs.last()?;
    val second = xs.at(1)?;
    return Some(first + last + second);
}

Map<int, List<String>> byLength(List<String> words) {
    return words.groupBy(w -> w.length());
}

List<Pair<String, int>> indexed(List<String> words) {
    return words.zip(List.range(0, words.size()));
}

String firstOfPair(Pair<String, int> p) {
    return p.first() + p.second();
}

Map<String, int> inventory() {
    return Map.of("apples", 3, "pears", 5, "apples", 9);
}

int stock(Map<String, int> m, String item) {
    return m.get(item).orElse(0) + m.getOrDefault("pears", 0);
}

Map<String, int> restock(Map<String, int> m) {
    return m.with("plums", 4).with("apples", 1).without("pears");
}

Map<String, int> combined(Map<String, int> a, Map<String, int> b) {
    return a.merge(b, (x, y) -> x + y);
}

Map<String, int> overlaid(Map<String, int> a, Map<String, int> b) {
    return a.putAll(b).withoutAll(Set.of("pears"));
}

List<String> keysAndValues(Map<String, int> m) {
    val keys = m.keySet().toList();
    val values = m.values().map(v -> "" + v);
    val pairs = m.entries().map(e -> e.first() + "=" + e.second());
    if (m.containsKey("x") || m.isEmpty()) {
        return List.of();
    }
    return keys.concat(values).concat(pairs);
}

Set<int> setOps(Set<int> s) {
    val more = s.with(100).without(1);
    if (more.contains(2) && more.size() > 0 && !more.isEmpty() && more.any(x -> x > 50) && more.all(x -> x > 0)) {
        return more.filter(x -> x != 2).map(x -> x * 10);
    }
    return Set.of(0, 0, 1);
}

List<long> widenedElements() {
    return List.of(1, 2, 3);
}

List<Option<int>> options() {
    return List.of(Some(1), None);
}

List<int> emptyThenAppend() {
    List<int> empty = List.of();
    return empty.append(1);
}

List<List<int>> nestedLists(int n) {
    return List.range(0, n).map(i -> List.range(0, i));
}
