package total.compiler;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import total.compiler.ast.Ast.CompilationUnit;
import total.compiler.check.Checked;
import total.compiler.check.Checker;
import total.compiler.check.Program;
import total.compiler.check.Resolver;
import total.compiler.gen.JavaGenerator;
import total.compiler.parser.SourceParser;

/**
 * Compiles every {@code .tl} file under a source root together: Parse, Resolve, Check, Generate. Produces no
 * output if any phase reports an error.
 */
public final class Compiler {
    private Compiler() {}

    /**
     * The outcome of a compilation.
     *
     * @param sources generated Java, keyed by path relative to the output root (for example
     *     {@code com/example/Tax.java}); empty if there are errors
     */
    public record Result(List<Diagnostic> diagnostics, Map<Path, String> sources) {
        public boolean ok() {
            return diagnostics.isEmpty();
        }
    }

    public static Result compile(Path sourceRoot) {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(sourceRoot)) {
            files = walk.filter(p -> p.toString().endsWith(".tl") && Files.isRegularFile(p)).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Map<Path, String> sources = new LinkedHashMap<>();
        for (Path f : files) {
            try {
                sources.put(sourceRoot.relativize(f), Files.readString(f, StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return compile(sourceRoot, sources);
    }

    /** Compiles in-memory sources, keyed by path relative to {@code sourceRoot}. */
    public static Result compile(Path sourceRoot, Map<Path, String> sources) {
        Diagnostics diags = new Diagnostics();
        List<CompilationUnit> units = new ArrayList<>();
        for (Map.Entry<Path, String> e : sources.entrySet()) {
            Optional<CompilationUnit> unit = SourceParser.parse(sourceRoot.resolve(e.getKey()), e.getKey(),
                    e.getValue(), diags);
            unit.ifPresent(units::add);
        }
        if (diags.hasErrors()) {
            return new Result(diags.sorted(), Map.of());
        }
        Program program = new Resolver(diags).resolve(units);
        Checked checked = new Checker(program, diags).check();
        if (diags.hasErrors()) {
            return new Result(diags.sorted(), Map.of());
        }
        return new Result(List.of(), new JavaGenerator(checked).generate());
    }
}
