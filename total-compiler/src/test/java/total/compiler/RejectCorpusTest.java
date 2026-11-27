package total.compiler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

/**
 * The negative corpus in {@code tests/reject/}: every file must be rejected with exactly the errors its
 * {@code // expect: T301 at 7:12} lines name, at those positions, and no others.
 *
 * <p>A {@code .tl} file directly in {@code tests/reject/} is compiled alone, in package {@code reject}. A
 * directory is compiled as its own source root, with expectations written in the files they apply to.
 */
class RejectCorpusTest {
    private static final Pattern EXPECT = Pattern.compile("//\\s*expect:\\s*(T\\d{3}) at (\\d+):(\\d+)");

    static Path testsDir() {
        return Path.of(System.getProperty("total.testsDir", "../tests"));
    }

    @TestFactory
    Stream<DynamicTest> everyRejectCaseFailsAsExpected() throws IOException {
        Path reject = testsDir().resolve("reject");
        List<Path> cases;
        try (Stream<Path> list = Files.list(reject)) {
            cases = list.filter(p -> Files.isDirectory(p) || p.toString().endsWith(".tl")).sorted().toList();
        }
        assertFalse(cases.isEmpty(), "no reject cases found in " + reject);
        return cases.stream().map(c -> DynamicTest.dynamicTest(c.getFileName().toString(), () -> check(c)));
    }

    private static void check(Path c) throws IOException {
        Path root;
        Map<Path, String> sources = new LinkedHashMap<>();
        if (Files.isDirectory(c)) {
            root = c;
            try (Stream<Path> walk = Files.walk(c)) {
                for (Path f : walk.filter(p -> p.toString().endsWith(".tl")).sorted().toList()) {
                    sources.put(c.relativize(f), Files.readString(f, StandardCharsets.UTF_8));
                }
            }
        } else {
            root = c.getParent().getParent();
            sources.put(root.relativize(c), Files.readString(c, StandardCharsets.UTF_8));
        }
        List<String> expected = new ArrayList<>();
        for (Map.Entry<Path, String> e : sources.entrySet()) {
            for (String line : e.getValue().split("\n")) {
                Matcher m = EXPECT.matcher(line);
                if (m.find()) {
                    expected.add(e.getKey() + ":" + m.group(2) + ":" + m.group(3) + " " + m.group(1));
                } else if (line.contains("expect:")) {
                    throw new AssertionError("malformed expectation in " + e.getKey() + ": " + line
                            + " (write // expect: T301 at 7:12)");
                }
            }
        }
        assertFalse(expected.isEmpty(), "no // expect: lines in " + c);
        Compiler.Result result = Compiler.compile(root, sources);
        List<String> actual = new ArrayList<>();
        StringBuilder messages = new StringBuilder();
        for (Diagnostic d : result.diagnostics()) {
            actual.add(d.file() + ":" + d.pos().line() + ":" + d.pos().col() + " " + d.code());
            messages.append("\n  ").append(d.format().replace("\n", "\n  "));
        }
        expected.sort(null);
        actual.sort(null);
        assertEquals(expected, actual, "diagnostics differ; totalc reported:" + messages);
    }

    /** The catalog's rule: at least two reject cases per error code. */
    @Test
    void everyErrorCodeHasAtLeastTwoCases() throws IOException {
        Map<String, Integer> counts = new TreeMap<>();
        try (Stream<Path> walk = Files.walk(testsDir().resolve("reject"))) {
            for (Path f : walk.filter(p -> p.toString().endsWith(".tl")).toList()) {
                Matcher m = EXPECT.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) {
                    counts.merge(m.group(1), 1, Integer::sum);
                }
            }
        }
        List<String> codes = List.of("T001", "T101", "T102", "T103", "T104", "T201", "T202", "T203", "T204",
                "T206", "T207", "T208", "T209", "T210", "T211", "T212", "T213", "T214", "T215", "T216", "T217",
                "T218", "T219", "T220", "T221", "T222", "T223", "T225", "T301", "T302", "T303");
        List<String> missing = new ArrayList<>();
        for (String code : codes) {
            if (counts.getOrDefault(code, 0) < 2) {
                missing.add(code + " (" + counts.getOrDefault(code, 0) + ")");
            }
        }
        assertTrue(missing.isEmpty(), "error codes with fewer than two reject cases: " + missing);
    }
}
