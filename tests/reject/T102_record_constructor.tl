// expect: T102 at 5:5
package reject;

record Percent(int value) {
    Percent {
        if (value > 100) throw new IllegalArgumentException();
    }
}
