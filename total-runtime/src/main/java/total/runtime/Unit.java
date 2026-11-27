package total.runtime;

/** The type with a single value, used as {@code Result<Unit, E>} by functions that only validate. */
public enum Unit {
    VALUE;

    @Override
    public String toString() {
        return "Unit";
    }
}
