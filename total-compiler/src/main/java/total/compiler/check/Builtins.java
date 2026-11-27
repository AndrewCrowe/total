package total.compiler.check;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The built-in signature table. Each entry is written as a spec line that reads like documentation:
 *
 * <pre>  List&lt;T&gt;.map(T -&gt; R): List&lt;R&gt; = Lists.map($r, $0)</pre>
 *
 * <p>The part after {@code =} is the Java the generator emits: {@code $r} is the receiver, {@code $0} the first
 * argument and {@code $*} all arguments. Single capital letters are type variables. Static entries start with
 * {@code static}. Methods are looked up by receiver kind and name.
 */
public final class Builtins {
    private Builtins() {}

    public sealed interface Param permits ValueParam, LambdaParam {}

    public record ValueParam(Type type) implements Param {}

    public record LambdaParam(List<Type> params, Type result) implements Param {}

    /**
     * One built-in method or static function.
     *
     * @param owner the receiver kind ({@code List}, {@code String}, ...) or, for statics, the qualifier
     * @param receiver the receiver pattern; null for statics
     * @param varargs true if the last parameter repeats
     */
    public record Builtin(String owner, String name, Type receiver, List<Param> params, boolean varargs,
            Type result, String java) {
        public boolean isStatic() {
            return receiver == null;
        }

        public String display() {
            return (isStatic() ? owner + "." : owner + ".") + name;
        }
    }

