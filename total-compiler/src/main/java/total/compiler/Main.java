package total.compiler;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import total.compiler.gen.JavaGenerator;

/**
 * The {@code totalc} command line: {@code totalc --total-src src/main/total --out build/generated/sources/total}.
 *
 * <p>Exit status 0 on success, 1 on compile errors (nothing is written), 2 on bad usage.
 */
public final class Main {
    private Main() {}

    public static void main(String[] args) throws IOException {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, PrintStream out, PrintStream err) throws IOException {
        Path src = null;
        Path dest = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--total-src" -> src = i + 1 < args.length ? Path.of(args[++i]) : null;
                case "--out" -> dest = i + 1 < args.length ? Path.of(args[++i]) : null;
                case "--help", "-h" -> {
                    out.println(usage());
                    return 0;
                }
                default -> {
                    err.println("totalc: unknown argument " + args[i]);
                    err.println(usage());
                    return 2;
                }
            }
        }
        if (src == null || dest == null) {
            err.println(usage());
            return 2;
        }
        if (!Files.isDirectory(src)) {
            err.println("totalc: source directory " + src + " does not exist");
            return 2;
        }
        Compiler.Result result = Compiler.compile(src);
        if (!result.ok()) {
            List<Diagnostic> diags = result.diagnostics();
            for (Diagnostic d : diags) {
                err.println(src.resolve(d.file()).normalize() + d.format().substring(d.file().toString().length()));
            }
            err.println(diags.size() + " error" + (diags.size() == 1 ? "" : "s"));
            return 1;
        }
        deleteStaleOutput(dest);
        for (Map.Entry<Path, String> e : result.sources().entrySet()) {
            Path file = dest.resolve(e.getKey());
            Files.createDirectories(file.getParent());
            Files.writeString(file, e.getValue(), StandardCharsets.UTF_8);
        }
        return 0;
    }

    /** Deletes Java files that an earlier run generated, so that removed .tl files leave nothing behind. */
    private static void deleteStaleOutput(Path dest) throws IOException {
        if (!Files.isDirectory(dest)) {
            return;
        }
        List<Path> generated;
        try (Stream<Path> walk = Files.walk(dest)) {
            generated = walk.filter(p -> p.toString().endsWith(".java") && Files.isRegularFile(p)).toList();
        }
        for (Path p : generated) {
            String content = Files.readString(p, StandardCharsets.UTF_8);
            if (content.startsWith(JavaGenerator.HEADER)) {
                Files.delete(p);
            }
        }
    }

    private static String usage() {
        return "usage: totalc --total-src <dir> --out <dir>";
    }
}
