package total.compiler.check;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import total.compiler.check.Symbols.Field;
import total.compiler.check.Symbols.TypeSymbol;

/**
 * Exhaustiveness and reachability of {@code switch} patterns, using the usefulness algorithm over normalized
 * patterns. Sealed interfaces, {@code Option} and {@code Result} have finitely many constructors; numbers and
 * strings have infinitely many values, so only a wildcard ({@code default} or a binding) covers them.
 */
public final class Exhaustiveness {
    private Exhaustiveness() {}

    /** A normalized pattern. */
    public sealed interface NPat {}

    /** Matches anything: {@code default}, {@code val x}, or a type pattern for the whole static type. */
    public record Wild() implements NPat {}

    /** A constructor: {@code Some}, {@code None}, {@code Ok}, {@code Err} or a record, by qualified name. */
    public record Ctor(String name, String display, List<NPat> args) implements NPat {}

    /** An {@code int}, {@code long} or {@code String} constant. */
    public record Lit(Object value) implements NPat {}

    public static final Wild WILD = new Wild();

    private record Sig(String name, String display, List<Type> argTypes) {}

    /** The constructors of {@code t}, or empty if it has infinitely many values. */
    private static Optional<List<Sig>> constructors(Type t) {
        return switch (t) {
            case Type.OptionT o -> Optional.of(List.of(new Sig("Some", "Some", List.of(o.elem())),
                    new Sig("None", "None", List.of())));
            case Type.ResultT r -> Optional.of(List.of(new Sig("Ok", "Ok", List.of(r.ok())),
                    new Sig("Err", "Err", List.of(r.err()))));
            case Type.Named n -> {
                List<Sig> sigs = new ArrayList<>();
                for (TypeSymbol leaf : n.sym().leafRecords()) {
                    sigs.add(recordSig(leaf));
                }
                yield Optional.of(sigs);
            }
            default -> Optional.empty();
        };
    }

    static Sig recordSig(TypeSymbol record) {
        List<Type> types = new ArrayList<>();
        for (Field f : record.components) {
            types.add(f.type());
        }
        return new Sig(record.qualifiedName(), record.simpleName(), types);
    }

    private static Sig signature(Type t, String name) {
        for (Sig s : constructors(t).orElse(List.of())) {
            if (s.name().equals(name)) {
                return s;
            }
        }
        throw new IllegalStateException("constructor " + name + " is not part of " + t);
    }

    /**
     * Returns a value vector that {@code q} matches and no row matches, or empty if every value {@code q} matches
     * is already matched by some row.
     */
    public static Optional<List<NPat>> useful(List<List<NPat>> rows, List<NPat> q, List<Type> types) {
        if (q.isEmpty()) {
            return rows.isEmpty() ? Optional.of(List.of()) : Optional.empty();
        }
        NPat head = q.get(0);
        Type type = types.get(0);
        List<NPat> qTail = q.subList(1, q.size());
        List<Type> tTail = types.subList(1, types.size());
        if (type.hasError()) {
            return Optional.empty();
        }
        if (head instanceof Ctor c) {
            Sig sig = signature(type, c.name());
            return useful(specialize(rows, sig), concat(c.args(), qTail), concat(sig.argTypes(), tTail))
                    .map(w -> rebuild(sig, w));
        }
        if (head instanceof Lit l) {
            return useful(specializeLit(rows, l), qTail, tTail).map(w -> concat(List.of(l), w));
        }
        Optional<List<Sig>> ctors = constructors(type);
        if (ctors.isPresent()) {
            for (Sig sig : ctors.get()) {
                List<NPat> wilds = wilds(sig.argTypes().size());
                Optional<List<NPat>> w = useful(specialize(rows, sig), concat(wilds, qTail),
                        concat(sig.argTypes(), tTail));
                if (w.isPresent()) {
                    return Optional.of(rebuild(sig, w.get()));
                }
            }
            return Optional.empty();
        }
        List<List<NPat>> defaults = new ArrayList<>();
        for (List<NPat> row : rows) {
            if (row.get(0) instanceof Wild) {
                defaults.add(row.subList(1, row.size()));
            }
        }
        return useful(defaults, qTail, tTail).map(w -> concat(List.of(WILD), w));
    }

    private static List<List<NPat>> specialize(List<List<NPat>> rows, Sig sig) {
        List<List<NPat>> out = new ArrayList<>();
        for (List<NPat> row : rows) {
            NPat h = row.get(0);
            List<NPat> tail = row.subList(1, row.size());
            if (h instanceof Ctor c && c.name().equals(sig.name())) {
                out.add(concat(c.args(), tail));
            } else if (h instanceof Wild) {
                out.add(concat(wilds(sig.argTypes().size()), tail));
            }
        }
        return out;
    }

    private static List<List<NPat>> specializeLit(List<List<NPat>> rows, Lit lit) {
        List<List<NPat>> out = new ArrayList<>();
        for (List<NPat> row : rows) {
            NPat h = row.get(0);
            if ((h instanceof Lit l && l.value().equals(lit.value())) || h instanceof Wild) {
                out.add(row.subList(1, row.size()));
            }
        }
        return out;
    }

    private static List<NPat> rebuild(Sig sig, List<NPat> witness) {
        int n = sig.argTypes().size();
        List<NPat> out = new ArrayList<>();
        out.add(new Ctor(sig.name(), sig.display(), new ArrayList<>(witness.subList(0, n))));
        out.addAll(witness.subList(n, witness.size()));
        return out;
    }

    private static List<NPat> wilds(int n) {
        List<NPat> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(WILD);
        }
        return out;
    }

    private static <T> List<T> concat(List<? extends T> a, List<? extends T> b) {
        List<T> out = new ArrayList<>(a);
        out.addAll(b);
        return out;
    }

    /** Renders a missing case for an error message, such as {@code Err(...)} or {@code None}. */
    public static String render(NPat p, boolean top) {
        return switch (p) {
            case Wild w -> top ? "default" : "...";
            case Lit l -> l.value() instanceof String s ? "\"" + s + "\"" : l.value().toString();
            case Ctor c -> {
                if (c.name().equals("None")) {
                    yield "None";
                }
                StringBuilder s = new StringBuilder(c.display()).append('(');
                boolean allWild = c.args().stream().allMatch(a -> a instanceof Wild);
                if (allWild && !c.args().isEmpty()) {
                    s.append("...");
                } else {
                    for (int i = 0; i < c.args().size(); i++) {
                        s.append(i == 0 ? "" : ", ").append(render(c.args().get(i), false));
                    }
                }
                yield s.append(')').toString();
            }
        };
    }
}
