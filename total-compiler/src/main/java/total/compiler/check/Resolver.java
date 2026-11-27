package total.compiler.check;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import total.compiler.Diagnostics;
import total.compiler.ast.Ast;
import total.compiler.ast.Ast.Component;
import total.compiler.ast.Ast.CompilationUnit;
import total.compiler.ast.Ast.Name;
import total.compiler.ast.Ast.Pos;
import total.compiler.ast.Ast.TypeRef;
import total.compiler.check.Symbols.ConstantSymbol;
import total.compiler.check.Symbols.Field;
import total.compiler.check.Symbols.FileSymbol;
import total.compiler.check.Symbols.FunctionSymbol;
import total.compiler.check.Symbols.TypeSymbol;

/**
 * Phase 2: builds the symbol tables for every file (declarations, imports, Total types) and resolves every written
 * type. Reports T101-T104, T201 for unknown types and imports, T222 and T303.
 */
public final class Resolver {
    private final Diagnostics diags;
    private final Program program = new Program();

    public Resolver(Diagnostics diags) {
        this.diags = diags;
    }

    public Program resolve(List<CompilationUnit> units) {
        for (CompilationUnit unit : units) {
            declare(unit);
        }
        for (FileSymbol file : program.files) {
            resolveImports(file);
        }
        for (FileSymbol file : program.files) {
            resolveTypeDecls(file);
        }
        for (FileSymbol file : program.files) {
            checkSealedPermits(file);
        }
        checkTypeCycles();
        for (FileSymbol file : program.files) {
            resolveSignatures(file);
        }
        return program;
    }

    private Path path(FileSymbol file) {
        return file.unit().relativePath();
    }

    // ---- Declarations --------------------------------------------------------------------------------------------

    private void declare(CompilationUnit unit) {
        FileSymbol file = new FileSymbol(unit);
        program.files.add(file);
        Path rel = unit.relativePath();

        String expectedPackage = rel.getParent() == null ? "" : rel.getParent().toString().replace('/', '.')
                .replace('\\', '.');
        if (!unit.packageName().name().equals(expectedPackage)) {
            diags.error(rel, unit.packageName().pos(), "T222",
                    "package " + unit.packageName().name() + " does not match the file's directory "
                            + (expectedPackage.isEmpty() ? "(the source root)" : expectedPackage),
                    expectedPackage.isEmpty() ? "move the file into a directory named after its package"
                            : "write 'package " + expectedPackage + ";' or move the file");
        }
        if (!Names.isJavaIdentifier(unit.className())) {
            diags.error(rel, new Pos(1, 1), "T222", "file name " + unit.className()
                    + ".tl is not a valid Java class name", "rename the file, for example to Tax.tl");
        }

        Map<String, Object> pkg = program.packages.computeIfAbsent(unit.packageName().name(),
                k -> new LinkedHashMap<>());

        for (Ast.RecordDecl r : unit.records()) {
            declareType(file, pkg, new TypeSymbol(r, file));
        }
        for (Ast.SealedDecl s : unit.sealedInterfaces()) {
            declareType(file, pkg, new TypeSymbol(s, file));
        }
        for (Ast.FunctionDecl f : unit.functions()) {
            String name = f.name().name();
            if (file.functions.containsKey(name)) {
                diags.error(rel, f.name().pos(), "T303", "duplicate function " + name,
                        "Total has no overloading; give each function a unique name");
            } else if (Names.BUILTIN_FUNCTIONS.contains(name)) {
                diags.error(rel, f.name().pos(), "T303", "function " + name + " has the name of a built-in",
                        "choose another name");
            } else if (Names.RESERVED.contains(name) || Names.OBJECT_METHODS.contains(name)) {
                diags.error(rel, f.name().pos(), "T303", "name " + name + " is reserved",
                        Names.OBJECT_METHODS.contains(name) ? "it is a method of java.lang.Object; choose another name"
                                : "choose another name");
            } else {
                file.functions.put(name, new FunctionSymbol(f, file));
            }
        }
        for (Ast.ConstantDecl c : unit.constants()) {
            String name = c.name().name();
            if (file.constants.containsKey(name) || file.functions.containsKey(name)) {
                diags.error(rel, c.name().pos(), "T303", "name " + name + " is declared twice in this file",
                        "give each constant and function a unique name");
            } else if (Names.RESERVED.contains(name)) {
                diags.error(rel, c.name().pos(), "T303", "name " + name + " is reserved", "choose another name");
            } else {
                file.constants.put(name, new ConstantSymbol(c, file));
            }
        }
        if (file.generatesClass()) {
            Object existing = pkg.get(unit.className());
            if (Names.RESERVED.contains(unit.className())) {
                diags.error(rel, new Pos(1, 1), "T303", "file name " + unit.className() + " is reserved",
                        "rename the file");
            } else if (existing != null) {
                diags.error(rel, new Pos(1, 1), "T303", "file class " + unit.className()
                        + " has the same name as " + describe(existing) + " in package " + file.packageName(),
                        "rename the file or the type");
            } else {
                pkg.put(unit.className(), file);
            }
        }
    }

