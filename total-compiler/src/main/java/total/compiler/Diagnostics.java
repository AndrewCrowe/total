package total.compiler;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import total.compiler.ast.Ast.Pos;

/** Collects the diagnostics of one compilation. */
public final class Diagnostics {
    private final List<Diagnostic> all = new ArrayList<>();

    public void error(Path file, Pos pos, String code, String message) {
        all.add(new Diagnostic(file, pos, code, message, Optional.empty()));
    }

    public void error(Path file, Pos pos, String code, String message, String hint) {
        all.add(new Diagnostic(file, pos, code, message, Optional.ofNullable(hint)));
    }

    public boolean hasErrors() {
        return !all.isEmpty();
    }

    /** The diagnostics in file, line and column order. */
    public List<Diagnostic> sorted() {
        List<Diagnostic> result = new ArrayList<>(all);
        result.sort(Diagnostic.ORDER);
        return result;
    }
}
