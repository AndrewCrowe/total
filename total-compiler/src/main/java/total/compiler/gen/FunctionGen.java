package total.compiler.gen;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import total.compiler.ast.Ast;
import total.compiler.ast.Ast.*;
import total.compiler.check.Builtins.Builtin;
import total.compiler.check.Checked;
import total.compiler.check.Checked.*;
import total.compiler.check.Symbols.ConstantSymbol;
import total.compiler.check.Symbols.Field;
import total.compiler.check.Symbols.FileSymbol;
import total.compiler.check.Symbols.FunctionSymbol;
import total.compiler.check.Symbols.LocalKind;
import total.compiler.check.Symbols.LocalVar;
import total.compiler.check.Symbols.TypeSymbol;
import total.compiler.check.Type;

/**
 * Generates the Java body of one function, or one constant initializer.
 *
 * <p>{@code ?} operands are hoisted into temporaries named after what they hold, followed by an explicit early
 * return. Switches over patterns become {@code instanceof} chains, because pattern {@code switch} needs Java 21 and
 * the generated code targets Java 17; switches over {@code int} and {@code String} stay Java switches.
 */
final class FunctionGen {
    private static final String STEP = "    ";
    private static final Pattern SIMPLE = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*\\(\\))*");

    private final Checked checked;
    private final FileSymbol file;
    private final JavaTypes types;
    private final FunctionSymbol fn;
    private final Set<String> taken;
    private final Map<LocalVar, String> exprFor = new IdentityHashMap<>();
    private final StringBuilder out = new StringBuilder();
    private String indent = "        ";

    FunctionGen(Checked checked, FileSymbol file, JavaTypes types, FunctionSymbol fn, Set<String> taken) {
        this.checked = checked;
        this.file = file;
        this.types = types;
        this.fn = fn;
        this.taken = taken;
    }

    /**
     * A Java expression and its precedence: 15 primary, 14 unary and cast, ..., 3 conditional, 1 lambda.
     * {@code boxed} is set when a Total primitive is held as {@code Integer}, {@code Long}, ... in Java, as lambda
     * parameters and generic results are; {@code ==} on two boxed values would compare references.
     */
    private record J(String code, int prec, boolean boxed) {
        J(String code, int prec) {
            this(code, prec, false);
        }
    }

    /**
     * Where an expression is generated.
     *
     * @param pre statements to emit before the current statement, or null where hoisting is impossible
     * @param conditional true inside a lambda, conditional or short-circuit operand, where a subexpression may
     *     not be evaluated, so it must not be hoisted
     * @param targetTyped true where Java infers generic type arguments from the context (an initializer, a
     *     return, an argument with a concrete parameter type); elsewhere {@code Optional.empty()} and friends get
     *     explicit type arguments
     */
    private record Ctx(List<String> pre, boolean conditional, boolean targetTyped) {
        Ctx typed(boolean t) {
            return new Ctx(pre, conditional, t);
        }

        Ctx inner() {
            return new Ctx(null, true, false);
        }
    }

    // ---- Entry points --------------------------------------------------------------------------------------------

    String body(Block b) {
        for (Stmt s : b.stmts()) {
            statement(s);
        }
        return out.toString();
    }

    String constantInit(Expr e, Type type) {
        return expr(e, new Ctx(null, false, true)).code();
    }

    // ---- Output --------------------------------------------------------------------------------------------------

    private void line(String s) {
        out.append(indent).append(s.replace("\n", "\n" + indent)).append('\n');
    }

    private void flush(List<String> pre) {
        for (String s : pre) {
            line(s);
        }
    }

    private void indented(Runnable r) {
        String saved = indent;
        indent = indent + STEP;
        r.run();
        indent = saved;
    }

    private String fresh(String base) {
        String name = base;
        for (int i = 2; taken.contains(name); i++) {
            name = base + i;
        }
        taken.add(name);
        return name;
    }

    private String sourceComment(Pos pos) {
        return "// " + file.className() + ".tl:" + pos.line();
    }

    // ---- Statements ----------------------------------------------------------------------------------------------

    private void block(Block b) {
        indented(() -> {
            for (Stmt s : b.stmts()) {
                statement(s);
            }
        });
    }

    private void statement(Stmt s) {
        line(sourceComment(s.pos()));
        switch (s) {
            case LocalDecl d -> localDecl(d);
            case Return r -> {
                Expr value = r.value().orElseThrow();
                if (value instanceof SwitchExpr sw && needsLowering(sw)) {
                    lowerSwitch(sw, arm -> "return " + arm + ";");
                } else {
                    List<String> pre = new ArrayList<>();
                    String code = expr(value, new Ctx(pre, false, true)).code();
                    flush(pre);
                    line("return " + code + ";");
                }
            }
            case Fail f -> {
                List<String> pre = new ArrayList<>();
                String code = expr(f.value(), new Ctx(pre, false, true)).code();
                flush(pre);
                line("return " + types.runtime("Result") + ".err(" + code + ");");
            }
            case ExprStmt e -> {
                List<String> pre = new ArrayList<>();
                expr(e.expr(), new Ctx(pre, false, true));
                flush(pre);
            }
            case If i -> ifStatement(i);
            case SwitchStmt sw -> switchStatement(sw);
            case Assign a -> throw new IllegalStateException("assignment reached the generator");
        }
    }

    private void localDecl(LocalDecl d) {
        String name = d.name().name();
        String javaType = types.java(checked.localTypes.get(d), false);
        if (d.init() instanceof SwitchExpr sw && needsLowering(sw)) {
            line(javaType + " " + name + ";");
            lowerSwitch(sw, arm -> name + " = " + arm + ";");
            return;
        }
        List<String> pre = new ArrayList<>();
        Ctx ctx = new Ctx(pre, false, true);
        String code = d.init() instanceof Propagate p ? withWidening(p, propagate(p, ctx, name)).code()
                : expr(d.init(), ctx).code();
        flush(pre);
        line(javaType + " " + name + " = " + code + ";");
    }

    private void ifStatement(If i) {
        List<String> pre = new ArrayList<>();
        String cond = expr(i.branches().get(0).condition(), new Ctx(pre, false, true)).code();
        flush(pre);
        line("if (" + cond + ") {");
        block(i.branches().get(0).body());
        elseChain(i, 1);
    }

    private void elseChain(If i, int k) {
        if (k == i.branches().size()) {
            if (i.elseBlock().isPresent()) {
                line("} else {");
                block(i.elseBlock().get());
            }
            line("}");
            return;
        }
        Branch b = i.branches().get(k);
        List<String> pre = new ArrayList<>();
        String cond = expr(b.condition(), new Ctx(pre, false, true)).code();
        if (pre.isEmpty()) {
            line("} else if (" + cond + ") {");
            block(b.body());
            elseChain(i, k + 1);
            return;
        }
        line("} else {");
        indented(() -> {
            line(sourceComment(b.condition().pos()));
            flush(pre);
            line("if (" + cond + ") {");
            block(b.body());
            elseChain(i, k + 1);
        });
        line("}");
    }

    // ---- Switch --------------------------------------------------------------------------------------------------

    private static boolean isNative(Type subject) {
        return subject == Type.INT || subject == Type.STRING;
    }

    private boolean needsLowering(SwitchExpr sw) {
        return !isNative(checked.switchSubjects.get(sw));
    }

    /** The subject as a Java expression that is safe to repeat: a name or accessor chain, hoisting if needed. */
    private String subject(Expr subject, Type type, Ctx ctx, boolean repeated) {
        J j = expr(subject, ctx.typed(true));
        if (!repeated || SIMPLE.matcher(j.code()).matches()) {
            return j.code();
        }
        if (ctx.pre() != null && !ctx.conditional()) {
            String suffix = type instanceof Type.OptionT ? "Opt" : type instanceof Type.ResultT ? "Result" : "";
            String temp = fresh(baseName(subject) + suffix);
            ctx.pre().add(types.java(type, false) + " " + temp + " = " + j.code() + ";");
            return temp;
        }
        return paren(j, 15);
    }

    private void switchStatement(SwitchStmt sw) {
        Type type = checked.switchSubjects.get(sw);
        List<String> pre = new ArrayList<>();
        boolean hasBindings = sw.arms().stream().anyMatch(a -> bindsSubject(a.label()));
        String subj = subject(sw.subject(), type, new Ctx(pre, false, true), !isNative(type) || hasBindings);
        flush(pre);
        if (isNative(type)) {
            line("switch (" + subj + ") {");
            indented(() -> {
                for (StmtArm arm : sw.arms()) {
                    bindNative(arm.label(), subj);
                    line(nativeLabel(arm.label()) + " -> {");
                    block(arm.body());
                    line("}");
                }
            });
            line("}");
            return;
        }
        List<StmtArm> arms = sw.arms();
        for (int i = 0; i < arms.size(); i++) {
            StmtArm arm = arms.get(i);
            int index = i;
            armHeader(arm.label(), subj, type, i, arms.size(), () -> block(arm.body()));
            if (index == arms.size() - 1) {
                line("}");
            }
        }
    }

    /**
     * Emits the {@code if}/{@code else if}/{@code else} header for arm {@code i}, the arm's bindings, and its body.
     * The last arm needs no test: the checker proved the switch exhaustive, so it matches every remaining value.
     */
    private void armHeader(CaseLabel label, String subj, Type type, int i, int count, Runnable body) {
        boolean last = i == count - 1;
        PCode pc = patternCode(label, subj, type, last, true);
        if (count == 1) {
            line("{");
        } else if (last) {
            line("} else {");
        } else {
            line((i == 0 ? "if (" : "} else if (") + String.join(" && ", pc.conds()) + ") {");
        }
        indented(() -> declareBindings(pc));
        body.run();
    }

    private void lowerSwitch(SwitchExpr sw, Function<String, String> armStatement) {
        Type type = checked.switchSubjects.get(sw);
        List<String> pre = new ArrayList<>();
        String subj = subject(sw.subject(), type, new Ctx(pre, false, true), true);
        flush(pre);
        List<ExprArm> arms = sw.arms();
        for (int i = 0; i < arms.size(); i++) {
            ExprArm arm = arms.get(i);
            armHeader(arm.label(), subj, type, i, arms.size(), () -> indented(() -> {
                String code = expr(arm.body(), new Ctx(null, true, true)).code();
                line(armStatement.apply(code));
            }));
        }
        line("}");
    }

    private J switchExpr(SwitchExpr sw, Ctx ctx) {
        Type type = checked.switchSubjects.get(sw);
        boolean hasBindings = sw.arms().stream().anyMatch(a -> bindsSubject(a.label()));
        String subj = subject(sw.subject(), type, ctx, !isNative(type) || hasBindings);
        Ctx armCtx = new Ctx(null, true, ctx.targetTyped());
        if (isNative(type)) {
            StringBuilder s = new StringBuilder("switch (" + subj + ") {");
            for (ExprArm arm : sw.arms()) {
                bindNative(arm.label(), subj);
                String body = expr(arm.body(), armCtx).code().replace("\n", "\n" + STEP);
                s.append('\n').append(STEP).append(nativeLabel(arm.label())).append(" -> ").append(body).append(';');
            }
            return new J(s.append("\n}").toString(), 3);
        }
        StringBuilder s = new StringBuilder();
        List<ExprArm> arms = sw.arms();
        for (int i = 0; i < arms.size(); i++) {
            ExprArm arm = arms.get(i);
            boolean last = i == arms.size() - 1;
            PCode pc = patternCode(arm.label(), subj, type, last, false);
            for (Bound b : pc.binds()) {
                exprFor.put(b.var(), b.declared() ? b.var().name() : b.expr());
            }
            J body = expr(arm.body(), armCtx);
            if (last) {
                s.append(paren(body, 3));
            } else {
                s.append(String.join(" && ", pc.conds())).append(" ? ").append(paren(body, 4)).append(" : ");
            }
        }
        return new J(s.toString(), arms.size() == 1 ? 15 : 3);
    }

    private boolean bindsSubject(CaseLabel label) {
        return label.patterns().stream().anyMatch(p -> p instanceof BindingPattern);
    }

    /** In a Java switch, {@code val x} acts as {@code default} with {@code x} naming the subject. */
    private void bindNative(CaseLabel label, String subj) {
        for (Ast.Pattern p : label.patterns()) {
            if (p instanceof BindingPattern) {
                exprFor.put(checked.bindings.get(p), subj);
            }
        }
    }

    private String nativeLabel(CaseLabel label) {
        if (label.isDefault() || bindsSubject(label)) {
            return "default";
        }
        List<String> values = new ArrayList<>();
        for (Ast.Pattern p : label.patterns()) {
            values.add(constant(p));
        }
        return "case " + String.join(", ", values);
    }

    private static String constant(Ast.Pattern p) {
        return switch (p) {
            case IntPattern ip -> (ip.literal().negated() ? "-" : "") + ip.literal().text();
            case StringPattern sp -> JavaTypes.stringLiteral(sp.value());
            default -> throw new IllegalStateException("not a constant pattern");
        };
    }

    // ---- Patterns ------------------------------------------------------------------------------------------------

    /**
     * A binding a pattern introduces: {@code declared} when an {@code instanceof} already declares it under its
     * Total name, otherwise it is read through {@code expr}.
     */
    private record Bound(LocalVar var, String javaType, String expr, boolean declared) {}

    /**
     * How a pattern reaches the values it binds. {@code TEST} checks with {@code instanceof}; the last arm of an
     * exhaustive switch needs no test, so it casts, either by declaring a local ({@code DECLARE}, in statements)
     * or inline ({@code INLINE}, in conditional expressions).
     */
    private enum Mode { TEST, DECLARE, INLINE }

    /** Conditions, bindings, and the cast locals ({@code Rect rect = (Rect) s;}) that bindings may read. */
    private record PCode(List<String> conds, List<Bound> binds, List<String[]> decls) {
        PCode() {
            this(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        }
    }

    private PCode patternCode(CaseLabel label, String subj, Type type, boolean last, boolean statement) {
        return patternCode(label, subj, type, !last ? Mode.TEST : statement ? Mode.DECLARE : Mode.INLINE);
    }

    private PCode patternCode(CaseLabel label, String subj, Type type, Mode mode) {
        PCode pc = new PCode();
        if (label.isDefault()) {
            return pc;
        }
        if (label.patterns().size() > 1) {
            List<String> alternatives = new ArrayList<>();
            for (Ast.Pattern p : label.patterns()) {
                PCode one = new PCode();
                pattern(p, subj, type, Mode.TEST, one);
                alternatives.add(String.join(" && ", one.conds()));
            }
            pc.conds().add("(" + String.join(" || ", alternatives) + ")");
            return pc;
        }
        pattern(label.patterns().get(0), subj, type, mode, pc);
        return pc;
    }

    private void pattern(Ast.Pattern p, String subj, Type type, Mode mode, PCode pc) {
        switch (p) {
            case IntPattern ip -> pc.conds().add(subj + " == " + constant(p));
            case StringPattern sp -> pc.conds().add(subj + ".equals(" + constant(p) + ")");
            case BindingPattern bp -> pc.binds().add(new Bound(checked.bindings.get(p), types.java(type, false),
                    subj, false));
            case NamePattern np -> {
                if (mode == Mode.TEST) {
                    pc.conds().add(subj + ".isEmpty()");
                }
            }
            case TypePattern tp -> {
                TypeSymbol sym = checked.patternSyms.get(p);
                LocalVar var = checked.bindings.get(p);
                String javaType = types.use(sym.qualifiedName());
                if (type instanceof Type.Named n && n.sym() == sym) {
                    pc.binds().add(new Bound(var, javaType, subj, false));
                } else if (mode != Mode.TEST) {
                    pc.binds().add(new Bound(var, javaType, "(" + javaType + ") " + subj, false));
                } else {
                    pc.conds().add(subj + " instanceof " + javaType + " " + tp.binding().name());
                    pc.binds().add(new Bound(var, javaType, tp.binding().name(), true));
                }
            }
            case RecordPattern rp -> recordPattern(rp, subj, type, mode, pc);
        }
    }

    private void recordPattern(RecordPattern rp, String subj, Type type, Mode mode, PCode pc) {
        String name = rp.type().name();
        switch (name) {
            case "Some" -> {
                if (mode == Mode.TEST) {
                    pc.conds().add(subj + ".isPresent()");
                }
                pattern(rp.args().get(0), subj + ".orElseThrow()", ((Type.OptionT) type).elem(), mode, pc);
            }
            case "Ok", "Err" -> {
                Type.ResultT r = (Type.ResultT) type;
                boolean ok = name.equals("Ok");
                String javaType = types.runtime("Result") + "." + name + types.witness(r.ok(), r.err());
                String accessor = ok ? ".value()" : ".error()";
                String inner = narrowed(subj, javaType, ok ? "ok" : "err", mode, pc) + accessor;
                pattern(rp.args().get(0), inner, ok ? r.ok() : r.err(), mode, pc);
            }
            default -> {
                TypeSymbol sym = checked.patternSyms.get(rp);
                String javaType = types.use(sym.qualifiedName());
                String base = type instanceof Type.Named n && n.sym() == sym ? subj
                        : narrowed(subj, javaType, Character.toLowerCase(name.charAt(0)) + name.substring(1), mode, pc);
                for (int i = 0; i < rp.args().size(); i++) {
                    Field f = sym.components.get(i);
                    pattern(rp.args().get(i), base + "." + f.name() + "()", f.type(), mode, pc);
                }
            }
        }
    }

    /** {@code subj} as a value of {@code javaType}: tested with instanceof, cast into a local, or cast inline. */
    private String narrowed(String subj, String javaType, String nameBase, Mode mode, PCode pc) {
        return switch (mode) {
            case TEST -> {
                String v = fresh(nameBase);
                pc.conds().add(subj + " instanceof " + javaType + " " + v);
                yield v;
            }
            case DECLARE -> {
                String v = fresh(nameBase);
                pc.decls().add(new String[] {v, javaType + " " + v + " = (" + javaType + ") " + subj + ";"});
                yield v;
            }
            case INLINE -> "((" + javaType + ") " + subj + ")";
        };
    }

    private void declareBindings(PCode pc) {
        List<String> lines = new ArrayList<>();
        for (Bound b : pc.binds()) {
            if (!b.declared() && b.var().used()) {
                lines.add(b.javaType() + " " + b.var().name() + " = " + b.expr() + ";");
            }
            exprFor.remove(b.var());
        }
        // Cast locals, only where a later line reads them.
        List<String> needed = new ArrayList<>();
        for (int i = pc.decls().size() - 1; i >= 0; i--) {
            String[] d = pc.decls().get(i);
            Pattern use = Pattern.compile("\\b" + Pattern.quote(d[0]) + "\\b");
            boolean read = lines.stream().anyMatch(l -> use.matcher(l).find())
                    || needed.stream().anyMatch(l -> use.matcher(l).find());
            if (read) {
                needed.add(0, d[1]);
            }
        }
        for (String l : needed) {
            line(l);
        }
        for (String l : lines) {
            line(l);
        }
    }

    // ---- Expressions ---------------------------------------------------------------------------------------------

    private static String paren(J j, int minPrec) {
        return j.prec() >= minPrec ? j.code() : "(" + j.code() + ")";
    }

    private J expr(Expr e, Ctx ctx) {
        return withWidening(e, exprInner(e, ctx));
    }

    private J withWidening(Expr e, J j) {
        Type target = checked.boxedWidening.get(e);
        if (target == null) {
            return j;
        }
        IntLit lit = e instanceof IntLit l ? l
                : e instanceof Unary u && u.op().equals("-") && u.operand() instanceof IntLit l ? l : null;
        if (lit != null && lit.radix() == 10) {
            String sign = e instanceof Unary ? "-" : "";
            return new J(sign + lit.text() + (target == Type.LONG ? "L" : ".0"), e instanceof Unary ? 14 : 15);
        }
        return new J("(" + types.java(target, false) + ") " + paren(j, 14), 14);
    }

    private J exprInner(Expr e, Ctx ctx) {
        return switch (e) {
            case IntLit l -> new J(l.text(), 15);
            case DoubleLit d -> new J(d.text(), 15);
            case StringLit s -> new J(JavaTypes.stringLiteral(s.value()), 15);
            case BoolLit b -> new J(Boolean.toString(b.value()), 15);
            case NullLit n -> throw new IllegalStateException("null reached the generator");
            case NameRef n -> name(n, ctx);
            case Call c -> call(c, ctx);
            case MethodCall m -> methodCall(m, ctx);
            case FieldAccess f -> new J(constantName(((ConstantRef) checked.refs.get(f)).constant()), 15);
            case Propagate p -> propagate(p, ctx, null);
            case Unary u -> {
                J operand = expr(u.operand(), ctx.typed(false));
                String code = paren(operand, 14);
                if (u.op().equals("-") && code.startsWith("-")) {
                    code = "(" + code + ")";
                }
                yield new J(u.op() + code, 14);
            }
            case Binary b -> binary(b, ctx);
            case Lambda l -> lambda(l);
            case SwitchExpr s -> switchExpr(s, ctx);
        };
    }

    private J name(NameRef n, Ctx ctx) {
        Ref ref = checked.refs.get(n);
        return switch (ref) {
            case LocalRef l -> {
                boolean substituted = exprFor.containsKey(l.local());
                boolean boxed = l.local().type().isPrimitive()
                        && (substituted || l.local().kind() == LocalKind.LAMBDA_PARAM);
                yield new J(exprFor.getOrDefault(l.local(), l.local().name()),
                        substituted && !SIMPLE.matcher(exprFor.get(l.local())).matches() ? 14 : 15, boxed);
            }
            case ConstantRef c -> new J(constantName(c.constant()), 15);
            case WrapperRef w -> {
                Type.OptionT t = (Type.OptionT) checked.types.get(n);
                String opt = types.use("java.util.Optional");
                yield new J(ctx.targetTyped() ? opt + ".empty()" : opt + "." + types.witness(t.elem()) + "empty()", 15);
            }
            default -> throw new IllegalStateException("unexpected reference " + ref);
        };
    }

    private String constantName(ConstantSymbol c) {
        return c.file() == file ? c.name() : types.use(c.file().qualifiedName()) + "." + c.name();
    }

    private String args(List<Expr> args, Ctx ctx) {
        List<String> codes = new ArrayList<>();
        for (Expr a : args) {
            codes.add(a instanceof Lambda l ? lambda(l).code() : expr(a, ctx).code());
        }
        return String.join(", ", codes);
    }

    private J call(Call c, Ctx ctx) {
        Ref ref = checked.refs.get(c);
        Type type = checked.types.get(c);
        switch (ref) {
            case WrapperRef w -> {
                String inner = args(c.args(), ctx);
                if (w.name().equals("Some")) {
                    return new J(types.use("java.util.Optional") + ".of(" + inner + ")", 15);
                }
                Type.ResultT r = (Type.ResultT) type;
                String result = types.runtime("Result");
                String method = w.name().equals("Ok") ? "ok" : "err";
                String witness = "";
                if (!ctx.targetTyped()) {
                    witness = c.args().isEmpty() ? types.witness(r.err()) : types.witness(r.ok(), r.err());
                }
                return new J(result + "." + witness + method + "(" + inner + ")", 15);
            }
            case FunctionRef f -> {
                return new J(functionName(f.function()) + "(" + args(c.args(), ctx.typed(true)) + ")", 15);
            }
            case ConstructorRef k -> {
                return new J("new " + types.use(k.type().qualifiedName()) + "(" + args(c.args(), ctx.typed(true))
                        + ")", 15);
            }
            case FreeFunctionRef f -> {
                return freeFunction(f, c.args(), ctx);
            }
            default -> throw new IllegalStateException("unexpected call reference " + ref);
        }
    }

    private String functionName(FunctionSymbol target) {
        return target.file() == file ? target.name() : types.use(target.file().qualifiedName()) + "." + target.name();
    }

    private J freeFunction(FreeFunctionRef f, List<Expr> args, Ctx ctx) {
        Ctx argCtx = ctx.typed(true);
        String a = expr(args.get(0), argCtx).code();
        return switch (f.name()) {
            case "abs", "min", "max", "floor", "ceil" -> new J("Math." + f.name() + "(" + args(args, argCtx) + ")", 15);
            case "round" -> new J("Math.round(" + (f.argTypes().get(0) == Type.DOUBLE ? a
                    : "(double) " + paren(expr(args.get(0), argCtx), 14)) + ")", 15);
            case "toDouble" -> new J("(double) " + paren(expr(args.get(0), argCtx), 14), 14);
            case "toInt", "divide", "remainder", "parseInt", "parseLong" ->
                    new J(types.runtime("Numbers") + "." + f.name() + "(" + args(args, argCtx) + ")", 15);
            default -> throw new IllegalStateException("unknown free function " + f.name());
        };
    }

    private static final String[] RUNTIME_CLASSES = {"Lists", "Sets", "Maps", "Strings", "Options", "Bytes"};

    private J methodCall(MethodCall m, Ctx ctx) {
        Ref ref = checked.refs.get(m);
        switch (ref) {
            case FunctionRef f -> {
                return new J(functionName(f.function()) + "(" + args(m.args(), ctx.typed(true)) + ")", 15);
            }
            case AccessorRef a -> {
                return new J(paren(expr(m.receiver(), ctx.typed(false)), 15) + "." + a.field().name() + "()", 15);
            }
            case MapOfRef mo -> {
                String maps = types.runtime("Maps");
                if (m.args().isEmpty()) {
                    String witness = ctx.targetTyped() ? "" : types.witness(mo.keyType(), mo.valueType());
                    return new J(maps + "." + witness + "of()", 15);
                }
                String map = types.use("java.util.Map");
                List<String> entries = new ArrayList<>();
                Ctx argCtx = ctx.typed(false);
                for (int i = 0; i < m.args().size(); i += 2) {
                    entries.add(map + ".entry(" + expr(m.args().get(i), argCtx).code() + ", "
                            + expr(m.args().get(i + 1), argCtx).code() + ")");
                }
                return new J(maps + ".ofEntries(" + String.join(", ", entries) + ")", 15);
            }
            case BuiltinRef b -> {
                return builtin(m, b, ctx);
            }
            default -> throw new IllegalStateException("unexpected method reference " + ref);
        }
    }

    private J builtin(MethodCall m, BuiltinRef ref, Ctx ctx) {
        Builtin b = ref.builtin();
        String template = b.java();
        for (String cls : RUNTIME_CLASSES) {
            if (template.contains(cls + ".")) {
                types.runtime(cls);
            }
        }
        if (template.contains("Locale.")) {
            types.use("java.util.Locale");
        }
        if (b.isStatic() && b.varargs() && m.args().isEmpty() && !ctx.targetTyped()) {
            Type elem = checked.types.get(m).args().get(0);
            template = template.replace(".of(", "." + types.witness(elem) + "of(");
        }
        Ctx argCtx = ctx.typed(false);
        String result = template;
        if (!b.isStatic()) {
            J recv = expr(m.receiver(), ctx.typed(false));
            result = result.replace("$r.", paren(recv, 15) + ".").replace("$r", recv.code());
        }
        if (result.contains("$*")) {
            result = result.replace("$*", args(m.args(), argCtx));
        }
        for (int i = m.args().size() - 1; i >= 0; i--) {
            Expr a = m.args().get(i);
            String code = a instanceof Lambda l ? lambda(l).code() : expr(a, argCtx).code();
            result = result.replace("$" + i, code);
        }
        return new J(result, 15, b.result() instanceof Type.Var && checked.types.get(m).isPrimitive());
    }

    private J lambda(Lambda l) {
        String params = l.params().size() == 1 ? l.params().get(0).name()
                : "(" + String.join(", ", l.params().stream().map(Name::name).toList()) + ")";
        J body = expr(l.body(), new Ctx(null, true, false));
        return new J(params + " -> " + body.code(), 1);
    }

    private J binary(Binary b, Ctx ctx) {
        Ctx operandCtx = ctx.typed(false);
        boolean shortCircuit = b.op().equals("&&") || b.op().equals("||");
        J left = expr(b.left(), operandCtx);
        J right = expr(b.right(), shortCircuit ? new Ctx(null, true, false) : operandCtx);
        Type lt = checked.types.get(b.left());
        Type rt = checked.types.get(b.right());
        if ((b.op().equals("==") || b.op().equals("!=")) && !(lt.isPrimitive() && rt.isPrimitive())) {
            String eq = paren(left, 15) + ".equals(" + right.code() + ")";
            return b.op().equals("==") ? new J(eq, 15) : new J("!" + eq, 14);
        }
        if ((b.op().equals("==") || b.op().equals("!=")) && left.boxed() && right.boxed()) {
            // Unbox one side so Java compares values, not references.
            left = new J("(" + types.java(lt, false) + ") " + paren(left, 14), 14);
        }
        int prec = switch (b.op()) {
            case "*", "/", "%" -> 13;
            case "+", "-" -> 12;
            case "<", ">", "<=", ">=" -> 10;
            case "==", "!=" -> 9;
            case "&&" -> 5;
            default -> 4;
        };
        return new J(paren(left, prec) + " " + b.op() + " " + paren(right, prec + 1), prec);
    }

    // ---- Propagation ---------------------------------------------------------------------------------------------

    private static String baseName(Expr e) {
        return switch (e) {
            case Call c -> c.name().name();
            case MethodCall m -> m.name().name();
            case NameRef n -> n.name();
            default -> "value";
        };
    }

    /**
     * Hoists the operand of {@code ?} into a temporary, followed by an early return of its failure, and returns
     * the unwrapped value. {@code nameHint} names the temporary after the local it initializes, as in
     * {@code sigOpt} for {@code val sig = input.slice(0, 8)?;}.
     */
    private J propagate(Propagate p, Ctx ctx, String nameHint) {
        J operand = expr(p.operand(), ctx.typed(true));
        Type type = checked.types.get(p.operand());
        String base = nameHint != null ? nameHint : baseName(p.operand());
        String javaType = types.java(type, false);
        if (type instanceof Type.OptionT) {
            String temp = fresh(base + "Opt");
            ctx.pre().add(javaType + " " + temp + " = " + operand.code() + ";");
            ctx.pre().add("if (" + temp + ".isEmpty()) {");
            ctx.pre().add(STEP + "return " + types.use("java.util.Optional") + ".empty();");
            ctx.pre().add("}");
            return new J(temp + ".orElseThrow()", 15, true);
        }
        Type.ResultT r = (Type.ResultT) type;
        String temp = fresh(base + "Result");
        String err = fresh(base + "Err");
        String result = types.runtime("Result");
        ctx.pre().add(javaType + " " + temp + " = " + operand.code() + ";");
        ctx.pre().add("if (" + temp + " instanceof " + result + ".Err" + types.witness(r.ok(), r.err()) + " " + err
                + ") {");
        ctx.pre().add(STEP + "return " + result + ".err(" + err + ".error());");
        ctx.pre().add("}");
        return new J(temp + ".orElseThrow()", 15, true);
    }
}
