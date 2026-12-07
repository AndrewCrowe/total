# Total

Total is a small, statically typed, pure language for the parts of a Java application that should have no side
effects. It compiles to readable Java 17 source. This repository is an early prototype consisting of the `totalc` 
compiler, its runtime library, the worked examples and the test corpora.

## Building

Requires JDK 21 (the compiler runs on 21; the runtime and generated code target 17). Gradle is provided by the
wrapper.

```
./gradlew build                                  # everything: runtime, compiler, corpora, examples
./gradlew :total-compiler:installDist            # builds total-compiler/build/install/totalc/bin/totalc
totalc --total-src src/main/total --out build/generated/sources/total
```

`totalc` compiles every `.tl` file under the source root together and writes nothing if any file has an error.
Exit status is 0 on success, 1 on compile errors, 2 on bad usage.

## Layout

| Path | What it is |
| --- | --- |
| `total-runtime/` | `Result`, `Unit`, `Pair`, `Bytes`, `Boundary`, the immutable collections and the `Lists`/`Sets`/`Maps` helpers. Java 17. Ships with applications. |
| `total-compiler/` | `totalc`. `src/main/antlr/Total.g4` is the formal grammar. Phases live in `parser/` (Parse), `check/Resolver` (Resolve), `check/Checker` and `check/CallGraph` (Check) and `gen/` (Generate). Java 21. |
| `examples/` | tax and PNG header examples with Java callers and tests. |
| `tests/reject/` | Negative corpus: one program per way of breaking a rule, each starting with `// expect: T301 at 7:12`. A directory is a multi-file case. |
| `tests/accept/` | Positive corpus: programs that must compile, with JUnit tests that call the generated Java. |
| `tests/golden/` | Checked-in generated Java for the accept corpus and the examples. |
| `gradle/totalc.gradle.kts` | Runs `totalc` before `compileJava`: the manual setup until the Gradle plugin exists. |

## Tests

- `RejectCorpusTest` compiles each case in `tests/reject/` and requires exactly the expected codes and positions.
  It also checks that every error code has at least two cases.
- `tests/accept` and `examples` compile their generated Java with `-Xlint:all -Werror --release 17` and run JUnit
  tests against it.
- `GoldenTest` compares generated Java with `tests/golden/`. After an intended change to the output, regenerate with
  `./gradlew :total-compiler:test -PupdateGolden` and review the diff.
