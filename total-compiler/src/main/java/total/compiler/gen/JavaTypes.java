package total.compiler.gen;

import java.util.Set;
import java.util.TreeSet;
import total.compiler.check.Type;

/** Renders Total types as Java types and tracks the imports a generated file needs. */
final class JavaTypes {
    private final String packageName;
    private final Set<String> imports = new TreeSet<>();

    JavaTypes(String packageName) {
        this.packageName = packageName;
    }

    Set<String> imports() {
        return imports;
    }

    /** Records that the generated file uses {@code qualifiedName}; returns its simple name. */
    String use(String qualifiedName) {
        int dot = qualifiedName.lastIndexOf('.');
        if (!qualifiedName.substring(0, dot).equals(packageName) && !qualifiedName.startsWith("java.lang.")) {
            imports.add(qualifiedName);
        }
        return qualifiedName.substring(dot + 1);
    }

    String runtime(String simpleName) {
        return use("total.runtime." + simpleName);
    }

    /** The Java type for {@code t}; primitives stay primitive unless {@code boxed}. */
    String java(Type t, boolean boxed) {
        return switch (t) {
            case Type.Prim p -> switch (p) {
                case INT -> boxed ? "Integer" : "int";
                case LONG -> boxed ? "Long" : "long";
                case DOUBLE -> boxed ? "Double" : "double";
                case BOOLEAN -> boxed ? "Boolean" : "boolean";
            };
            case Type.Simple s -> switch (s) {
                case STRING -> "String";
                case UNIT -> runtime("Unit");
                case BYTES -> runtime("Bytes");
            };
            case Type.OptionT o -> use("java.util.Optional") + "<" + java(o.elem(), true) + ">";
            case Type.ResultT r -> runtime("Result") + "<" + java(r.ok(), true) + ", " + java(r.err(), true) + ">";
            case Type.ListT l -> use("java.util.List") + "<" + java(l.elem(), true) + ">";
            case Type.SetT s -> use("java.util.Set") + "<" + java(s.elem(), true) + ">";
            case Type.MapT m -> use("java.util.Map") + "<" + java(m.key(), true) + ", " + java(m.value(), true) + ">";
            case Type.PairT p -> runtime("Pair") + "<" + java(p.first(), true) + ", " + java(p.second(), true) + ">";
            case Type.Named n -> use(n.sym().qualifiedName());
            case Type.Var v -> throw new IllegalStateException("type variable in generated code: " + v);
            case Type.Error e -> throw new IllegalStateException("error type in generated code");
        };
    }

    /** Explicit type arguments for a generic call, as in {@code <Integer>} or {@code <Long, ParseError>}. */
    String witness(Type... args) {
        StringBuilder s = new StringBuilder("<");
        for (int i = 0; i < args.length; i++) {
            s.append(i == 0 ? "" : ", ").append(java(args[i], true));
        }
        return s.append('>').toString();
    }

    /** A Java string literal with the given value. Non-ASCII characters are written as unicode escapes. */
    static String stringLiteral(String value) {
        StringBuilder s = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> s.append("\\\"");
                case '\\' -> s.append("\\\\");
                case '\n' -> s.append("\\n");
                case '\r' -> s.append("\\r");
                case '\t' -> s.append("\\t");
                case '\b' -> s.append("\\b");
                case '\f' -> s.append("\\f");
                default -> {
                    if (c < 0x20 || c > 0x7E) {
                        s.append(String.format("\\u%04x", (int) c));
                    } else {
                        s.append(c);
                    }
                }
            }
        }
        return s.append('"').toString();
    }
}
