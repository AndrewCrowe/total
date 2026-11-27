package total.compiler.check;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import total.compiler.ast.Ast;
import total.compiler.ast.Ast.Pos;

/** The things a name can resolve to. Symbols use identity equality. */
public final class Symbols {
    private Symbols() {}

    /** Something that can be called or referenced across files: a function or a constant. */
    public sealed interface Member permits FunctionSymbol, ConstantSymbol {
        FileSymbol file();

        String name();

        Pos pos();

        /** {@code name} within its own file, {@code File.name} elsewhere. */
        default String displayName(FileSymbol from) {
            return from == file() ? name() : file().className() + "." + name();
        }
    }

    public enum TypeKind { RECORD, SEALED }

    public static final class TypeSymbol {
        private final Ast.TypeDecl decl;
        private final FileSymbol file;
        /** Record components, resolved in phase 2. */
        public final List<Field> components = new ArrayList<>();
        /** Sealed interfaces this type implements or extends. */
        public final List<TypeSymbol> supertypes = new ArrayList<>();
        /** For a sealed interface: the types it permits, in declaration order. */
        public final List<TypeSymbol> permits = new ArrayList<>();

        TypeSymbol(Ast.TypeDecl decl, FileSymbol file) {
            this.decl = decl;
            this.file = file;
        }

        public Ast.TypeDecl decl() {
            return decl;
        }

        public FileSymbol file() {
            return file;
        }

        public TypeKind kind() {
            return decl instanceof Ast.RecordDecl ? TypeKind.RECORD : TypeKind.SEALED;
        }

        public boolean isRecord() {
            return kind() == TypeKind.RECORD;
        }

        public String simpleName() {
            return decl.name().name();
        }

        public String packageName() {
            return file.packageName();
        }

        public String qualifiedName() {
            return packageName() + "." + simpleName();
        }

        /** True if this type is {@code other} or (transitively) implements it. */
        public boolean isSubtypeOf(TypeSymbol other) {
            if (this == other) {
                return true;
            }
            for (TypeSymbol s : supertypes) {
                if (s.isSubtypeOf(other)) {
                    return true;
                }
            }
            return false;
        }

        /** The records reachable through {@link #permits}, flattening nested sealed interfaces, in order. */
        public List<TypeSymbol> leafRecords() {
            List<TypeSymbol> out = new ArrayList<>();
            collectLeaves(this, out, new ArrayList<>());
            return out;
        }

        private static void collectLeaves(TypeSymbol t, List<TypeSymbol> out, List<TypeSymbol> seen) {
            if (seen.contains(t)) {
                return;
            }
            seen.add(t);
            if (t.isRecord()) {
                if (!out.contains(t)) {
                    out.add(t);
                }
                return;
            }
            for (TypeSymbol p : t.permits) {
                collectLeaves(p, out, seen);
            }
        }

        public Field component(String name) {
            for (Field f : components) {
                if (f.name().equals(name)) {
                    return f;
                }
            }
            return null;
        }

        @Override
        public String toString() {
            return qualifiedName();
        }
    }

    public record Field(String name, Type type, Pos pos) {}

    public static final class FileSymbol {
        private final Ast.CompilationUnit unit;
        public final Map<String, FunctionSymbol> functions = new LinkedHashMap<>();
        public final Map<String, ConstantSymbol> constants = new LinkedHashMap<>();
        public final List<TypeSymbol> types = new ArrayList<>();
        /** Visible simple names from imports: a Total type or a Total file. */
        public final Map<String, Object> imports = new LinkedHashMap<>();

        FileSymbol(Ast.CompilationUnit unit) {
            this.unit = unit;
        }

        public Ast.CompilationUnit unit() {
            return unit;
        }

        public String className() {
            return unit.className();
        }

        public String packageName() {
            return unit.packageName().name();
        }

        public String qualifiedName() {
            return packageName() + "." + className();
        }

        /** A file that declares only types generates no class of its own. */
        public boolean generatesClass() {
            return !functions.isEmpty() || !constants.isEmpty();
        }

        @Override
        public String toString() {
            return qualifiedName();
        }
    }

    public static final class FunctionSymbol implements Member {
        private final Ast.FunctionDecl decl;
        private final FileSymbol file;
        public final List<Type> paramTypes = new ArrayList<>();
        public Type returnType = Type.ERROR;

        FunctionSymbol(Ast.FunctionDecl decl, FileSymbol file) {
            this.decl = decl;
            this.file = file;
        }

        public Ast.FunctionDecl decl() {
            return decl;
        }

        @Override
        public FileSymbol file() {
            return file;
        }

        @Override
        public String name() {
            return decl.name().name();
        }

        @Override
        public Pos pos() {
            return decl.name().pos();
        }

        public boolean isPrivate() {
            return decl.isPrivate();
        }

        @Override
        public String toString() {
            return file.className() + "." + name();
        }
    }

    public static final class ConstantSymbol implements Member {
        private final Ast.ConstantDecl decl;
        private final FileSymbol file;
        public Type type = Type.ERROR;

        ConstantSymbol(Ast.ConstantDecl decl, FileSymbol file) {
            this.decl = decl;
            this.file = file;
        }

        public Ast.ConstantDecl decl() {
            return decl;
        }

        @Override
        public FileSymbol file() {
            return file;
        }

        @Override
        public String name() {
            return decl.name().name();
        }

        @Override
        public Pos pos() {
            return decl.name().pos();
        }

        public boolean isPrivate() {
            return decl.isPrivate();
        }

        @Override
        public String toString() {
            return file.className() + "." + name();
        }
    }

    public enum LocalKind { PARAM, LOCAL, BINDING, LAMBDA_PARAM }

    /** A parameter, local, pattern binding or lambda parameter. */
    public static final class LocalVar {
        private final String name;
        private final Type type;
        private final Pos pos;
        private final LocalKind kind;
        boolean used;

        LocalVar(String name, Type type, Pos pos, LocalKind kind) {
            this.name = name;
            this.type = type;
            this.pos = pos;
            this.kind = kind;
        }

        public String name() {
            return name;
        }

        public Type type() {
            return type;
        }

        public Pos pos() {
            return pos;
        }

        public LocalKind kind() {
            return kind;
        }

        public boolean used() {
            return used;
        }
    }
}
