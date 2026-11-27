// expect: T209 at 5:12
package reject;

int orZero(Option<int> x) {
    return switch (x) {
        case Some(val v) -> v;
    };
}
