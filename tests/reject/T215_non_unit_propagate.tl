// expect: T215 at 5:5
package reject;

Option<int> parseTwice(String s) {
    parseInt(s)?;
    return parseInt(s);
}
