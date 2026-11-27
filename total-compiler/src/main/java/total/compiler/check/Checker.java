package total.compiler.check;

import java.math.BigInteger;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import total.compiler.Diagnostics;
import total.compiler.ast.Ast;
import total.compiler.ast.Ast.*;
import total.compiler.check.Builtins.Builtin;
import total.compiler.check.Builtins.LambdaParam;
import total.compiler.check.Builtins.ValueParam;
import total.compiler.check.Checked.*;
import total.compiler.check.Exhaustiveness.NPat;
import total.compiler.check.Symbols.ConstantSymbol;
import total.compiler.check.Symbols.Field;
import total.compiler.check.Symbols.FileSymbol;
import total.compiler.check.Symbols.FunctionSymbol;
import total.compiler.check.Symbols.LocalKind;
import total.compiler.check.Symbols.LocalVar;
import total.compiler.check.Symbols.Member;
import total.compiler.check.Symbols.TypeSymbol;

/**
 * Phase 3: type checks every function body and constant initializer, and enforces the rules that make Total code
 * pure and total: only Total code and built-ins can be called, every local is final and used, every path returns,
 * every switch is exhaustive, and failures are never dropped. Records the call graph for {@link CallGraph}.
 */
public final class Checker {
    private final Program program;
    private final Diagnostics diags;
    private final Checked out;
    final Map<Member, List<CallGraph.Edge>> edges = new LinkedHashMap<>();

    // Per-body state.
    private FileSymbol file;
    private Member owner;
    private Type returnType;
    private final Deque<Map<String, LocalVar>> scopes = new ArrayDeque<>();
    private int lambdaDepth;
    private int restrictedDepth;
    private List<String> declaredNames;

    public Checker(Program program, Diagnostics diags) {
        this.program = program;
        this.diags = diags;
        this.out = new Checked(program);
    }

    public Checked check() {
        for (FileSymbol f : program.files) {
            for (ConstantSymbol c : f.constants.values()) {
                begin(f, c, null);
                expr(c.decl().init(), c.type, false);
                end();
            }
            for (FunctionSymbol fn : f.functions.values()) {
                checkFunction(f, fn);
            }
        }
        new CallGraph(program, diags, edges, out).analyze();
        return out;
    }

    private void begin(FileSymbol f, Member m, Type ret) {
        file = f;
        owner = m;
        returnType = ret;
        scopes.clear();
        scopes.push(new LinkedHashMap<>());
        lambdaDepth = 0;
        restrictedDepth = 0;
        declaredNames = new ArrayList<>();
        edges.computeIfAbsent(m, k -> new ArrayList<>());
    }

    private void end() {
        scopes.clear();
    }

    private Path path() {
        return file.unit().relativePath();
    }

    private void error(Pos pos, String code, String message, String hint) {
        diags.error(path(), pos, code, message, hint);
    }

    private void error(Pos pos, String code, String message) {
        diags.error(path(), pos, code, message);
    }

    // ---- Functions -----------------------------------------------------------------------------------------------

    private void checkFunction(FileSymbol f, FunctionSymbol fn) {
        begin(f, fn, fn.returnType);
        List<Param> params = fn.decl().params();
        for (int i = 0; i < params.size(); i++) {
            Param p = params.get(i);
            if (scopes.peek().containsKey(p.name().name())) {
                continue; // duplicate parameter, already reported
            }
            checkNotShadowingGlobal(p.name());
            declare(p.name(), fn.paramTypes.get(i), LocalKind.PARAM);
        }
        boolean terminates = block(fn.decl().body(), false);
        if (!terminates) {
            error(fn.decl().name().pos(), "T208", "function " + fn.name() + " can reach its end without a return",
                    fn.returnType instanceof Type.ResultT ? "end every path with return or fail"
                            : "end every path with return");
        }
        popScope();
        out.localNames.put(fn, List.copyOf(declaredNames));
        end();
    }

    // ---- Scopes --------------------------------------------------------------------------------------------------

