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