    private void declareType(FileSymbol file, Map<String, Object> pkg, TypeSymbol type) {
        String name = type.simpleName();
        Pos pos = type.decl().name().pos();
        if (Names.RESERVED.contains(name)) {
            diags.error(path(file), pos, "T303", "type name " + name + " is reserved", "choose another name");
            return;
        }
        Object existing = pkg.get(name);
        if (existing != null) {
            diags.error(path(file), pos, "T303", "type " + name + " is already declared as " + describe(existing)
                    + " in package " + file.packageName(), "names must be unique within a package");
            return;
        }
        pkg.put(name, type);
        file.types.add(type);
    }

    private static String describe(Object symbol) {
        if (symbol instanceof TypeSymbol t) {
            return (t.isRecord() ? "record " : "sealed interface ") + t.simpleName() + " in "
                    + t.file().unit().relativePath();
        }
        return "the class of " + ((FileSymbol) symbol).unit().relativePath();
    }

    private void resolveImports(FileSymbol file) {
        for (Name imp : file.unit().imports()) {
            Object target = program.lookupQualified(imp.name());
            String simple = imp.name().substring(imp.name().lastIndexOf('.') + 1);
            if (target == null) {
                diags.error(path(file), imp.pos(), "T201", "import " + imp.name()
                        + " is not a Total type or file", "Total code can only use Total types and files; "
                        + "Java classes cannot be imported");
            } else if (file.imports.containsKey(simple) && file.imports.get(simple) != target) {
                diags.error(path(file), imp.pos(), "T303", "two imports are named " + simple,
                        "Total has no qualified type names; rename one of the types");
            } else {
                Object local = program.packages.get(file.packageName()).get(simple);
                if (local != null && local != target) {
                    diags.error(path(file), imp.pos(), "T303", "import " + imp.name() + " clashes with "
                            + describe(local), "rename one of them");
                } else {
                    file.imports.put(simple, target);
                }
            }
        }
    }

    // ---- Types ---------------------------------------------------------------------------------------------------

    private void resolveTypeDecls(FileSymbol file) {
        for (TypeSymbol t : file.types) {
            t.decl().nonEmptyBody().ifPresent(p -> diags.error(path(file), p, "T102",
                    (t.isRecord() ? "record " : "sealed interface ") + t.simpleName() + " has a non-empty body",
                    "bodies are always empty; validate in a function that returns Result"));
            List<Name> supers = t.decl() instanceof Ast.RecordDecl r ? r.implementsNames()
                    : ((Ast.SealedDecl) t.decl()).extendsNames();
            for (Name s : supers) {
                TypeSymbol sup = program.lookupType(file, s.name());
                if (sup == null || sup.isRecord()) {
                    diags.error(path(file), s.pos(), "T104", t.simpleName() + " implements " + s.name()
                            + ", which is not a sealed interface declared in Total",
                            sup == null ? "declare it: sealed interface " + s.name() + " permits " + t.simpleName()
                                    + " {}" : "records cannot be extended; declare a sealed interface");
                } else if (!sup.packageName().equals(t.packageName())) {
                    diags.error(path(file), s.pos(), "T104", t.simpleName() + " implements " + s.name()
                            + ", which is declared in package " + sup.packageName() + ", not " + t.packageName(),
                            "a sealed interface permits only types from its own package");
                } else if (!t.supertypes.contains(sup)) {
                    t.supertypes.add(sup);
                }
            }
            if (t.decl() instanceof Ast.RecordDecl r) {
                Set<String> names = new HashSet<>();
                for (Component c : r.components()) {
                    Type type = resolveComponentType(file, c.type());
                    if (!names.add(c.name().name())) {
                        diags.error(path(file), c.name().pos(), "T303", "duplicate component " + c.name().name(),
                                "component names must be unique");
                    } else if (Names.OBJECT_METHODS.contains(c.name().name())) {
                        diags.error(path(file), c.name().pos(), "T303", "component name " + c.name().name()
                                + " is reserved", "it is a method of java.lang.Object; choose another name");
                    }
                    t.components.add(new Field(c.name().name(), type, c.name().pos()));
                }
            }
        }
    }

