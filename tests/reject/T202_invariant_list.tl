// expect: T202 at 9:12
package reject;

sealed interface ImageError permits ParseError {}

record ParseError(String message) implements ImageError {}

List<ImageError> widen(List<ParseError> errors) {
    return errors;
}