    private static final String[] SPECS = {
        // List<T>
        "List<T>.map(T -> R): List<R> = Lists.map($r, $0)",
        "List<T>.filter(T -> boolean): List<T> = Lists.filter($r, $0)",
        "List<T>.reduce(R, (R, T) -> R): R = Lists.reduce($r, $0, $1)",
        "List<T>.flatMap(T -> List<R>): List<R> = Lists.flatMap($r, $0)",
        "List<T>.find(T -> boolean): Option<T> = Lists.find($r, $0)",
        "List<T>.any(T -> boolean): boolean = Lists.any($r, $0)",
        "List<T>.all(T -> boolean): boolean = Lists.all($r, $0)",
        "List<T>.first(): Option<T> = Lists.first($r)",
        "List<T>.last(): Option<T> = Lists.last($r)",
        "List<T>.at(int): Option<T> = Lists.at($r, $0)",
        "List<T>.rest(): List<T> = Lists.rest($r)",
        "List<T>.take(int): List<T> = Lists.take($r, $0)",
        "List<T>.drop(int): List<T> = Lists.drop($r, $0)",
        "List<T>.append(T): List<T> = Lists.append($r, $0)",
        "List<T>.prepend(T): List<T> = Lists.prepend($r, $0)",
        "List<T>.concat(List<T>): List<T> = Lists.concat($r, $0)",
        "List<T>.sortedBy(T -> K): List<T> = Lists.sortedBy($r, $0)",
        "List<T>.reversed(): List<T> = Lists.reversed($r)",
        "List<T>.distinct(): List<T> = Lists.distinct($r)",
        "List<T>.contains(T): boolean = $r.contains($0)",
        "List<T>.groupBy(T -> K): Map<K, List<T>> = Lists.groupBy($r, $0)",
        "List<T>.zip(List<U>): List<Pair<T, U>> = Lists.zip($r, $0)",
        "List<T>.size(): int = $r.size()",
        "List<T>.isEmpty(): boolean = $r.isEmpty()",
        "static List.of(T...): List<T> = Lists.of($*)",
        "static List.range(int, int): List<int> = Lists.range($0, $1)",
        // Set<T>
        "Set<T>.contains(T): boolean = $r.contains($0)",
        "Set<T>.size(): int = $r.size()",
        "Set<T>.isEmpty(): boolean = $r.isEmpty()",
        "Set<T>.filter(T -> boolean): Set<T> = Sets.filter($r, $0)",
        "Set<T>.map(T -> R): Set<R> = Sets.map($r, $0)",
        "Set<T>.any(T -> boolean): boolean = Sets.any($r, $0)",
        "Set<T>.all(T -> boolean): boolean = Sets.all($r, $0)",
        "Set<T>.with(T): Set<T> = Sets.with($r, $0)",
        "Set<T>.without(T): Set<T> = Sets.without($r, $0)",
        "Set<T>.toList(): List<T> = Sets.toList($r)",
        "static Set.of(T...): Set<T> = Sets.of($*)",
        // Map<K, V>
        "Map<K, V>.get(K): Option<V> = Maps.get($r, $0)",
        "Map<K, V>.getOrDefault(K, V): V = $r.getOrDefault($0, $1)",
        "Map<K, V>.containsKey(K): boolean = $r.containsKey($0)",
        "Map<K, V>.keySet(): Set<K> = Maps.keySet($r)",
        "Map<K, V>.values(): List<V> = Maps.values($r)",
        "Map<K, V>.entries(): List<Pair<K, V>> = Maps.entries($r)",
        "Map<K, V>.with(K, V): Map<K, V> = Maps.with($r, $0, $1)",
        "Map<K, V>.without(K): Map<K, V> = Maps.without($r, $0)",
        "Map<K, V>.putAll(Map<K, V>): Map<K, V> = Maps.putAll($r, $0)",
        "Map<K, V>.withoutAll(Set<K>): Map<K, V> = Maps.withoutAll($r, $0)",
        "Map<K, V>.merge(Map<K, V>, (V, V) -> V): Map<K, V> = Maps.merge($r, $0, $1)",
        "Map<K, V>.size(): int = $r.size()",
        "Map<K, V>.isEmpty(): boolean = $r.isEmpty()",
        // Option<T>
        "Option<T>.map(T -> R): Option<R> = $r.map($0)",
        "Option<T>.flatMap(T -> Option<R>): Option<R> = $r.flatMap($0)",
        "Option<T>.filter(T -> boolean): Option<T> = $r.filter($0)",
        "Option<T>.orElse(T): T = $r.orElse($0)",
        "Option<T>.orErr(E): Result<T, E> = Options.orErr($r, $0)",
        // Result<T, E>
        "Result<T, E>.map(T -> R): Result<R, E> = $r.map($0)",
        "Result<T, E>.flatMap(T -> Result<R, E>): Result<R, E> = $r.flatMap($0)",
        "Result<T, E>.mapErr(E -> F): Result<T, F> = $r.mapErr($0)",
        "Result<T, E>.orElse(T): T = $r.orElse($0)",
        // Pair<A, B>
        "Pair<A, B>.first(): A = $r.first()",
        "Pair<A, B>.second(): B = $r.second()",
        // String
        "String.length(): int = $r.length()",
        "String.isEmpty(): boolean = $r.isEmpty()",
        "String.find(String): Option<int> = Strings.find($r, $0)",
        "String.slice(int, int): Option<String> = Strings.slice($r, $0, $1)",
        "String.startsWith(String): boolean = $r.startsWith($0)",
        "String.endsWith(String): boolean = $r.endsWith($0)",
        "String.contains(String): boolean = $r.contains($0)",
        "String.replace(String, String): String = $r.replace($0, $1)",
        "String.strip(): String = $r.strip()",
        "String.toUpperCase(): String = $r.toUpperCase(Locale.ROOT)",
        "String.toLowerCase(): String = $r.toLowerCase(Locale.ROOT)",
        "static String.join(String, List<String>): String = String.join($0, $1)",
        // Bytes
        "Bytes.size(): int = $r.size()",
        "Bytes.isEmpty(): boolean = $r.isEmpty()",
        "Bytes.getUint8(int): Option<int> = $r.getUint8($0)",
        "Bytes.getUint16BE(int): Option<int> = $r.getUint16BE($0)",
        "Bytes.getUint16LE(int): Option<int> = $r.getUint16LE($0)",
        "Bytes.getUint32BE(int): Option<long> = $r.getUint32BE($0)",
        "Bytes.getUint32LE(int): Option<long> = $r.getUint32LE($0)",
        "Bytes.getInt32BE(int): Option<int> = $r.getInt32BE($0)",
        "Bytes.getInt32LE(int): Option<int> = $r.getInt32LE($0)",
        "Bytes.slice(int, int): Option<Bytes> = $r.slice($0, $1)",
        "Bytes.concat(Bytes): Bytes = $r.concat($0)",
        "Bytes.equals(Bytes): boolean = $r.equals($0)",
        "Bytes.toList(): List<int> = $r.toList()",
        "static Bytes.of(int...): Bytes = Bytes.of($*)",
        "static Bytes.fromList(List<int>): Option<Bytes> = Bytes.fromList($0)",
    };

    /** Owner kind to method name to entry. Static entries are keyed by their qualifier. */
    private static final Map<String, Map<String, Builtin>> METHODS = new LinkedHashMap<>();
    private static final Map<String, Map<String, Builtin>> STATICS = new LinkedHashMap<>();

    static {
        for (String spec : SPECS) {
            Builtin b = new SpecParser(spec).parse();
            (b.isStatic() ? STATICS : METHODS).computeIfAbsent(b.owner(), k -> new LinkedHashMap<>())
                    .put(b.name(), b);
        }
    }