    private LocalVar lookupLocal(String name) {
        for (Map<String, LocalVar> scope : scopes) {
            LocalVar v = scope.get(name);
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    private void checkNotShadowingGlobal(Name name) {
        if (file.constants.containsKey(name.name())) {
            error(name.pos(), "T207", name.name() + " shadows the constant " + name.name(), "choose another name");
        } else if (program.lookup(file, name.name()) != null) {
            error(name.pos(), "T207", name.name() + " shadows the Total type or file " + name.name(),
                    "choose another name");
        } else if (Names.RESERVED.contains(name.name())) {
            error(name.pos(), "T207", name.name() + " shadows a built-in name", "choose another name");
        }
    }

    /** Declares a local, reporting T207 if it shadows anything. Returns the new variable. */
    private LocalVar declare(Name name, Type type, LocalKind kind) {
        LocalVar existing = lookupLocal(name.name());
        if (existing != null) {
            error(name.pos(), "T207", name.name() + " shadows the " + describe(existing.kind()) + " declared at "
                    + existing.pos(), "choose another name; locals are final and cannot be redeclared");
        } else if (kind != LocalKind.PARAM) {
            checkNotShadowingGlobal(name);
        }
        LocalVar v = new LocalVar(name.name(), type, name.pos(), kind);
        scopes.peek().put(name.name(), v);
        declaredNames.add(name.name());
        return v;
    }

    private static String describe(LocalKind kind) {
        return switch (kind) {
            case PARAM -> "parameter";
            case LOCAL -> "local";
            case BINDING -> "pattern variable";
            case LAMBDA_PARAM -> "lambda parameter";
        };
    }

    private void pushScope() {
        scopes.push(new LinkedHashMap<>());
    }

    private void popScope() {
        for (LocalVar v : scopes.pop().values()) {
            if (v.kind() == LocalKind.LOCAL && !v.used()) {
                error(v.pos(), "T219", "local " + v.name() + " is never used",
                        "remove it; with no side effects, an unused value can only be a mistake");
            }
        }
    }

    // ---- Statements ----------------------------------------------------------------------------------------------

    /** Checks a block in a new scope; returns true if it always ends in return or fail. */
    private boolean block(Block b, boolean newScope) {
        if (newScope) {
            pushScope();
        }
        boolean terminated = false;
        boolean reportedUnreachable = false;
        for (Stmt s : b.stmts()) {
            if (terminated && !reportedUnreachable) {
                error(s.pos(), "T225", "unreachable statement", "every path before it already returns or fails");
                reportedUnreachable = true;
            }
            terminated |= statement(s);
        }
        if (newScope) {
            popScope();
        }
        return terminated;
    }

    private boolean statement(Stmt s) {
        return switch (s) {
            case LocalDecl d -> {
                localDecl(d);
                yield false;
            }
            case If i -> ifStatement(i);
            case SwitchStmt sw -> switchStatement(sw);
            case Return r -> {
                returnStatement(r);
                yield true;
            }
            case Fail f -> {
                failStatement(f);
                yield true;
            }
            case Assign a -> {
                LocalVar v = lookupLocal(a.target().name());
                if (v != null) {
                    v.used = true;
                }
                error(a.pos(), "T206", (v != null ? describe(v.kind()) + " " : "") + a.target().name()
                        + " cannot be reassigned", "every local is final; declare a new one: val next = ...;");
                yield false;
            }
            case ExprStmt e -> {
                exprStatement(e);
                yield false;
            }
        };
    }

    private void localDecl(LocalDecl d) {
        Type type;
        if (d.type().isPresent()) {
            type = Resolver.resolveType(program, diags, file, d.type().get());
            expr(d.init(), type, false);
        } else {
            type = expr(d.init(), null, false);
        }
        out.localTypes.put(d, type);
        declare(d.name(), type, LocalKind.LOCAL);
    }

    private boolean ifStatement(If i) {
        boolean all = true;
        for (Branch b : i.branches()) {
            expr(b.condition(), Type.BOOLEAN, false);
            all &= block(b.body(), true);
        }
        if (i.elseBlock().isPresent()) {
            all &= block(i.elseBlock().get(), true);
        } else {
            all = false;
        }
        return all;
    }

    private void returnStatement(Return r) {
        if (r.value().isEmpty()) {
            error(r.pos(), "T202", "return needs a value",
                    returnType instanceof Type.ResultT res && res.ok() == Type.UNIT ? "write 'return Ok();'"
                            : "every function returns a value of type " + returnType);
            return;
        }
        expr(r.value().get(), returnType, false);
    }

    private void failStatement(Fail f) {
        if (!(returnType instanceof Type.ResultT res)) {
            error(f.pos(), "T218", "fail can only be used in a function that returns Result",
                    returnType instanceof Type.OptionT ? "return None instead" : "change the return type to Result");
            expr(f.value(), null, false);
            return;
        }
        Type t = expr(f.value(), res.err(), false, false);
        if (!t.hasError() && !res.err().hasError() && !assignable(t, res.err())) {
            error(f.value().pos(), "T218", "fail expects an error of type " + res.err() + " but found " + t,
                    "the operand of fail must be the function's error type or one its sealed type permits");
        }
    }

    private void exprStatement(ExprStmt s) {
        if (s.expr() instanceof Propagate p) {
            Type operand = expr(p, null, false);
            Type inner = out.types.get(p.operand());
            if (operand.hasError() || inner == null || inner.hasError()) {
                return;
            }
            boolean unitOnly = (inner instanceof Type.ResultT r && r.ok() == Type.UNIT)
                    || (inner instanceof Type.OptionT o && o.elem() == Type.UNIT);
            if (!unitOnly) {
                error(s.pos(), "T215", "the value of this expression is dropped",
                        "bind it to a local: val x = ...?; only Result<Unit, E> and Option<Unit> can stand alone");
            }
            return;
        }
        Type t = expr(s.expr(), null, false);
        if (t.hasError()) {
            return;
        }
        String hint = t instanceof Type.ResultT || t instanceof Type.OptionT
                ? "add ? to propagate a failure, or bind the value to a local"
                : "bind the value to a local or remove the statement; Total code has no side effects";
        error(s.pos(), "T215", "expression statement drops its value", hint);
    }

    // ---- Switch --------------------------------------------------------------------------------------------------

    private boolean switchStatement(SwitchStmt sw) {
        Type subject = switchSubject(sw.subject(), sw);
        List<List<NPat>> rows = new ArrayList<>();
        boolean all = true;
        for (StmtArm arm : sw.arms()) {
            pushScope();
            armLabel(arm.label(), subject, rows);
            all &= block(arm.body(), false);
            popScope();
        }
        finishSwitch(sw.pos(), subject, rows, sw.arms().isEmpty());
        return all && !sw.arms().isEmpty();
    }

    private Type switchExpr(SwitchExpr sw, Type expected, boolean boxed) {
        Type subject = switchSubject(sw.subject(), sw);
        List<List<NPat>> rows = new ArrayList<>();
        Type result = expected;
        restrictedDepth++;
        for (ExprArm arm : sw.arms()) {
            pushScope();
            armLabel(arm.label(), subject, rows);
            Type t = expr(arm.body(), result, boxed);
            if (result == null && !t.hasError()) {
                result = t;
            }
            popScope();
        }
        restrictedDepth--;
        finishSwitch(sw.pos(), subject, rows, sw.arms().isEmpty());
        if (result == null) {
            if (!sw.arms().isEmpty()) {
                error(sw.pos(), "T220", "no type can be inferred for this switch expression",
                        "declare the type of the local it is assigned to");
            }
            return Type.ERROR;
        }
        return result;
    }

    private Type switchSubject(Expr subject, Object node) {
        Type t = expr(subject, null, false);
        out.switchSubjects.put(node, t);
        if (t.hasError()) {
            return t;
        }
        boolean ok = t == Type.INT || t == Type.LONG || t == Type.STRING || t instanceof Type.OptionT
                || t instanceof Type.ResultT || t instanceof Type.Named;
        if (!ok) {
            error(subject.pos(), "T202", "cannot switch on a value of type " + t,
                    t == Type.BOOLEAN ? "use if and else" : "switch on int, long, String, Option, Result or a "
                            + "Total type");
            return Type.ERROR;
        }
        return t;
    }

    /** Checks an arm's patterns, declares their bindings in the current scope and adds rows for exhaustiveness. */
    private void armLabel(CaseLabel label, Type subject, List<List<NPat>> rows) {
        if (label.isDefault()) {
            checkReachable(rows, List.of(Exhaustiveness.WILD), subject, label.pos());
            rows.add(List.of(Exhaustiveness.WILD));
            return;
        }
        boolean multiple = label.patterns().size() > 1;
        for (Pattern p : label.patterns()) {
            if (multiple && !(p instanceof IntPattern || p instanceof StringPattern)) {
                error(p.pos(), "T202", "only constants can share a case",
                        "write a separate case for each pattern that binds or deconstructs");
            }
            List<NPat> alts = pattern(p, subject);
            boolean anyReachable = false;
            for (NPat alt : alts) {
                if (subject.hasError() || Exhaustiveness.useful(rows, List.of(alt), List.of(subject)).isPresent()) {
                    anyReachable = true;
                }
            }
            if (!anyReachable && !alts.isEmpty()) {
                error(p.pos(), "T225", "unreachable case", "earlier cases already match every value it matches");
            }
            for (NPat alt : alts) {
                rows.add(List.of(alt));
            }
        }
    }

    private void checkReachable(List<List<NPat>> rows, List<NPat> q, Type subject, Pos pos) {
        if (!subject.hasError() && Exhaustiveness.useful(rows, q, List.of(subject)).isEmpty()) {
            error(pos, "T225", "unreachable case", "earlier cases already match every value");
        }
    }

    private void finishSwitch(Pos pos, Type subject, List<List<NPat>> rows, boolean empty) {
        if (subject.hasError()) {
            return;
        }
        if (empty) {
            error(pos, "T209", "switch has no cases", "add a case for each value, or a default");
            return;
        }
        Optional<List<NPat>> missing = Exhaustiveness.useful(rows, List.of(Exhaustiveness.WILD), List.of(subject));
        if (missing.isPresent()) {
            String what = Exhaustiveness.render(missing.get().get(0), true);
            boolean constants = subject == Type.INT || subject == Type.LONG || subject == Type.STRING;
            error(pos, "T209", constants ? "switch over " + subject + " needs a default"
                            : "switch is not exhaustive: missing case " + what,
                    constants ? "add 'default -> ...'" : "add a case for " + what + ", or a default");
        }
    }

    /**
     * Checks a pattern against the static type of the value it matches and declares its bindings. Returns the
     * pattern's normalized alternatives (more than one when a type pattern names a sealed sub-interface).
     */
    private List<NPat> pattern(Pattern p, Type t) {
        out.patternTypes.put(p, t);
        switch (p) {
            case IntPattern ip -> {
                Type lit = intLiteralType(ip.literal());
                if (!t.hasError() && !(t == Type.INT || t == Type.LONG)) {
                    error(p.pos(), "T202", "an integer pattern cannot match a value of type " + t);
                } else if (lit == Type.LONG && t == Type.INT) {
                    error(p.pos(), "T202", "a long pattern cannot match an int", "remove the L suffix");
                }
                long v = intValue(ip.literal());
                return List.of(new Exhaustiveness.Lit(ip.literal().negated() ? -v : v));
            }
            case StringPattern sp -> {
                if (!t.hasError() && t != Type.STRING) {
                    error(p.pos(), "T202", "a string pattern cannot match a value of type " + t);
                }
                return List.of(new Exhaustiveness.Lit(sp.value()));
            }
            case BindingPattern bp -> {
                out.bindings.put(p, declare(bp.name(), t, LocalKind.BINDING));
                return List.of(Exhaustiveness.WILD);
            }
            case NamePattern np -> {
                if (np.name().name().equals("None")) {
                    if (!t.hasError() && !(t instanceof Type.OptionT)) {
                        error(p.pos(), "T202", "None cannot match a value of type " + t);
                        return List.of();
                    }
                    return List.of(new Exhaustiveness.Ctor("None", "None", List.of()));
                }
                error(p.pos(), "T201", "unknown pattern " + np.name().name(),
                        "patterns are constants, None, Some(...), Ok(...), Err(...), records, type patterns "
                                + "such as 'ParseError e', or 'val x'");
                return List.of();
            }
            case TypePattern tp -> {
                TypeSymbol sym = program.lookupType(file, tp.type().name());
                Type bound = Type.ERROR;
                List<NPat> alts = List.of();
                if (sym == null) {
                    error(tp.type().pos(), "T201", "unknown type " + tp.type().name() + " in type pattern",
                            "type patterns name a Total record or sealed interface");
                } else if (!t.hasError() && !(t instanceof Type.Named n && sym.isSubtypeOf(n.sym()))) {
                    error(tp.type().pos(), "T202", "type " + sym.simpleName() + " can never match a value of type "
                            + t);
                } else {
                    out.patternSyms.put(p, sym);
                    bound = new Type.Named(sym);
                    alts = typePatternAlternatives(sym, t);
                }
                out.bindings.put(p, declare(tp.binding(), bound, LocalKind.BINDING));
                return alts;
            }
            case RecordPattern rp -> {
                return recordPattern(rp, t);
            }
        }
    }

    private static List<NPat> typePatternAlternatives(TypeSymbol sym, Type t) {
        if (t instanceof Type.Named n && n.sym() == sym) {
            return List.of(Exhaustiveness.WILD);
        }
        List<NPat> alts = new ArrayList<>();
        for (TypeSymbol leaf : sym.leafRecords()) {
            List<NPat> wilds = new ArrayList<>();
            for (int i = 0; i < leaf.components.size(); i++) {
                wilds.add(Exhaustiveness.WILD);
            }
            alts.add(new Exhaustiveness.Ctor(leaf.qualifiedName(), leaf.simpleName(), wilds));
        }
        return alts;
    }

    private List<NPat> recordPattern(RecordPattern rp, Type t) {
        String name = rp.type().name();
        List<Type> argTypes;
        String ctor;
        String display = name;
        switch (name) {
            case "Some" -> {
                if (!t.hasError() && !(t instanceof Type.OptionT)) {
                    error(rp.pos(), "T202", "Some(...) cannot match a value of type " + t);
                }
                argTypes = List.of(t instanceof Type.OptionT o ? o.elem() : Type.ERROR);
                ctor = "Some";
            }
            case "Ok", "Err" -> {
                if (!t.hasError() && !(t instanceof Type.ResultT)) {
                    error(rp.pos(), "T202", name + "(...) cannot match a value of type " + t);
                }
                Type.ResultT r = t instanceof Type.ResultT res ? res : null;
                argTypes = List.of(r == null ? Type.ERROR : name.equals("Ok") ? r.ok() : r.err());
                ctor = name;
            }
            default -> {
                TypeSymbol sym = program.lookupType(file, name);
                if (sym == null || !sym.isRecord()) {
                    error(rp.type().pos(), "T201", sym == null ? "unknown record " + name
                            : name + " is a sealed interface and cannot be deconstructed",
                            sym == null ? "deconstruction patterns name a Total record"
                                    : "use a type pattern: case " + name + " e -> ...");
                    for (Pattern a : rp.args()) {
                        pattern(a, Type.ERROR);
                    }
                    return List.of();
                }
                if (!t.hasError() && !(t instanceof Type.Named n && sym.isSubtypeOf(n.sym()))) {
                    error(rp.type().pos(), "T202", "record " + name + " can never match a value of type " + t);
                }
                out.patternSyms.put(rp, sym);
                argTypes = new ArrayList<>();
                for (Field f : sym.components) {
                    argTypes.add(f.type());
                }
                ctor = sym.qualifiedName();
                display = sym.simpleName();
            }
        }
        if (rp.args().size() != argTypes.size()) {
            error(rp.pos(), "T202", name + " has " + argTypes.size() + " component"
                    + (argTypes.size() == 1 ? "" : "s") + " but the pattern has " + rp.args().size(),
                    "write one pattern per component, using 'val x' for the ones you need");
            for (Pattern a : rp.args()) {
                pattern(a, Type.ERROR);
            }
            return List.of();
        }
        List<List<NPat>> argAlts = new ArrayList<>();
        for (int i = 0; i < rp.args().size(); i++) {
            argAlts.add(pattern(rp.args().get(i), argTypes.get(i)));
        }
        List<NPat> result = new ArrayList<>();
        product(argAlts, 0, new ArrayList<>(), ctor, display, result);
        return result;
    }

    private static void product(List<List<NPat>> alts, int i, List<NPat> current, String ctor, String display,
            List<NPat> out) {
        if (i == alts.size()) {
            out.add(new Exhaustiveness.Ctor(ctor, display, new ArrayList<>(current)));
            return;
        }
        for (NPat p : alts.get(i)) {
            current.add(p);
            product(alts, i + 1, current, ctor, display, out);
            current.remove(current.size() - 1);
        }
    }

    // ---- Expressions ---------------------------------------------------------------------------------------------

    /**
     * Checks {@code e}, inferring from {@code expected} when given, and reports T202 if the result does not fit.
     * {@code boxed} marks positions where the generated Java boxes the value (type arguments, lambda results).
     */
    private Type expr(Expr e, Type expected, boolean boxed) {
        return expr(e, expected, boxed, true);
    }

    private Type expr(Expr e, Type expected, boolean boxed, boolean report) {
        Type t = synth(e, expected, boxed);
        out.types.put(e, t);
        if (expected != null && report) {
            conform(e, t, expected, boxed);
        } else if (expected != null && assignable(t, expected) && isWidening(t, expected) && boxed) {
            out.boxedWidening.put(e, expected);
        }
        return t;
    }

    private void conform(Expr e, Type actual, Type expected, boolean boxed) {
        if (actual.hasError() || expected.hasError() || actual.equals(expected)) {
            return;
        }
        if (isWidening(actual, expected)) {
            if (boxed) {
                out.boxedWidening.put(e, expected);
            }
            return;
        }
        if (assignable(actual, expected)) {
            return;
        }
        error(e.pos(), "T202", "expected " + expected + " but found " + actual, mismatchHint(actual, expected));
    }

    private static String mismatchHint(Type actual, Type expected) {
        if (expected instanceof Type.OptionT o && assignable(actual, o.elem())) {
            return "wrap the value: Some(x)";
        }
        if (expected instanceof Type.ResultT r && assignable(actual, r.ok())) {
            return "wrap the value: Ok(x)";
        }
        if (actual instanceof Type.OptionT o && assignable(o.elem(), expected)) {
            return "unwrap it with ? or switch with Some(val x) and None";
        }
        if (actual instanceof Type.ResultT r && assignable(r.ok(), expected)) {
            return "unwrap it with ? or switch with Ok(val x) and Err(val e)";
        }
        if (actual == Type.DOUBLE && expected.isIntegral()) {
            return "doubles do not convert implicitly; use round(x), floor(x) or ceil(x)";
        }
        if (actual == Type.LONG && expected == Type.INT) {
            return "long does not narrow implicitly; use toInt(x), which returns Option<int>";
        }
        if (!actual.args().isEmpty() && actual.getClass() == expected.getClass()) {
            return "generic types are invariant; convert explicitly, for example list.map(x -> x)";
        }
        return null;
    }

    static boolean isWidening(Type from, Type to) {
        return (from == Type.INT && (to == Type.LONG || to == Type.DOUBLE)) || (from == Type.LONG && to == Type.DOUBLE);
    }

    /** True if a value of type {@code from} can be used where {@code to} is expected. */
    static boolean assignable(Type from, Type to) {
        if (from.hasError() || to.hasError() || from.equals(to) || isWidening(from, to)) {
            return true;
        }
        return from instanceof Type.Named f && to instanceof Type.Named t && f.sym().isSubtypeOf(t.sym());
    }

    private Type synth(Expr e, Type expected, boolean boxed) {
        return switch (e) {
            case IntLit l -> intLiteralType(l);
            case DoubleLit d -> doubleLiteral(d);
            case StringLit s -> Type.STRING;
            case BoolLit b -> Type.BOOLEAN;
            case NullLit n -> {
                error(n.pos(), "T216", "null is not a value in Total", expected instanceof Type.OptionT
                        ? "write None" : "use Option<T> and None for absent values");
                yield Type.ERROR;
            }
            case NameRef n -> name(n, expected);
            case Call c -> call(c, expected, boxed);
            case MethodCall m -> methodCall(m, expected, boxed);
            case FieldAccess f -> fieldAccess(f);
            case Propagate p -> propagate(p, expected);
            case Unary u -> unary(u);
            case Binary b -> binary(b);
            case Lambda l -> {
                error(l.pos(), "T214", "a lambda can only be an argument to a built-in operation",
                        "user functions cannot take or return functions in v0.2");
                yield Type.ERROR;
            }
            case SwitchExpr s -> switchExpr(s, expected, boxed);
        };
    }

    private Type intLiteralType(IntLit l) {
        if (l.leadingZero()) {
            return l.isLong() ? Type.LONG : Type.INT;
        }
        BigInteger max;
        if (l.radix() == 10) {
            max = BigInteger.ONE.shiftLeft(l.isLong() ? 63 : 31);
            if (!l.negated()) {
                max = max.subtract(BigInteger.ONE);
            }
        } else {
            max = BigInteger.ONE.shiftLeft(l.isLong() ? 64 : 32).subtract(BigInteger.ONE);
        }
        if (l.magnitude().compareTo(max) > 0) {
            error(l.pos(), "T202", "integer literal " + l.text() + " does not fit in " + (l.isLong() ? "long" : "int"),
                    l.isLong() ? "the largest long is 9223372036854775807L" : "add L for a long literal");
            return Type.ERROR;
        }
        return l.isLong() ? Type.LONG : Type.INT;
    }

    /** The value of an integer literal, before any unary minus, interpreting hex and binary as two's complement. */
    static long intValue(IntLit l) {
        if (l.radix() == 10) {
            return l.magnitude().longValue();
        }
        return l.isLong() ? l.magnitude().longValue() : (long) l.magnitude().intValue();
    }

    private Type doubleLiteral(DoubleLit d) {
        String text = d.text().replace("_", "");
        double v = Double.parseDouble(text);
        if (Double.isInfinite(v)) {
            error(d.pos(), "T202", "floating-point literal " + d.text() + " is too large for double");
            return Type.ERROR;
        }
        if (v == 0 && text.matches(".*[1-9].*e.*|.*[1-9].*E.*")) {
            error(d.pos(), "T202", "floating-point literal " + d.text() + " is too small for double");
            return Type.ERROR;
        }
        return Type.DOUBLE;
    }

    private Type name(NameRef n, Type expected) {
        LocalVar v = lookupLocal(n.name());
        if (v != null) {
            v.used = true;
            out.refs.put(n, new LocalRef(v));
            return v.type();
        }
        ConstantSymbol c = file.constants.get(n.name());
        if (c != null) {
            useMember(c, n.pos());
            out.refs.put(n, new ConstantRef(c));
            return c.type;
        }
        if (n.name().equals("None")) {
            out.refs.put(n, new WrapperRef("None"));
            if (expected instanceof Type.OptionT) {
                return expected;
            }
            if (expected == null) {
                error(n.pos(), "T220", "the type of None cannot be inferred here",
                        "write the type: Option<int> x = None;");
            } else if (!expected.hasError()) {
                error(n.pos(), "T202", "expected " + expected + " but found None", "None is an Option");
            }
            return Type.ERROR;
        }
        if (file.functions.containsKey(n.name())) {
            error(n.pos(), "T214", "function " + n.name() + " cannot be used as a value",
                    "write a lambda, as in x -> " + n.name() + "(x)");
            return Type.ERROR;
        }
        if (program.lookup(file, n.name()) != null) {
            error(n.pos(), "T201", n.name() + " is a type or file, not a value",
                    "construct a record by calling it: " + n.name() + "(...)");
            return Type.ERROR;
        }
        String suggestion = Names.suggest(n.name(), visibleValueNames());
        error(n.pos(), "T201", "unknown name " + n.name(), suggestion != null ? "did you mean " + suggestion + "?"
                : n.name().equals("null") ? "use None" : null);
        return Type.ERROR;
    }

    private List<String> visibleValueNames() {
        List<String> names = new ArrayList<>(file.constants.keySet());
        for (Map<String, LocalVar> scope : scopes) {
            names.addAll(scope.keySet());
        }
        return names;
    }

    private void useMember(Member target, Pos pos) {
        edges.get(owner).add(new CallGraph.Edge(target, pos, file));
    }

    // ---- Calls ---------------------------------------------------------------------------------------------------

    private Type call(Call c, Type expected, boolean boxed) {
        String name = c.name().name();
        switch (name) {
            case "Some" -> {
                out.refs.put(c, new WrapperRef("Some"));
                if (!arity(c, 1)) {
                    return Type.ERROR;
                }
                if (expected instanceof Type.OptionT o) {
                    expr(c.args().get(0), o.elem(), true);
                    return expected;
                }
                Type t = expr(c.args().get(0), null, true);
                return t.hasError() ? Type.ERROR : new Type.OptionT(t);
            }
            case "Ok" -> {
                out.refs.put(c, new WrapperRef("Ok"));
                if (c.args().size() > 1) {
                    arity(c, 1);
                    return Type.ERROR;
                }
                Type okType = c.args().isEmpty() ? Type.UNIT : null;
                if (expected instanceof Type.ResultT r) {
                    if (c.args().isEmpty()) {
                        if (r.ok() != Type.UNIT && !r.ok().hasError()) {
                            error(c.pos(), "T202", "Ok() is shorthand for Ok(Unit.VALUE) but " + r.ok()
                                    + " is expected", "pass the value: Ok(x)");
                        }
                    } else {
                        expr(c.args().get(0), r.ok(), true);
                    }
                    return expected;
                }
                if (!c.args().isEmpty()) {
                    okType = expr(c.args().get(0), null, true);
                }
                if (expected == null) {
                    error(c.pos(), "T220", "the error type of Ok(...) cannot be inferred here",
                            "write the type: Result<" + okType + ", MyError> r = Ok(...);");
                } else if (!expected.hasError()) {
                    error(c.pos(), "T202", "expected " + expected + " but found Ok(...)", "Ok(...) is a Result");
                }
                return Type.ERROR;
            }
            case "Err" -> {
                out.refs.put(c, new WrapperRef("Err"));
                if (!arity(c, 1)) {
                    return Type.ERROR;
                }
                if (expected instanceof Type.ResultT r) {
                    expr(c.args().get(0), r.err(), true);
                    return expected;
                }
                expr(c.args().get(0), null, true);
                if (expected == null) {
                    error(c.pos(), "T220", "the value type of Err(...) cannot be inferred here",
                            "write the type: Result<long, MyError> r = Err(...);");
                } else if (!expected.hasError()) {
                    error(c.pos(), "T202", "expected " + expected + " but found Err(...)", "Err(...) is a Result");
                }
                return Type.ERROR;
            }
            default -> {
                // handled below
            }
        }
        FunctionSymbol fn = file.functions.get(name);
        if (fn != null) {
            return functionCall(c, fn, c.args());
        }
        TypeSymbol type = program.lookupType(file, name);
        if (type != null) {
            if (!type.isRecord()) {
                error(c.name().pos(), "T201", type.simpleName() + " is a sealed interface and cannot be constructed",
                        "construct one of the records it permits");
                checkArgsLoosely(c.args());
                return Type.ERROR;
            }
            out.refs.put(c, new ConstructorRef(type));
            if (c.args().size() != type.components.size()) {
                error(c.pos(), "T202", "record " + name + " has " + type.components.size() + " component"
                        + (type.components.size() == 1 ? "" : "s") + " but " + c.args().size() + " argument"
                        + (c.args().size() == 1 ? " was" : "s were") + " given", signature(type));
                checkArgsLoosely(c.args());
                return new Type.Named(type);
            }
            for (int i = 0; i < c.args().size(); i++) {
                expr(c.args().get(i), type.components.get(i).type(), false);
            }
            return new Type.Named(type);
        }
        if (Names.BUILTIN_FUNCTIONS.contains(name)) {
            return freeFunction(c);
        }
        checkArgsLoosely(c.args());
        String suggestion = Names.suggest(name, allCallableNames());
        error(c.name().pos(), "T203", name + " is not a Total function, a built-in or a record",
                suggestion != null ? "did you mean " + suggestion + "?"
                        : "only Total functions, records and built-ins can be called");
        return Type.ERROR;
    }

    private List<String> allCallableNames() {
        List<String> names = new ArrayList<>(file.functions.keySet());
        names.addAll(Names.BUILTIN_FUNCTIONS);
        for (Map.Entry<String, Object> e : program.packages.get(file.packageName()).entrySet()) {
            if (e.getValue() instanceof TypeSymbol t && t.isRecord()) {
                names.add(e.getKey());
            }
        }
        return names;
    }

    private static String signature(TypeSymbol record) {
        StringBuilder s = new StringBuilder(record.simpleName()).append('(');
        for (int i = 0; i < record.components.size(); i++) {
            Field f = record.components.get(i);
            s.append(i == 0 ? "" : ", ").append(f.type()).append(' ').append(f.name());
        }
        return s.append(')').toString();
    }

    private boolean arity(Call c, int n) {
        if (c.args().size() != n) {
            error(c.pos(), "T202", c.name().name() + " takes " + n + " argument" + (n == 1 ? "" : "s") + " but "
                    + c.args().size() + " were given");
            checkArgsLoosely(c.args());
            return false;
        }
        return true;
    }

    /** Checks arguments without an expected type, to report errors inside them after an arity mistake. */
    private void checkArgsLoosely(List<Expr> args) {
        for (Expr a : args) {
            if (!(a instanceof Lambda)) {
                expr(a, null, false);
            }
        }
    }

    private Type functionCall(Expr call, FunctionSymbol fn, List<Expr> args) {
        out.refs.put(call, new FunctionRef(fn));
        useMember(fn, call.pos());
        if (args.size() != fn.paramTypes.size()) {
            StringBuilder sig = new StringBuilder(fn.name()).append('(');
            for (int i = 0; i < fn.paramTypes.size(); i++) {
                sig.append(i == 0 ? "" : ", ").append(fn.paramTypes.get(i)).append(' ')
                        .append(fn.decl().params().get(i).name().name());
            }
            error(call.pos(), "T202", fn.name() + " takes " + fn.paramTypes.size() + " argument"
                    + (fn.paramTypes.size() == 1 ? "" : "s") + " but " + args.size() + " were given",
                    sig.append(')').toString());
            checkArgsLoosely(args);
            return fn.returnType;
        }
        for (int i = 0; i < args.size(); i++) {
            expr(args.get(i), fn.paramTypes.get(i), false);
        }
        return fn.returnType;
    }

    private Type freeFunction(Call c) {
        String name = c.name().name();
        int arity = switch (name) {
            case "divide", "remainder", "min", "max" -> 2;
            default -> 1;
        };
        if (!arity(c, arity)) {
            return Type.ERROR;
        }
        List<Type> argTypes = new ArrayList<>();
        for (Expr a : c.args()) {
            argTypes.add(expr(a, null, false));
        }
        out.refs.put(c, new FreeFunctionRef(name, argTypes));
        for (Type t : argTypes) {
            if (t.hasError()) {
                return Type.ERROR;
            }
        }
        Type a = argTypes.get(0);
        switch (name) {
            case "parseInt", "parseLong" -> {
                requireArg(c, 0, a, Type.STRING);
                return new Type.OptionT(name.equals("parseInt") ? Type.INT : Type.LONG);
            }
            case "abs" -> {
                return requireNumeric(c, 0, a) ? a : Type.ERROR;
            }
            case "floor", "ceil", "round" -> {
                if (!requireNumeric(c, 0, a)) {
                    return Type.ERROR;
                }
                return name.equals("round") ? Type.LONG : Type.DOUBLE;
            }
            case "toDouble" -> {
                return requireNumeric(c, 0, a) ? Type.DOUBLE : Type.ERROR;
            }
            case "toInt" -> {
                if (!a.isIntegral()) {
                    error(c.args().get(0).pos(), "T202", "toInt expects a long but found " + a,
                            a == Type.DOUBLE ? "use round(x), then toInt" : null);
                    return Type.ERROR;
                }
                return new Type.OptionT(Type.INT);
            }
            default -> {
                Type b = argTypes.get(1);
                boolean integral = name.equals("divide") || name.equals("remainder");
                for (int i = 0; i < 2; i++) {
                    Type t = argTypes.get(i);
                    if (integral ? !t.isIntegral() : !t.isNumeric()) {
                        error(c.args().get(i).pos(), "T202", name + " expects " + (integral ? "int or long"
                                : "numbers") + " but found " + t, integral && t == Type.DOUBLE
                                        ? "double division never fails; use /" : null);
                        return Type.ERROR;
                    }
                }
                Type promoted = promote(a, b);
                return integral ? new Type.OptionT(promoted) : promoted;
            }
        }
    }

    private void requireArg(Call c, int i, Type actual, Type expected) {
        if (!assignable(actual, expected)) {
            error(c.args().get(i).pos(), "T202", c.name().name() + " expects " + expected + " but found " + actual);
        }
    }

    private boolean requireNumeric(Call c, int i, Type actual) {
        if (!actual.isNumeric()) {
            error(c.args().get(i).pos(), "T202", c.name().name() + " expects a number but found " + actual);
            return false;
        }
        return true;
    }

    private static Type promote(Type a, Type b) {
        if (a == Type.DOUBLE || b == Type.DOUBLE) {
            return Type.DOUBLE;
        }
        if (a == Type.LONG || b == Type.LONG) {
            return Type.LONG;
        }
        return Type.INT;
    }

    private Type methodCall(MethodCall m, Type expected, boolean boxed) {
        if (m.receiver() instanceof NameRef q && lookupLocal(q.name()) == null
                && !file.constants.containsKey(q.name())) {
            return qualifiedCall(m, q, expected);
        }
        Type receiver = expr(m.receiver(), null, false);
        if (receiver.hasError()) {
            checkArgsLoosely(m.args());
            return Type.ERROR;
        }
        String method = m.name().name();
        if (receiver instanceof Type.Named n) {
            TypeSymbol sym = n.sym();
            Field f = sym.isRecord() ? sym.component(method) : null;
            if (f != null) {
                out.refs.put(m, new AccessorRef(sym, f));
                if (!m.args().isEmpty()) {
                    error(m.pos(), "T202", "accessor " + method + "() takes no arguments");
                    checkArgsLoosely(m.args());
                }
                return f.type();
            }
            checkArgsLoosely(m.args());
            Builtins.Replacement r = Builtins.javaMethod("", method);
            String accessors = sym.components.stream().map(c -> c.name() + "()").reduce((a, b) -> a + ", " + b)
                    .orElse("none");
            error(m.name().pos(), r != null ? r.code() : "T203", (sym.isRecord() ? "record " : "sealed interface ")
                    + sym.simpleName() + " has no method " + method, r != null ? r.hint() : sym.isRecord()
                            ? "records have only accessors: " + accessors
                            : "switch over it to reach the records it permits");
            return Type.ERROR;
        }
        String kind = Builtins.kindOf(receiver);
        Builtin b = kind == null ? null : Builtins.method(kind, method);
        if (b == null) {
            checkArgsLoosely(m.args());
            Builtins.Replacement r = Builtins.javaMethod(kind == null ? "" : kind, method);
            String suggestion = kind == null ? null : Names.suggest(method, Builtins.methodNames(kind));
            error(m.name().pos(), r != null ? r.code() : "T203", receiver + " has no method " + method,
                    r != null ? r.hint() : suggestion != null ? "did you mean " + suggestion + "?"
                            : receiver.isPrimitive() ? "primitives have no methods" : null);
            return Type.ERROR;
        }
        return builtinCall(m, b, receiver, m.args(), expected);
    }

    private Type qualifiedCall(MethodCall m, NameRef q, Type expected) {
        String qualifier = q.name();
        String method = m.name().name();
        FileSymbol target = program.lookupFile(file, qualifier);
        if (target == null && qualifier.equals(file.className())) {
            target = file;
        }
        if (target != null) {
            FunctionSymbol fn = target.functions.get(method);
            if (fn == null) {
                checkArgsLoosely(m.args());
                String s = Names.suggest(method, target.functions.keySet());
                error(m.name().pos(), "T201", qualifier + " has no function " + method,
                        s != null ? "did you mean " + s + "?" : null);
                return Type.ERROR;
            }
            if (fn.isPrivate() && target != file) {
                checkArgsLoosely(m.args());
                error(m.name().pos(), "T201", "function " + qualifier + "." + method + " is private",
                        "remove 'private' from it in " + target.unit().relativePath());
                return Type.ERROR;
            }
            return functionCall(m, fn, m.args());
        }
        TypeSymbol type = program.lookupType(file, qualifier);
        if (type != null) {
            checkArgsLoosely(m.args());
            error(m.name().pos(), "T203", "Total types have no static methods",
                    type.isRecord() ? "construct a record by calling it: " + qualifier + "(...)" : null);
            return Type.ERROR;
        }
        if (qualifier.equals("Map") && method.equals("of")) {
            return mapOf(m, expected);
        }
        Builtin b = Builtins.staticFunction(qualifier, method);
        if (b != null) {
            if (qualifier.equals("Bytes") && method.equals("of")) {
                return bytesOf(m, b);
            }
            return builtinCall(m, b, null, m.args(), expected);
        }
        checkArgsLoosely(m.args());
        Builtins.Replacement r = Builtins.javaStatic(qualifier, method);
        if (r != null) {
            error(m.pos(), r.code(), "Java method " + qualifier + "." + method + " cannot be called from Total",
                    r.hint());
            return Type.ERROR;
        }
        if (Builtins.isStaticQualifier(qualifier)) {
            error(m.name().pos(), "T203", qualifier + " has no function " + method,
                    "available: " + String.join(", ", Builtins.staticNames(qualifier)));
            return Type.ERROR;
        }
        String s = Names.suggest(qualifier, visibleValueNames());
        error(q.pos(), "T201", "unknown name " + qualifier, s != null ? "did you mean " + s + "?"
                : "functions in other Total files are called as FileName.function(...)");
        return Type.ERROR;
    }

    private Type mapOf(MethodCall m, Type expected) {
        List<Expr> args = m.args();
        if (args.size() % 2 != 0) {
            error(m.pos(), "T202", "Map.of takes keys and values in pairs: Map.of(k1, v1, k2, v2)");
            checkArgsLoosely(args);
            return Type.ERROR;
        }
        Type key = null;
        Type value = null;
        if (expected instanceof Type.MapT mt) {
            key = mt.key();
            value = mt.value();
        }
        if (args.isEmpty()) {
            if (key == null) {
                error(m.pos(), "T220", "the type of an empty Map.of() cannot be inferred here",
                        "write the type: Map<String, int> m = Map.of();");
                return Type.ERROR;
            }
            out.refs.put(m, new MapOfRef(key, value));
            return expected;
        }
        for (int i = 0; i < args.size(); i += 2) {
            Type k = expr(args.get(i), key, true);
            Type v = expr(args.get(i + 1), value, true);
            if (key == null) {
                key = k;
            }
            if (value == null) {
                value = v;
            }
        }
        if (key.hasError() || value.hasError()) {
            return Type.ERROR;
        }
        out.refs.put(m, new MapOfRef(key, value));
        return new Type.MapT(key, value);
    }

    private Type bytesOf(MethodCall m, Builtin b) {
        out.refs.put(m, new BuiltinRef(b, Map.of()));
        for (Expr a : m.args()) {
            expr(a, Type.INT, false);
            boolean ok = a instanceof IntLit l && !l.isLong() && intValue(l) >= 0 && intValue(l) <= 255;
            if (!ok) {
                error(a.pos(), "T202", "Bytes.of takes constant arguments from 0 to 255",
                        "for computed values use Bytes.fromList(list), which returns Option<Bytes>");
            }
        }
        return Type.BYTES;
    }

    /** Checks a call to a table built-in by unifying its signature with the receiver, arguments and context. */
    private Type builtinCall(Expr call, Builtin b, Type receiver, List<Expr> args, Type expected) {
        Map<String, Type> bind = new HashMap<>();
        if (receiver != null) {
            unify(b.receiver(), receiver, bind);
        }
        int expectedCount = b.params().size();
        if (b.varargs() ? false : args.size() != expectedCount) {
            error(call.pos(), "T202", b.display() + " takes " + expectedCount + " argument"
                    + (expectedCount == 1 ? "" : "s") + " but " + args.size() + " were given");
            checkArgsLoosely(args);
            return Type.ERROR;
        }
        if (expected != null && !expected.hasError()) {
            Map<String, Type> trial = new HashMap<>(bind);
            if (unify(b.result(), expected, trial)) {
                for (Map.Entry<String, Type> e : trial.entrySet()) {
                    bind.putIfAbsent(e.getKey(), e.getValue());
                }
            }
        }
        boolean failed = false;
        // Ordinary arguments first, so that lambda parameter types are known.
        for (int i = 0; i < args.size(); i++) {
            Builtins.Param p = b.params().get(Math.min(i, b.params().size() - 1));
            if (!(p instanceof ValueParam vp)) {
                continue;
            }
            Expr arg = args.get(i);
            if (arg instanceof Lambda l) {
                error(l.pos(), "T202", b.display() + " does not take a lambda here");
                failed = true;
                continue;
            }
            Type pattern = vp.type();
            Type wanted = subst(pattern, bind);
            if (wanted != null) {
                expr(arg, wanted, pattern instanceof Type.Var);
            } else {
                Type t = expr(arg, null, pattern instanceof Type.Var);
                if (t.hasError() || !unify(pattern, t, bind)) {
                    if (!t.hasError()) {
                        error(arg.pos(), "T202", b.display() + " expects " + pattern + " but found " + t);
                    }
                    failed = true;
                }
            }
        }
        if (args.isEmpty() && b.varargs() && subst(b.result(), bind) == null) {
            error(call.pos(), "T220", "the element type of an empty " + b.display() + "() cannot be inferred here",
                    "write the type: " + (b.owner().equals("Set") ? "Set<int> s = Set.of();"
                            : "List<int> xs = List.of();"));
            out.refs.put(call, new BuiltinRef(b, bind));
            return Type.ERROR;
        }
        for (int i = 0; i < args.size(); i++) {
            Builtins.Param p = b.params().get(Math.min(i, b.params().size() - 1));
            if (!(p instanceof LambdaParam lp)) {
                continue;
            }
            Expr arg = args.get(i);
            if (!(arg instanceof Lambda l)) {
                error(arg.pos(), "T214", b.display() + " expects a lambda here, such as x -> ...",
                        "functions are not values; write a lambda that calls it");
                if (!(arg instanceof NameRef)) {
                    expr(arg, null, false);
                }
                failed = true;
                continue;
            }
            if (failed) {
                continue;
            }
            List<Type> paramTypes = new ArrayList<>();
            for (Type pt : lp.params()) {
                Type t = subst(pt, bind);
                if (t == null) {
                    error(l.pos(), "T220", "the parameter types of this lambda cannot be inferred",
                            "write the type of the initial value, as in reduce(0L, ...)");
                    failed = true;
                    break;
                }
                paramTypes.add(t);
            }
            if (failed) {
                continue;
            }
            Type wanted = subst(lp.result(), bind);
            Type bodyType = lambda(l, paramTypes, wanted);
            if (wanted == null && !bodyType.hasError()) {
                if (!unify(lp.result(), bodyType, bind)) {
                    error(l.body().pos(), "T202", "the lambda passed to " + b.display() + " must return "
                            + lp.result() + " but returns " + bodyType);
                    failed = true;
                }
            } else if (bodyType.hasError()) {
                failed = true;
            }
        }
        out.refs.put(call, new BuiltinRef(b, bind));
        if (failed) {
            return Type.ERROR;
        }
        if (b.name().equals("sortedBy")) {
            Type key = bind.get("K");
            if (key != null && !(key == Type.INT || key == Type.LONG || key == Type.DOUBLE || key == Type.STRING)) {
                error(args.get(0).pos(), "T202", "sortedBy keys must be int, long, double or String, not " + key,
                        "sort by one field, or by a String built from several");
                return Type.ERROR;
            }
        }
        Type result = subst(b.result(), bind);
        if (result == null) {
            error(call.pos(), "T220", "the type of " + b.display() + "(...) cannot be inferred here",
                    "declare the type of the local it is assigned to");
            return Type.ERROR;
        }
        return result;
    }

    /** Checks a lambda body with the given parameter types. */
    private Type lambda(Lambda l, List<Type> paramTypes, Type expectedResult) {
        if (l.params().size() != paramTypes.size()) {
            error(l.pos(), "T202", "this lambda takes " + l.params().size() + " parameter"
                    + (l.params().size() == 1 ? "" : "s") + " but " + paramTypes.size() + " are expected",
                    paramTypes.size() == 2 ? "write (acc, x) -> ..." : "write x -> ...");
            return Type.ERROR;
        }
        out.lambdaParams.put(l, paramTypes);
        out.types.put(l, Type.ERROR);
        pushScope();
        for (int i = 0; i < paramTypes.size(); i++) {
            declare(l.params().get(i), paramTypes.get(i), LocalKind.LAMBDA_PARAM);
        }
        lambdaDepth++;
        Type t = expr(l.body(), expectedResult, true);
        lambdaDepth--;
        popScope();
        return t;
    }

    /** Unifies a signature pattern with an actual type, binding type variables. Invariant, like Java generics. */
    private static boolean unify(Type pattern, Type actual, Map<String, Type> bind) {
        if (pattern instanceof Type.Var v) {
            Type bound = bind.get(v.name());
            if (bound == null) {
                bind.put(v.name(), actual);
                return true;
            }
            return bound.equals(actual) || actual.hasError() || bound.hasError();
        }
        if (actual.hasError()) {
            return true;
        }
        if (pattern.getClass() != actual.getClass()) {
            return false;
        }
        if (pattern instanceof Type.Prim || pattern instanceof Type.Simple) {
            return pattern == actual;
        }
        List<Type> ps = pattern.args();
        List<Type> as = actual.args();
        for (int i = 0; i < ps.size(); i++) {
            if (!unify(ps.get(i), as.get(i), bind)) {
                return false;
            }
        }
        return true;
    }

    /** Substitutes bound type variables; returns null if any variable is unbound. */
    static Type subst(Type pattern, Map<String, Type> bind) {
        return switch (pattern) {
            case Type.Var v -> bind.get(v.name());
            case Type.OptionT o -> wrap(subst(o.elem(), bind), Type.OptionT::new);
            case Type.ListT l -> wrap(subst(l.elem(), bind), Type.ListT::new);
            case Type.SetT s -> wrap(subst(s.elem(), bind), Type.SetT::new);
            case Type.ResultT r -> both(subst(r.ok(), bind), subst(r.err(), bind), Type.ResultT::new);
            case Type.MapT m -> both(subst(m.key(), bind), subst(m.value(), bind), Type.MapT::new);
            case Type.PairT p -> both(subst(p.first(), bind), subst(p.second(), bind), Type.PairT::new);
            default -> pattern;
        };
    }

    private static Type wrap(Type t, java.util.function.Function<Type, Type> f) {
        return t == null ? null : f.apply(t);
    }

    private static Type both(Type a, Type b, java.util.function.BiFunction<Type, Type, Type> f) {
        return a == null || b == null ? null : f.apply(a, b);
    }

    private Type fieldAccess(FieldAccess f) {
        if (f.receiver() instanceof NameRef q && lookupLocal(q.name()) == null
                && !file.constants.containsKey(q.name())) {
            FileSymbol target = program.lookupFile(file, q.name());
            if (target == null && q.name().equals(file.className())) {
                target = file;
            }
            if (target != null) {
                ConstantSymbol c = target.constants.get(f.name().name());
                if (c == null) {
                    error(f.name().pos(), "T201", q.name() + " has no constant " + f.name().name(),
                            target.functions.containsKey(f.name().name()) ? "call the function: " + q.name() + "."
                                    + f.name().name() + "(...)" : null);
                    return Type.ERROR;
                }
                if (c.isPrivate() && target != file) {
                    error(f.name().pos(), "T201", "constant " + q.name() + "." + f.name().name() + " is private");
                    return Type.ERROR;
                }
                useMember(c, f.pos());
                out.refs.put(f, new ConstantRef(c));
                return c.type;
            }
            Builtins.Replacement r = Builtins.javaStatic(q.name(), f.name().name());
            if (r != null || Builtins.isStaticQualifier(q.name())) {
                error(f.pos(), "T203", "Java field " + q.name() + "." + f.name().name() + " cannot be used in Total",
                        q.name().equals("Integer") || q.name().equals("Long")
                                ? "write the number as a literal, or declare a constant"
                                : r != null ? r.hint() : null);
                return Type.ERROR;
            }
            error(q.pos(), "T201", "unknown name " + q.name());
            return Type.ERROR;
        }
        Type receiver = expr(f.receiver(), null, false);
        if (receiver.hasError()) {
            return Type.ERROR;
        }
        if (receiver instanceof Type.Named n && n.sym().component(f.name().name()) != null) {
            error(f.name().pos(), "T201", "record components are read with accessor calls",
                    "write " + f.name().name() + "() with parentheses");
            return Type.ERROR;
        }
        error(f.name().pos(), "T201", receiver + " has no field " + f.name().name());
        return Type.ERROR;
    }

    // ---- Propagation ---------------------------------------------------------------------------------------------

    private Type propagate(Propagate p, Type expected) {
        if (p.spaceBefore()) {
            error(p.pos(), "T212", "space before ?", "write ? directly after its operand, as in parse(x)?");
        }
        boolean allowed = true;
        if (lambdaDepth > 0) {
            error(p.pos(), "T211", "? cannot be used inside a lambda",
                    "it would return from the lambda, not the function; compute the value before the call");
            allowed = false;
        } else if (returnType == null) {
            error(p.pos(), "T211", "? cannot be used in a constant initializer",
                    "constants cannot fail; compute the value in a function that returns Result");
            allowed = false;
        } else if (restrictedDepth > 0) {
            error(p.pos(), "T223", "? cannot be used inside a switch expression arm or on the right of && or ||",
                    "it would always run; bind the value to a local first and use the local here");
            allowed = false;
        }
        Type operand = expr(p.operand(), null, false);
        if (operand.hasError()) {
            return Type.ERROR;
        }
        Type value;
        if (operand instanceof Type.OptionT o) {
            value = o.elem();
        } else if (operand instanceof Type.ResultT r) {
            value = r.ok();
        } else {
            error(p.pos(), "T202", "? needs an Option or a Result but found " + operand);
            return Type.ERROR;
        }
        if (!allowed || returnType.hasError()) {
            return value;
        }
        if (returnType instanceof Type.OptionT) {
            if (operand instanceof Type.ResultT) {
                error(p.pos(), "T210", "? on a Result in a function that returns " + returnType,
                        "switch over the Result, or change the return type to Result");
            }
        } else if (returnType instanceof Type.ResultT ret) {
            if (operand instanceof Type.OptionT) {
                error(p.pos(), "T210", "? on an Option in a function that returns " + returnType,
                        "convert absence into an error first: opt.orErr(" + ret.err() + "(...))?");
            } else if (operand instanceof Type.ResultT r && !assignable(r.err(), ret.err())) {
                error(p.pos(), "T210", "? would return an error of type " + r.err() + " from a function whose "
                        + "error type is " + ret.err(), "convert it with mapErr(e -> ...)"
                                + (r.err() instanceof Type.Named ? ", or make " + ret.err()
                                        + " a sealed interface that permits " + r.err() : ""));
            }
        } else {
            error(p.pos(), "T210", "? can only be used in a function that returns Option or Result",
                    "this function returns " + returnType + "; switch over the value instead");
        }
        return value;
    }

    // ---- Operators -----------------------------------------------------------------------------------------------

    private Type unary(Unary u) {
        Type t = expr(u.operand(), null, false);
        if (t.hasError()) {
            return Type.ERROR;
        }
        if (u.op().equals("!")) {
            if (t != Type.BOOLEAN) {
                error(u.pos(), "T202", "! needs a boolean but found " + t);
                return Type.ERROR;
            }
            return Type.BOOLEAN;
        }
        if (!t.isNumeric()) {
            error(u.pos(), "T202", "unary - needs a number but found " + t);
            return Type.ERROR;
        }
        return t;
    }

    private Type binary(Binary b) {
        String op = b.op();
        if (op.equals("&&") || op.equals("||")) {
            expr(b.left(), Type.BOOLEAN, false);
            restrictedDepth++;
            expr(b.right(), Type.BOOLEAN, false);
            restrictedDepth--;
            return Type.BOOLEAN;
        }
        Type l;
        Type r;
        boolean equality = op.equals("==") || op.equals("!=");
        if (equality && needsExpectedType(b.left()) && !needsExpectedType(b.right())) {
            r = expr(b.right(), null, false);
            l = expr(b.left(), r.hasError() ? null : r, false);
        } else if (equality && needsExpectedType(b.right())) {
            l = expr(b.left(), null, false);
            r = expr(b.right(), l.hasError() ? null : l, false);
        } else {
            l = expr(b.left(), null, false);
            r = expr(b.right(), null, false);
        }
        if (l.hasError() || r.hasError()) {
            return op.equals("==") || op.equals("!=") || isRelational(op) ? Type.BOOLEAN : Type.ERROR;
        }
        switch (op) {
            case "+" -> {
                if (l == Type.STRING || r == Type.STRING) {
                    for (Type t : List.of(l, r)) {
                        if (t != Type.STRING && !t.isPrimitive()) {
                            error(t == l ? b.left().pos() : b.right().pos(), "T217", "string + cannot take a value of type "
                                    + t, "only Strings and primitives can be concatenated; no toString() is "
                                            + "ever called");
                            return Type.ERROR;
                        }
                    }
                    return Type.STRING;
                }
                return numeric(b, l, r);
            }
            case "-", "*" -> {
                return numeric(b, l, r);
            }
            case "/", "%" -> {
                Type t = numeric(b, l, r);
                if (t.isIntegral()) {
                    Long divisor = constantValue(b.right(), 0);
                    if (divisor == null || divisor == 0) {
                        error(b.opPos(), "T213", "integer " + op + " needs a nonzero constant divisor",
                                "use " + (op.equals("/") ? "divide" : "remainder") + "(a, b), which returns Option");
                    }
                }
                return t;
            }
            case "==", "!=" -> {
                boolean ok = (l.isNumeric() && r.isNumeric()) || assignable(l, r) || assignable(r, l);
                if (!ok) {
                    error(b.opPos(), "T202", "cannot compare " + l + " with " + r);
                }
                return Type.BOOLEAN;
            }
            default -> {
                if (!l.isNumeric() || !r.isNumeric()) {
                    error(b.opPos(), "T202", op + " needs numbers but found " + l + " and " + r,
                            l == Type.STRING ? "strings cannot be ordered in v0.2" : null);
                }
                return Type.BOOLEAN;
            }
        }
    }

    /** Expressions that take their type from the context: None, Ok, Err and empty collections. */
    private static boolean needsExpectedType(Expr e) {
        return switch (e) {
            case NameRef n -> n.name().equals("None");
            case Call c -> c.name().name().equals("Ok") || c.name().name().equals("Err");
            case MethodCall m -> m.args().isEmpty() && m.name().name().equals("of")
                    && m.receiver() instanceof NameRef q
                    && (q.name().equals("List") || q.name().equals("Set") || q.name().equals("Map"));
            default -> false;
        };
    }

    private static boolean isRelational(String op) {
        return op.equals("<") || op.equals(">") || op.equals("<=") || op.equals(">=");
    }

    private Type numeric(Binary b, Type l, Type r) {
        if (!l.isNumeric() || !r.isNumeric()) {
            error(b.opPos(), "T202", b.op() + " needs numbers but found " + l + " and " + r);
            return Type.ERROR;
        }
        return promote(l, r);
    }

    /** The value of a constant integer expression (a literal, its negation, or a constant naming one), or null. */
    private Long constantValue(Expr e, int depth) {
        if (depth > 8) {
            return null;
        }
        return switch (e) {
            case IntLit l -> intValue(l);
            case Unary u when u.op().equals("-") -> {
                Long v = constantValue(u.operand(), depth + 1);
                yield v == null ? null : -v;
            }
            case NameRef n -> out.refs.get(n) instanceof ConstantRef c ? constantValue(c.constant().decl().init(),
                    depth + 1) : null;
            case FieldAccess f -> out.refs.get(f) instanceof ConstantRef c
                    ? constantValue(c.constant().decl().init(), depth + 1) : null;
            default -> null;
        };
    }
}
