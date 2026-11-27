package total.compiler.check;

import java.util.List;

/** A Total type. Displayed in Total's own spelling, as in {@code Result<long, ParseError>}. */
public sealed interface Type {

    enum Prim implements Type {
        INT("int"), LONG("long"), DOUBLE("double"), BOOLEAN("boolean");

        private final String spelling;

        Prim(String spelling) {
            this.spelling = spelling;
        }

        public boolean isNumeric() {
            return this != BOOLEAN;
        }

        public boolean isIntegral() {
            return this == INT || this == LONG;
        }

        @Override
        public String toString() {
            return spelling;
        }
    }

    /** Types with no type arguments that are not primitives or user types. */
    enum Simple implements Type {
        STRING("String"), UNIT("Unit"), BYTES("Bytes");

        private final String spelling;

        Simple(String spelling) {
            this.spelling = spelling;
        }

        @Override
        public String toString() {
            return spelling;
        }
    }

    record OptionT(Type elem) implements Type {
        @Override
        public String toString() {
            return "Option<" + elem + ">";
        }
    }

    record ResultT(Type ok, Type err) implements Type {
        @Override
        public String toString() {
            return "Result<" + ok + ", " + err + ">";
        }
    }

    record ListT(Type elem) implements Type {
        @Override
        public String toString() {
            return "List<" + elem + ">";
        }
    }

    record SetT(Type elem) implements Type {
        @Override
        public String toString() {
            return "Set<" + elem + ">";
        }
    }

    record MapT(Type key, Type value) implements Type {
        @Override
        public String toString() {
            return "Map<" + key + ", " + value + ">";
        }
    }

    record PairT(Type first, Type second) implements Type {
        @Override
        public String toString() {
            return "Pair<" + first + ", " + second + ">";
        }
    }

    /** A record or sealed interface declared in Total. Equal when the symbols are the same. */
    record Named(Symbols.TypeSymbol sym) implements Type {
        @Override
        public String toString() {
            return sym.simpleName();
        }
    }

    /** A type variable in a built-in signature. Never the type of an expression. */
    record Var(String name) implements Type {
        @Override
        public String toString() {
            return name;
        }
    }

    /** The type of an expression that already has an error. Compatible with everything, to avoid cascades. */
    enum Error implements Type {
        INSTANCE;

        @Override
        public String toString() {
            return "<error>";
        }
    }

    Type INT = Prim.INT;
    Type LONG = Prim.LONG;
    Type DOUBLE = Prim.DOUBLE;
    Type BOOLEAN = Prim.BOOLEAN;
    Type STRING = Simple.STRING;
    Type UNIT = Simple.UNIT;
    Type BYTES = Simple.BYTES;
    Type ERROR = Error.INSTANCE;

    /** The type arguments, in order. */
    default List<Type> args() {
        return switch (this) {
            case OptionT o -> List.of(o.elem());
            case ResultT r -> List.of(r.ok(), r.err());
            case ListT l -> List.of(l.elem());
            case SetT s -> List.of(s.elem());
            case MapT m -> List.of(m.key(), m.value());
            case PairT p -> List.of(p.first(), p.second());
            default -> List.of();
        };
    }

    /** True if this type, or any type argument, is {@link #ERROR}. */
    default boolean hasError() {
        if (this == ERROR) {
            return true;
        }
        for (Type a : args()) {
            if (a.hasError()) {
                return true;
            }
        }
        return false;
    }

    default boolean isNumeric() {
        return this instanceof Prim p && p.isNumeric();
    }

    default boolean isIntegral() {
        return this instanceof Prim p && p.isIntegral();
    }

    default boolean isPrimitive() {
        return this instanceof Prim;
    }
}