    /** The receiver kind of a type for method lookup, or null if it has no built-in methods. */
    public static String kindOf(Type t) {
        return switch (t) {
            case Type.ListT l -> "List";
            case Type.SetT s -> "Set";
            case Type.MapT m -> "Map";
            case Type.OptionT o -> "Option";
            case Type.ResultT r -> "Result";
            case Type.PairT p -> "Pair";
            case Type.Simple s when s == Type.STRING -> "String";
            case Type.Simple s when s == Type.BYTES -> "Bytes";
            default -> null;
        };
    }

    public static Builtin method(String kind, String name) {
        Map<String, Builtin> m = METHODS.get(kind);
        return m == null ? null : m.get(name);
    }

    public static Builtin staticFunction(String qualifier, String name) {
        Map<String, Builtin> m = STATICS.get(qualifier);
        return m == null ? null : m.get(name);
    }

    public static boolean isStaticQualifier(String name) {
        return STATICS.containsKey(name) || name.equals("Map");
    }

    public static List<String> methodNames(String kind) {
        Map<String, Builtin> m = METHODS.get(kind);
        return m == null ? List.of() : new ArrayList<>(m.keySet());
    }

    public static List<String> staticNames(String qualifier) {
        Map<String, Builtin> m = STATICS.get(qualifier);
        List<String> names = m == null ? new ArrayList<>() : new ArrayList<>(m.keySet());
        if (qualifier.equals("Map")) {
            names.add("of");
        }
        return names;
    }

    // ---- Java names that Total replaces ---------------------------------------------------------------------

    /** A Java method Total does not offer, with the error code and hint to report. */
    public record Replacement(String code, String hint) {}

    private static final Map<String, Replacement> COMMON = Map.of(
            "equals", new Replacement("T203", "use == and !=, which compare by value"),
            "hashCode", new Replacement("T203", "hashCode is not available in Total"),
            "toString", new Replacement("T203", "toString is not available; use string + with Strings and primitives"),
            "getClass", new Replacement("T203", "use switch with type patterns"),
            "compareTo", new Replacement("T203", "use <, >, <= and >= on numbers"));

    private static final Map<String, Map<String, Replacement>> JAVA_METHODS = Map.of(
            "String", Map.ofEntries(
                    Map.entry("substring", new Replacement("T204", "use slice(start, end), which returns Option")),
                    Map.entry("indexOf", new Replacement("T204", "use find(s), which returns Option<int>")),
                    Map.entry("lastIndexOf", new Replacement("T204", "lastIndexOf returns -1; not available in v0.2")),
                    Map.entry("charAt", new Replacement("T204", "use slice(i, i + 1), which returns Option<String>")),
                    Map.entry("codePointAt", new Replacement("T204", "use slice(i, i + 1)")),
                    Map.entry("split", new Replacement("T203", "splitting strings is not available in v0.2")),
                    Map.entry("matches", new Replacement("T203", "regular expressions are not supported")),
                    Map.entry("replaceAll", new Replacement("T203", "regular expressions are not supported; use replace")),
                    Map.entry("replaceFirst", new Replacement("T203", "regular expressions are not supported")),
                    Map.entry("trim", new Replacement("T203", "use strip()")),
                    Map.entry("repeat", new Replacement("T204", "repeat throws on a negative count; not available")),
                    Map.entry("chars", new Replacement("T203", "streams are not available"))),
            "List", Map.ofEntries(
                    Map.entry("get", new Replacement("T204", "use at(i), which returns Option")),
                    Map.entry("getFirst", new Replacement("T204", "use first(), which returns Option")),
                    Map.entry("getLast", new Replacement("T204", "use last(), which returns Option")),
                    Map.entry("indexOf", new Replacement("T204", "indexOf returns -1; use find(x -> ...)")),
                    Map.entry("subList", new Replacement("T204", "use take(n) and drop(n)")),
                    Map.entry("add", new Replacement("T203", "lists are immutable; use append(x)")),
                    Map.entry("addAll", new Replacement("T203", "lists are immutable; use concat(other)")),
                    Map.entry("remove", new Replacement("T203", "lists are immutable; use filter")),
                    Map.entry("set", new Replacement("T203", "lists are immutable; use map")),
                    Map.entry("sort", new Replacement("T203", "lists are immutable; use sortedBy(x -> key)")),
                    Map.entry("stream", new Replacement("T203", "call map, filter and reduce on the list directly")),
                    Map.entry("forEach", new Replacement("T203", "Total has no effects; use map or reduce")),
                    Map.entry("length", new Replacement("T203", "use size()"))),
            "Set", Map.of(
                    "add", new Replacement("T203", "sets are immutable; use with(x)"),
                    "remove", new Replacement("T203", "sets are immutable; use without(x)"),
                    "stream", new Replacement("T203", "call map and filter on the set directly")),
            "Map", Map.of(
                    "put", new Replacement("T203", "maps are immutable; use with(k, v), which returns a new map"),
                    "remove", new Replacement("T203", "maps are immutable; use without(k)"),
                    "entrySet", new Replacement("T203", "use entries(), which returns List<Pair<K, V>>"),
                    "compute", new Replacement("T203", "use with(k, v)"),
                    "forEach", new Replacement("T203", "Total has no effects; use entries().map(...)")),
            "Option", Map.of(
                    "get", new Replacement("T204", "use ? or switch with Some(val x) and None"),
                    "orElseThrow", new Replacement("T204", "use ? or switch with Some(val x) and None"),
                    "isPresent", new Replacement("T204", "use switch with Some(val x) and None"),
                    "isEmpty", new Replacement("T204", "use switch with Some(val x) and None"),
                    "orElseGet", new Replacement("T204", "use orElse(fallback); evaluating it eagerly is safe "
                            + "because Total code is pure"),
                    "ifPresent", new Replacement("T203", "Total has no effects; use map")),
            "Result", Map.of(
                    "isOk", new Replacement("T204", "use switch with Ok(val x) and Err(val e)"),
                    "isErr", new Replacement("T204", "use switch with Ok(val x) and Err(val e)"),
                    "orElseThrow", new Replacement("T204", "use ? to propagate the error"),
                    "get", new Replacement("T204", "use ? or switch"),
                    "toOptional", new Replacement("T203", "use switch")),
            "Bytes", Map.of(
                    "get", new Replacement("T204", "use getUint8(offset), which returns Option<int>"),
                    "length", new Replacement("T203", "use size()"),
                    "toByteArray", new Replacement("T203", "byte arrays are for Java callers only")));

