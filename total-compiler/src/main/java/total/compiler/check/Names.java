package total.compiler.check;

import java.util.Collection;
import java.util.Set;

/** Names Total reserves, and "did you mean" suggestions for misspelled ones. */
public final class Names {
    private Names() {}

    /**
     * Names the generated Java uses for types, plus Total's own built-in names. A Total type, file, function,
     * constant or local with one of these names would be ambiguous in the source or would break the generated Java.
     */
    public static final Set<String> RESERVED = Set.of(
            "Some", "None", "Ok", "Err", "Option", "Result", "List", "Set", "Map", "Pair", "Bytes", "Unit",
            "String", "Optional", "Lists", "Sets", "Maps", "Strings", "Numbers", "Options", "Boundary",
            "TotalErrorException", "Math", "Locale", "Objects", "Integer", "Long", "Double", "Boolean", "Object",
            "System", "AssertionError", "Override", "Function", "Character", "Number", "Comparable", "Iterable",
            "Record", "Enum", "Class", "Thread", "Runtime", "Exception", "Error", "Throwable", "Void");

    /** Methods of {@link Object}; a static method or record component with one of these names breaks Java. */
    public static final Set<String> OBJECT_METHODS = Set.of(
            "toString", "hashCode", "equals", "getClass", "notify", "notifyAll", "wait", "finalize", "clone");

    /** Free built-in functions; user functions may not reuse these names. */
    public static final Set<String> BUILTIN_FUNCTIONS = Set.of(
            "divide", "remainder", "abs", "min", "max", "floor", "ceil", "round", "toInt", "toDouble",
            "parseInt", "parseLong");

    public static boolean isJavaIdentifier(String s) {
        if (s.isEmpty() || !Character.isJavaIdentifierStart(s.charAt(0))) {
            return false;
        }
        for (int i = 1; i < s.length(); i++) {
            if (!Character.isJavaIdentifierPart(s.charAt(i))) {
                return false;
            }
        }
        return !javax.lang.model.SourceVersion.isKeyword(s) && !s.equals("_");
    }

    /** The closest candidate within a small edit distance, or null. */
    public static String suggest(String name, Collection<String> candidates) {
        String best = null;
        int bestDistance = Math.max(1, name.length() / 3) + 1;
        for (String c : candidates) {
            int d = distance(name.toLowerCase(java.util.Locale.ROOT), c.toLowerCase(java.util.Locale.ROOT));
            if (d < bestDistance) {
                bestDistance = d;
                best = c;
            }
        }
        return best;
    }

    private static int distance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] t = prev;
            prev = cur;
            cur = t;
        }
        return prev[b.length()];
    }
}
