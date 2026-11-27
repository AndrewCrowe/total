package total.compiler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Golden files: the generated Java for the accept corpus and the examples is checked in under
 * {@code tests/golden/}, so a diff in review shows exactly how a compiler change alters the output.
 *
 * <p>After an intended change, regenerate with {@code ./gradlew :total-compiler:test -PupdateGolden}.
 */
class GoldenTest {
    private static final boolean UPDATE = Boolean.getBoolean("total.updateGolden");

    @ParameterizedTest
    @ValueSource(strings = {"accept", "examples"})
    void generatedJavaMatchesGoldenFiles(String name) throws IOException {
        Path root = Path.of(System.getProperty("total.rootDir", ".."));
        Path source = name.equals("accept") ? root.resolve("tests/accept/src/main/total")
                : root.resolve("examples/src/main/total");
        Path golden = root.resolve("tests/golden").resolve(name);

        Compiler.Result result = Compiler.compile(source);
        assertTrue(result.ok(), () -> "compile errors: " + result.diagnostics());

        if (UPDATE) {
            if (Files.exists(golden)) {
                try (Stream<Path> walk = Files.walk(golden)) {
                    for (Path p : walk.sorted((a, b) -> b.compareTo(a)).toList()) {
                        Files.delete(p);
                    }
                }
            }
            for (Map.Entry<Path, String> e : result.sources().entrySet()) {
                Path file = golden.resolve(e.getKey());
                Files.createDirectories(file.getParent());
                Files.writeString(file, e.getValue(), StandardCharsets.UTF_8);
            }
            return;
        }

        TreeSet<String> expectedFiles = new TreeSet<>();
        if (Files.exists(golden)) {
            try (Stream<Path> walk = Files.walk(golden)) {
                walk.filter(Files::isRegularFile).forEach(p -> expectedFiles.add(golden.relativize(p).toString()));
            }
        }
        TreeSet<String> actualFiles = new TreeSet<>();
        for (Path p : result.sources().keySet()) {
            actualFiles.add(p.toString());
        }
        assertEquals(expectedFiles, actualFiles, "generated files differ from " + golden
                + "; if intended, run ./gradlew :total-compiler:test -PupdateGolden");
        for (Map.Entry<Path, String> e : result.sources().entrySet()) {
            String expected = Files.readString(golden.resolve(e.getKey()), StandardCharsets.UTF_8);
            assertEquals(expected, e.getValue(), "generated " + e.getKey() + " differs from its golden file; "
                    + "if intended, run ./gradlew :total-compiler:test -PupdateGolden");
        }
    }
}