    public static Replacement javaMethod(String kind, String name) {
        Map<String, Replacement> m = JAVA_METHODS.get(kind);
        Replacement r = m == null ? null : m.get(name);
        return r != null ? r : COMMON.get(name);
    }

    private static final Map<String, Replacement> JAVA_STATICS = Map.ofEntries(
            Map.entry("Integer.parseInt", new Replacement("T204", "use parseInt(s), which returns Option<int>")),
            Map.entry("Integer.valueOf", new Replacement("T204", "use parseInt(s), which returns Option<int>")),
            Map.entry("Long.parseLong", new Replacement("T204", "use parseLong(s), which returns Option<long>")),
            Map.entry("Long.valueOf", new Replacement("T204", "use parseLong(s), which returns Option<long>")),
            Map.entry("Double.parseDouble", new Replacement("T204", "parsing doubles is not available in v0.2")),
            Map.entry("Math.abs", new Replacement("T203", "use abs(x)")),
            Map.entry("Math.min", new Replacement("T203", "use min(a, b)")),
            Map.entry("Math.max", new Replacement("T203", "use max(a, b)")),
            Map.entry("Math.floor", new Replacement("T203", "use floor(x)")),
            Map.entry("Math.ceil", new Replacement("T203", "use ceil(x)")),
            Map.entry("Math.round", new Replacement("T203", "use round(x)")),
            Map.entry("Math.floorDiv", new Replacement("T204", "use divide(a, b), which returns Option")),
            Map.entry("Math.floorMod", new Replacement("T204", "use remainder(a, b), which returns Option")),
            Map.entry("Math.toIntExact", new Replacement("T204", "use toInt(x), which returns Option<int>")),
            Map.entry("Math.addExact", new Replacement("T204", "addExact throws; int and long wrap on overflow")),
            Map.entry("Math.multiplyExact", new Replacement("T204", "multiplyExact throws; int and long wrap")),
            Map.entry("Math.random", new Replacement("T203", "Total has no randomness; pass the value in from Java")),
            Map.entry("System.currentTimeMillis", new Replacement("T203",
                    "Total has no clock; pass the time in from Java")),
            Map.entry("System.nanoTime", new Replacement("T203", "Total has no clock; pass the time in from Java")),
            Map.entry("String.valueOf", new Replacement("T203", "use string +, as in \"\" + x")),
            Map.entry("String.format", new Replacement("T203", "use string +")),
            Map.entry("Optional.of", new Replacement("T203", "write Some(x)")),
            Map.entry("Optional.empty", new Replacement("T203", "write None")),
            Map.entry("Optional.ofNullable", new Replacement("T203", "Total has no null; write Some(x) or None")),
            Map.entry("List.copyOf", new Replacement("T203", "Total lists are already immutable")),
            Map.entry("Objects.equals", new Replacement("T203", "use ==")),
            Map.entry("Map.entry", new Replacement("T203", "write Map.of(k1, v1, k2, v2, ...)")),
            Map.entry("Map.ofEntries", new Replacement("T203", "write Map.of(k1, v1, k2, v2, ...)")));