    private void checkSealedPermits(FileSymbol file) {
        for (TypeSymbol t : file.types) {
            if (!(t.decl() instanceof Ast.SealedDecl s)) {
                continue;
            }
            List<TypeSymbol> implementers = new ArrayList<>();
            for (FileSymbol f : program.files) {
                for (TypeSymbol other : f.types) {
                    if (other.supertypes.contains(t)) {
                        implementers.add(other);
                    }
                }
            }
            if (s.permits().isPresent()) {
                for (Name p : s.permits().get()) {
                    TypeSymbol permitted = program.lookupType(file, p.name());
                    if (permitted == null || !permitted.packageName().equals(t.packageName())) {
                        diags.error(path(file), p.pos(), "T104", "sealed interface " + t.simpleName()
                                + " permits " + p.name() + ", which is not a Total type in package "
                                + t.packageName(), "permit only records and sealed interfaces of this package");
                    } else if (!permitted.supertypes.contains(t)) {
                        diags.error(path(file), p.pos(), "T104", "sealed interface " + t.simpleName()
                                + " permits " + p.name() + ", but " + p.name() + " does not implement it",
                                "add 'implements " + t.simpleName() + "' to " + p.name());
                    } else if (!t.permits.contains(permitted)) {
                        t.permits.add(permitted);
                    }
                }
                for (TypeSymbol impl : implementers) {
                    if (!t.permits.contains(impl)) {
                        diags.error(path(impl.file()), impl.decl().name().pos(), "T104", impl.simpleName()
                                + " implements " + t.simpleName() + ", which does not permit it",
                                "add " + impl.simpleName() + " to the permits list of " + t.simpleName());
                    }
                }
            } else {
                t.permits.addAll(implementers);
            }
            if (t.permits.isEmpty()) {
                diags.error(path(file), t.decl().name().pos(), "T104", "sealed interface " + t.simpleName()
                        + " permits no types", "declare a record that implements it");
            }
        }
    }

    /** T103: no type reaches itself through its components or permitted types. */
    private void checkTypeCycles() {
        Map<TypeSymbol, Integer> state = new HashMap<>();
        for (FileSymbol f : program.files) {
            for (TypeSymbol t : f.types) {
                findCycle(t, state, new ArrayList<>());
            }
        }
    }

    private void findCycle(TypeSymbol t, Map<TypeSymbol, Integer> state, List<TypeSymbol> path) {
        Integer s = state.get(t);
        if (s != null && s == 2) {
            return;
        }
        if (s != null && s == 1) {
            List<TypeSymbol> cycle = new ArrayList<>(path.subList(path.indexOf(t), path.size()));
            cycle.add(t);
            StringBuilder chain = new StringBuilder();
            for (TypeSymbol c : cycle) {
                chain.append(chain.isEmpty() ? "" : " -> ").append(c.simpleName());
            }
            TypeSymbol first = cycle.get(0);
            diags.error(path(first.file()), first.decl().name().pos(), "T103", "type " + first.simpleName()
                    + " reaches itself through its components: " + chain,
                    "recursive data has no use without recursion; flatten it into a List");
            return;
        }
        state.put(t, 1);
        path.add(t);
        List<TypeSymbol> next = new ArrayList<>(t.permits);
        for (Field c : t.components) {
            collectNamed(c.type(), next);
        }
        for (TypeSymbol n : next) {
            findCycle(n, state, path);
        }
        path.remove(path.size() - 1);
        state.put(t, 2);
    }

    private static void collectNamed(Type type, List<TypeSymbol> out) {
        if (type instanceof Type.Named n) {
            out.add(n.sym());
        }
        for (Type a : type.args()) {
            collectNamed(a, out);
        }
    }

    private void resolveSignatures(FileSymbol file) {
        for (FunctionSymbol f : file.functions.values()) {
            Set<String> names = new HashSet<>();
            for (Ast.Param p : f.decl().params()) {
                f.paramTypes.add(resolveType(file, p.type()));
                if (!names.add(p.name().name())) {
                    diags.error(path(file), p.name().pos(), "T303", "duplicate parameter " + p.name().name(),
                            "parameter names must be unique");
                }
            }
            f.returnType = resolveType(file, f.decl().returnType());
        }
        for (ConstantSymbol c : file.constants.values()) {
            c.type = resolveType(file, c.decl().type());
        }
    }

    /** Resolves a record component type, which may not be Result, Pair or Unit (T101). */
    private Type resolveComponentType(FileSymbol file, TypeRef ref) {
        Type t = resolveType(file, ref);
        String bad = disallowedInComponent(t);
        if (bad != null) {
            diags.error(path(file), ref.pos(), "T101", "record component type " + t + " is not allowed: " + bad
                    + " cannot be stored in a record", "components are int, long, double, boolean, String, "
                    + "Option, List, Set, Map, Bytes or Total types");
        }
        return t;
    }

