package total.compiler;

import java.nio.file.Path;
import java.util.Comparator;
import java.util.Optional;
import total.compiler.ast.Ast.Pos;

/**
 * One compile error, printed as {@code Tax.tl:12:9: error T301: message} followed by an optional one-line hint.
 *
 * @param file the source file the error is in, relative to the source root where possible
 */
public record Diagnostic(Path file, Pos pos, String code, String message, Optional<String> hint) {

    public static final Comparator<Diagnostic> ORDER = Comparator.comparing((Diagnostic d) -> d.file().toString())
            .thenComparingInt(d -> d.pos().line())
            .thenComparingInt(d -> d.pos().col())
            .thenComparing(Diagnostic::code);

    public String format() {
        String head = file + ":" + pos.line() + ":" + pos.col() + ": error " + code + ": " + message;
        return hint.map(h -> head + "\n    hint: " + h).orElse(head);
    }

    @Override
    public String toString() {
        return format();
    }
}