    public static Replacement javaStatic(String qualifier, String name) {
        Replacement r = JAVA_STATICS.get(qualifier + "." + name);
        if (r != null) {
            return r;
        }
        return switch (qualifier) {
            case "System" -> new Replacement("T203", "Total has no effects; logging and I/O belong in Java");
            case "Math", "Integer", "Long", "Double", "Objects", "Arrays", "Collections", "Optional",
                    "Character", "Boolean", "Thread", "Runtime", "LocalDate", "Instant", "Files", "Paths" ->
                    new Replacement("T203", "Java methods cannot be called from Total");
            default -> null;
        };
    }

    // ---- Spec parser ---------------------------------------------------------------------------------------------

    private static final class SpecParser {
        private static final Pattern TOKEN = Pattern.compile("\\s*(\\.\\.\\.|->|[A-Za-z][A-Za-z0-9]*|[<>(),.:])");

        private final String spec;
        private final List<String> tokens = new ArrayList<>();
        private final String java;
        private int i;

        SpecParser(String spec) {
            this.spec = spec;
            int eq = spec.indexOf(" = ");
            this.java = spec.substring(eq + 3).trim();
            Matcher m = TOKEN.matcher(spec.substring(0, eq));
            while (m.lookingAt()) {
                tokens.add(m.group(1));
                m.region(m.end(), m.regionEnd());
            }
            if (!m.hitEnd() && m.regionStart() != m.regionEnd()) {
                throw new IllegalStateException("bad builtin spec: " + spec);
            }
        }

        Builtin parse() {
            Type receiver = null;
            String owner;
            if (peek().equals("static")) {
                next();
                owner = next();
            } else {
                receiver = type();
                owner = kindOf(receiver);
            }
            expect(".");
            String name = next();
            expect("(");
            List<Param> params = new ArrayList<>();
            boolean varargs = false;
            while (!peek().equals(")")) {
                params.add(param());
                if (peek().equals("...")) {
                    next();
                    varargs = true;
                }
                if (peek().equals(",")) {
                    next();
                }
            }
            expect(")");
            expect(":");
            Type result = type();
            if (i != tokens.size()) {
                throw new IllegalStateException("trailing tokens in builtin spec: " + spec);
            }
            return new Builtin(owner, name, receiver, params, varargs, result, java);
        }

        private Param param() {
            if (peek().equals("(")) {
                next();
                List<Type> ps = new ArrayList<>();
                while (!peek().equals(")")) {
                    ps.add(type());
                    if (peek().equals(",")) {
                        next();
                    }
                }
                expect(")");
                expect("->");
                return new LambdaParam(ps, type());
            }
            Type t = type();
            if (peek().equals("->")) {
                next();
                return new LambdaParam(List.of(t), type());
            }
            return new ValueParam(t);
        }

        private Type type() {
            String name = next();
            List<Type> args = new ArrayList<>();
            if (peek().equals("<")) {
                next();
                while (!peek().equals(">")) {
                    args.add(type());
                    if (peek().equals(",")) {
                        next();
                    }
                }
                expect(">");
            }
            return switch (name) {
                case "int" -> Type.INT;
                case "long" -> Type.LONG;
                case "double" -> Type.DOUBLE;
                case "boolean" -> Type.BOOLEAN;
                case "String" -> Type.STRING;
                case "Bytes" -> Type.BYTES;
                case "Unit" -> Type.UNIT;
                case "Option" -> new Type.OptionT(args.get(0));
                case "List" -> new Type.ListT(args.get(0));
                case "Set" -> new Type.SetT(args.get(0));
                case "Result" -> new Type.ResultT(args.get(0), args.get(1));
                case "Map" -> new Type.MapT(args.get(0), args.get(1));
                case "Pair" -> new Type.PairT(args.get(0), args.get(1));
                default -> {
                    if (name.length() != 1) {
                        throw new IllegalStateException("unknown type " + name + " in builtin spec: " + spec);
                    }
                    yield new Type.Var(name);
                }
            };
        }

        private String peek() {
            return i < tokens.size() ? tokens.get(i) : "";
        }

        private String next() {
            return tokens.get(i++);
        }

        private void expect(String t) {
            if (!next().equals(t)) {
                throw new IllegalStateException("expected " + t + " in builtin spec: " + spec);
            }
        }
    }
}
