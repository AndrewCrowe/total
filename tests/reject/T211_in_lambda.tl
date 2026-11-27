// expect: T211 at 5:40
package reject;

Option<List<int>> parseAll(List<String> xs) {
    return Some(xs.map(s -> parseInt(s)?));
}
