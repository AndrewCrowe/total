# Total

Total is a small, statically typed, pure language for the parts of a Java application that should have no side
effects. It compiles to readable Java 17 source. This repository is the v0.2 prototype described in the design
document *Total: Design Document v0.2*: the `totalc` compiler, its runtime library, the worked examples and the
test corpora.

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
| `examples/` | The tax and PNG header examples from the design doc, with Java callers and tests. |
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

## Decisions not spelled out in the design doc

These are the defaults this implementation picked. Each is easy to change.

- **`Result` API.** The doc gives `Result` both a record `Err(E error)` and a method `Optional<E> error()`; Java
  does not allow both, so the method is `toErrorOptional()`.
- **`orElseThrow()`.** `Result.orElseThrow()` throws `TotalErrorException`, whose message is the error's text; the
  error value is not attached. Java code that needs the error's structure passes its own exception type to
  `orElseThrow(e -> ...)`, so a change to the error type is a compile error rather than a failed cast.
- **Two extra error codes.** T223: `?` inside a switch expression arm or on the right of `&&`/`||`, where hoisting
  it would change when it runs. T225: unreachable statements and switch cases. T212 is used for whitespace before
  `?`.
- **Sealed hierarchies.** A sealed interface nests under another with `extends`. `permits` may be omitted, in which
  case it permits every same-package type that implements it.
- **Built-ins beyond the doc's tables** (parts of the tables could not be recovered): `Set` has `contains`, `size`,
  `isEmpty`, `filter`, `map`, `any`, `all`, `with`, `without`, `toList`; `String` also has `isEmpty`,
  `startsWith`, `endsWith`, `contains`, `replace` (literal), `strip`, and `toUpperCase`/`toLowerCase` using
  `Locale.ROOT`. `Map` also has `putAll(other)` (keys in `other` win), `withoutAll(keys)` and
  `merge(other, (a, b) -> ...)`, which resolves keys in both maps; existing keys keep their position. There is
  no string splitting yet: Java's `split` takes a regex and drops trailing empty parts, and a literal-separator
  version was dropped in review in favor of a checked `Pattern` type later.
- **`List.range`.** Builds a list of boxed integers. A range too large to hold fails with the JVM's own
  `OutOfMemoryError`. Whether ranges should be a separate type is an open question in the design doc.
- **Generated switches.** Pattern switches become `instanceof` chains, since pattern `switch` needs Java 21. Switches
  on `int` and `String` stay Java switches; switches on `long` become `if` chains. The last arm of an exhaustive
  switch is a plain `else`.
- **Boundary.** A public function whose parameters include a collection, `Option`, `Result` or `Pair` becomes a
  wrapper that normalizes them and calls a private `nameImpl`. Strings, `Bytes` and records only need a null check,
  which is done in place. The runtime's own collection classes are what let `Boundary` skip copying collections
  Total built; `Collections.unmodifiableList` views cannot be told apart from a caller's live view, and
  `Set.copyOf`/`Map.copyOf` do not keep insertion order.
- **Names.** Locals may not shadow constants, Total types or files, or names the generated Java relies on (T207).
  Functions and record components may not be named after `Object` methods (T303). Pattern bindings and lambda
  parameters, like function parameters, may go unused.
- **Constant initialization.** Constants are emitted in dependency order. Constant initializers that reach each
  other across files are rejected (T302), because Java's lazy class initialization could expose an unset value.
- **Build integration.** The examples use a `JavaExec` task rather than `Exec`, so Gradle supplies the classpath.