    private static String disallowedInComponent(Type t) {
        if (t instanceof Type.ResultT) {
            return "Result";
        }
        if (t instanceof Type.PairT) {
            return "Pair";
        }
        if (t == Type.UNIT) {
            return "Unit";
        }
        for (Type a : t.args()) {
            String bad = disallowedInComponent(a);
            if (bad != null) {
                return bad;
            }
        }
        return null;
    }

    /** Resolves a written type in the scope of {@code file}. Reports T201 for unknown names or wrong arity. */
    public Type resolveType(FileSymbol file, TypeRef ref) {
        return resolveType(program, diags, file, ref);
    }

    static Type resolveType(Program program, Diagnostics diags, FileSymbol file, TypeRef ref) {
        List<Type> args = new ArrayList<>();
        for (TypeRef a : ref.args()) {
            args.add(resolveType(program, diags, file, a));
        }
        Path p = file.unit().relativePath();
        int arity = switch (ref.name()) {
            case "Option", "List", "Set" -> 1;
            case "Result", "Map", "Pair" -> 2;
            default -> 0;
        };
        if (args.size() != arity) {
            if (arity == 0 && !isKnownSimple(ref.name()) && program.lookupType(file, ref.name()) == null) {
                return unknownType(program, diags, file, ref);
            }
            diags.error(p, ref.pos(), "T201", ref.name() + " takes " + arity + " type argument"
                    + (arity == 1 ? "" : "s") + ", but " + args.size() + " were given",
                    arity == 0 ? "Total records and sealed interfaces are not generic" : "write " + example(ref.name()));
            return Type.ERROR;
        }
        return switch (ref.name()) {
            case "int" -> Type.INT;
            case "long" -> Type.LONG;
            case "double" -> Type.DOUBLE;
            case "boolean" -> Type.BOOLEAN;
            case "String" -> Type.STRING;
            case "Unit" -> Type.UNIT;
            case "Bytes" -> Type.BYTES;
            case "Option" -> new Type.OptionT(args.get(0));
            case "List" -> new Type.ListT(args.get(0));
            case "Set" -> new Type.SetT(args.get(0));
            case "Result" -> new Type.ResultT(args.get(0), args.get(1));
            case "Map" -> new Type.MapT(args.get(0), args.get(1));
            case "Pair" -> new Type.PairT(args.get(0), args.get(1));
            default -> {
                TypeSymbol t = program.lookupType(file, ref.name());
                yield t == null ? unknownType(program, diags, file, ref) : new Type.Named(t);
            }
        };
    }

    private static boolean isKnownSimple(String name) {
        return switch (name) {
            case "int", "long", "double", "boolean", "String", "Unit", "Bytes" -> true;
            default -> false;
        };
    }

    private static String example(String name) {
        return switch (name) {
            case "Option" -> "Option<int>";
            case "List" -> "List<String>";
            case "Set" -> "Set<int>";
            case "Result" -> "Result<long, ParseError>";
            case "Map" -> "Map<String, int>";
            default -> "Pair<String, int>";
        };
    }

    private static Type unknownType(Program program, Diagnostics diags, FileSymbol file, TypeRef ref) {
        String hint = switch (ref.name()) {
            case "Optional" -> "Total spells it Option<T>";
            case "Integer" -> "use int; type arguments may be primitives, as in List<int>";
            case "Long" -> "use long; type arguments may be primitives, as in List<long>";
            case "Double" -> "use double";
            case "Boolean", "bool" -> "use boolean";
            case "Void" -> "use Unit, as in Result<Unit, E>";
            case "ArrayList", "LinkedList", "HashMap", "TreeMap", "HashSet", "LinkedHashMap", "LinkedHashSet",
                    "TreeSet" -> "use List, Set or Map; Total collections are immutable";
            case "Function", "Predicate", "BiFunction", "Supplier", "Consumer" ->
                    "user functions cannot take or return functions in v0.2";
            case "Object" -> "Total has no Object type; use a sealed interface";
            default -> {
                List<String> candidates = new ArrayList<>(List.of("int", "long", "double", "boolean", "String",
                        "Option", "Result", "List", "Set", "Map", "Pair", "Bytes", "Unit"));
                Map<String, Object> pkg = program.packages.get(file.packageName());
                if (pkg != null) {
                    for (Map.Entry<String, Object> e : pkg.entrySet()) {
                        if (e.getValue() instanceof TypeSymbol) {
                            candidates.add(e.getKey());
                        }
                    }
                }
                String s = Names.suggest(ref.name(), candidates);
                yield s != null ? "did you mean " + s + "?"
                        : "declare it as a record in Total, or import it from another Total package";
            }
        };
        diags.error(file.unit().relativePath(), ref.pos(), "T201", "unknown type " + ref.name(), hint);
        return Type.ERROR;
    }
}
