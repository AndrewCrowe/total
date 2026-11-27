package total.compiler.parser;

import java.math.BigInteger;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.TerminalNode;
import total.compiler.Diagnostics;
import total.compiler.ast.Ast.*;
import total.compiler.parser.TotalParser.*;

/** Converts an ANTLR parse tree into the hand-written AST. Reports literal errors (T001, T221). */
final class AstBuilder {
    private static final int DOC_CHANNEL = 2;

    private final Path path;
    private final Path relativePath;
    private final CommonTokenStream tokens;
    private final Diagnostics diags;

    AstBuilder(Path path, Path relativePath, CommonTokenStream tokens, Diagnostics diags) {
        this.path = path;
        this.relativePath = relativePath;
        this.tokens = tokens;
        this.diags = diags;
    }

    CompilationUnit build(CompilationUnitContext ctx) {
        String fileName = path.getFileName().toString();
        String className = fileName.endsWith(".tl") ? fileName.substring(0, fileName.length() - 3) : fileName;
        Name pkg = qualifiedName(ctx.packageDecl().qualifiedName());
        List<Name> imports = new ArrayList<>();
        for (ImportDeclContext i : ctx.importDecl()) {
            imports.add(qualifiedName(i.qualifiedName()));
        }
        List<RecordDecl> records = new ArrayList<>();
        List<SealedDecl> sealeds = new ArrayList<>();
        List<ConstantDecl> constants = new ArrayList<>();
        List<FunctionDecl> functions = new ArrayList<>();
        for (TopLevelDeclContext d : ctx.topLevelDecl()) {
            if (d.recordDecl() != null) {
                records.add(record(d.recordDecl()));
            } else if (d.sealedInterfaceDecl() != null) {
                sealeds.add(sealed(d.sealedInterfaceDecl()));
            } else if (d.constantDecl() != null) {
                constants.add(constant(d.constantDecl()));
            } else {
                functions.add(function(d.functionDecl()));
            }
        }
        return new CompilationUnit(path, relativePath, className, pkg, imports, records, sealeds, constants,
                functions);
    }

    // ---- Declarations --------------------------------------------------------------------------------------------

    private RecordDecl record(RecordDeclContext ctx) {
        List<Component> components = new ArrayList<>();
        for (ComponentContext c : ctx.component()) {
            components.add(new Component(type(c.type()), name(c.IDENT())));
        }
        List<TerminalNode> idents = ctx.IDENT();
        List<Name> implementsNames = new ArrayList<>();
        for (int i = 1; i < idents.size(); i++) {
            implementsNames.add(name(idents.get(i)));
        }
        return new RecordDecl(name(idents.get(0)), components, implementsNames, body(ctx.declBody()), doc(ctx));
    }

    private SealedDecl sealed(SealedInterfaceDeclContext ctx) {
        List<Name> extendsNames = new ArrayList<>();
        List<Name> permits = new ArrayList<>();
        boolean sawPermits = false;
        List<Name> current = null;
        Name name = null;
        for (int i = 0; i < ctx.getChildCount(); i++) {
            if (ctx.getChild(i) instanceof TerminalNode t) {
                switch (t.getText()) {
                    case "extends" -> current = extendsNames;
                    case "permits" -> {
                        current = permits;
                        sawPermits = true;
                    }
                    default -> {
                        if (t.getSymbol().getType() == TotalLexer.IDENT) {
                            if (name == null) {
                                name = name(t);
                            } else if (current != null) {
                                current.add(name(t));
                            }
                        }
                    }
                }
            }
        }
        return new SealedDecl(name, extendsNames, sawPermits ? Optional.of(permits) : Optional.empty(),
                body(ctx.declBody()), doc(ctx));
    }

    private Optional<Pos> body(DeclBodyContext ctx) {
        return ctx.bodyItem().isEmpty() ? Optional.empty() : Optional.of(pos(ctx.bodyItem(0).getStart()));
    }

    private FunctionDecl function(FunctionDeclContext ctx) {
        List<Param> params = new ArrayList<>();
        for (ParamContext p : ctx.param()) {
            params.add(new Param(type(p.type()), name(p.IDENT())));
        }
        return new FunctionDecl(ctx.PRIVATE() != null, type(ctx.type()), name(ctx.IDENT()), params,
                block(ctx.block()), doc(ctx));
    }

    private ConstantDecl constant(ConstantDeclContext ctx) {
        return new ConstantDecl(ctx.PRIVATE() != null, type(ctx.type()), name(ctx.IDENT()), expr(ctx.expr()),
                doc(ctx));
    }

    private TypeRef type(TypeContext ctx) {
        if (ctx instanceof PrimitiveContext p) {
            return new TypeRef(p.getText(), List.of(), pos(p.getStart()));
        }
        NamedTypeContext n = (NamedTypeContext) ctx;
        List<TypeRef> args = new ArrayList<>();
        for (TypeContext a : n.type()) {
            args.add(type(a));
        }
        return new TypeRef(n.IDENT().getText(), args, pos(n.getStart()));
    }

    // ---- Statements ----------------------------------------------------------------------------------------------

    private Block block(BlockContext ctx) {
        List<Stmt> stmts = new ArrayList<>();
        for (StatementContext s : ctx.statement()) {
            stmts.add(statement(s));
        }
        return new Block(stmts, pos(ctx.getStart()));
    }

    private Stmt statement(StatementContext ctx) {
        Pos pos = pos(ctx.getStart());
        return switch (ctx) {
            case LocalDeclContext c -> new LocalDecl(Optional.of(type(c.type())), name(c.IDENT()), expr(c.expr()),
                    pos);
            case ValDeclContext c -> new LocalDecl(Optional.empty(), name(c.IDENT()), expr(c.expr()), pos);
            case IfStmtContext c -> ifStatement(c.ifStatement());
            case SwitchStmtContext c -> {
                List<StmtArm> arms = new ArrayList<>();
                for (SwitchStmtArmContext a : c.switchStmtArm()) {
                    arms.add(stmtArm(a));
                }
                yield new SwitchStmt(expr(c.expr()), arms, pos);
            }
            case ReturnStmtContext c -> new Return(Optional.ofNullable(c.expr()).map(this::expr), pos);
            case FailStmtContext c -> new Fail(expr(c.expr()), pos);
            case AssignStmtContext c -> new Assign(name(c.IDENT()), pos);
            case PostIncrementStmtContext c -> new Assign(name(c.IDENT()), pos);
            case PreIncrementStmtContext c -> new Assign(name(c.IDENT()), pos);
            case ExprStmtContext c -> new ExprStmt(expr(c.expr()), pos);
            default -> throw new IllegalStateException("unknown statement " + ctx.getClass());
        };
    }

    private If ifStatement(IfStatementContext ctx) {
        List<Branch> branches = new ArrayList<>();
        Optional<Block> elseBlock = Optional.empty();
        IfStatementContext current = ctx;
        while (current != null) {
            branches.add(new Branch(expr(current.expr()), block(current.block(0))));
            if (current.ifStatement() != null) {
                current = current.ifStatement();
            } else {
                if (current.block().size() > 1) {
                    elseBlock = Optional.of(block(current.block(1)));
                }
                current = null;
            }
        }
        return new If(branches, elseBlock, pos(ctx.getStart()));
    }

    private StmtArm stmtArm(SwitchStmtArmContext ctx) {
        CaseLabel label = caseLabel(ctx.caseLabel());
        if (ctx.block() != null) {
            return new StmtArm(label, block(ctx.block()));
        }
        ArmStatementContext a = ctx.armStatement();
        Pos pos = pos(a.getStart());
        Stmt stmt = switch (a) {
            case ArmReturnContext r -> new Return(Optional.ofNullable(r.expr()).map(this::expr), pos);
            case ArmFailContext f -> new Fail(expr(f.expr()), pos);
            case ArmExprContext e -> new ExprStmt(expr(e.expr()), pos);
            default -> throw new IllegalStateException("unknown arm " + a.getClass());
        };
        return new StmtArm(label, new Block(List.of(stmt), pos));
    }

    private CaseLabel caseLabel(CaseLabelContext ctx) {
        List<Pattern> patterns = new ArrayList<>();
        for (PatternContext p : ctx.pattern()) {
            patterns.add(pattern(p));
        }
        return new CaseLabel(patterns, pos(ctx.getStart()));
    }

    private Pattern pattern(PatternContext ctx) {
        Pos pos = pos(ctx.getStart());
        return switch (ctx) {
            case NumberPatternContext c -> {
                Token t = c.INT_LITERAL() != null ? c.INT_LITERAL().getSymbol()
                        : c.LEADING_ZERO_LITERAL().getSymbol();
                yield new IntPattern(intLiteral(t, c.getStart().getText().equals("-"), pos), pos);
            }
            case StringPatternContext c -> new StringPattern(string(c.STRING_LITERAL().getSymbol()), pos);
            case BindingPatternContext c -> new BindingPattern(name(c.IDENT()), pos);
            case RecordPatternContext c -> {
                List<Pattern> args = new ArrayList<>();
                for (PatternContext p : c.pattern()) {
                    args.add(pattern(p));
                }
                yield new RecordPattern(name(c.IDENT()), args, pos);
            }
            case TypePatternContext c -> new TypePattern(name(c.IDENT(0)), name(c.IDENT(1)), pos);
            case NamePatternContext c -> new NamePattern(name(c.IDENT()), pos);
            default -> throw new IllegalStateException("unknown pattern " + ctx.getClass());
        };
    }

    // ---- Expressions ---------------------------------------------------------------------------------------------

    private List<Expr> arguments(ArgumentsContext ctx) {
        List<Expr> args = new ArrayList<>();
        if (ctx != null) {
            for (ExprContext e : ctx.expr()) {
                args.add(expr(e));
            }
        }
        return args;
    }

    private Expr expr(ExprContext ctx) {
        Pos pos = pos(ctx.getStart());
        return switch (ctx) {
            case PrimaryExprContext c -> primary(c.primary());
            case MethodCallContext c -> new MethodCall(expr(c.expr()), name(c.IDENT()), arguments(c.arguments()),
                    pos);
            case FieldAccessContext c -> new FieldAccess(expr(c.expr()), name(c.IDENT()), pos);
            case PropagateContext c -> {
                Token q = c.QUESTION().getSymbol();
                Token before = q.getTokenIndex() > 0 ? tokens.get(q.getTokenIndex() - 1) : null;
                boolean space = before != null && before.getChannel() != Token.DEFAULT_CHANNEL;
                yield new Propagate(expr(c.expr()), space, pos(q));
            }
            case UnaryContext c -> {
                String op = c.getStart().getText();
                if (op.equals("-") && c.expr() instanceof PrimaryExprContext p
                        && p.primary() instanceof LiteralExprContext l && l.literal().INT_LITERAL() != null) {
                    yield new Unary(op, intLiteral(l.literal().INT_LITERAL().getSymbol(), true, pos(p.getStart())),
                            pos);
                }
                yield new Unary(op, expr(c.expr()), pos);
            }
            case MultiplicativeContext c -> binary(c, c.expr(0), c.expr(1));
            case AdditiveContext c -> binary(c, c.expr(0), c.expr(1));
            case RelationalContext c -> binary(c, c.expr(0), c.expr(1));
            case EqualityContext c -> binary(c, c.expr(0), c.expr(1));
            case AndContext c -> binary(c, c.expr(0), c.expr(1));
            case OrContext c -> binary(c, c.expr(0), c.expr(1));
            case LambdaContext c -> {
                List<Name> params = new ArrayList<>();
                for (TerminalNode id : c.lambdaParams().IDENT()) {
                    params.add(name(id));
                }
                yield new Lambda(params, expr(c.expr()), pos);
            }
            default -> throw new IllegalStateException("unknown expression " + ctx.getClass());
        };
    }

    private Binary binary(ParserRuleContext ctx, ExprContext left, ExprContext right) {
        Token op = ((TerminalNode) ctx.getChild(1)).getSymbol();
        return new Binary(op.getText(), expr(left), expr(right), pos(op), pos(ctx.getStart()));
    }

    private Expr primary(PrimaryContext ctx) {
        Pos pos = pos(ctx.getStart());
        return switch (ctx) {
            case LiteralExprContext c -> literal(c.literal());
            case CallContext c -> new Call(name(c.IDENT()), arguments(c.arguments()), pos);
            case NameContext c -> new NameRef(c.IDENT().getText(), pos);
            case ParensContext c -> expr(c.expr());
            case SwitchExprContext c -> {
                List<ExprArm> arms = new ArrayList<>();
                for (SwitchExprArmContext a : c.switchExprArm()) {
                    arms.add(new ExprArm(caseLabel(a.caseLabel()), expr(a.expr())));
                }
                yield new SwitchExpr(expr(c.expr()), arms, pos);
            }
            default -> throw new IllegalStateException("unknown primary " + ctx.getClass());
        };
    }

    private Expr literal(LiteralContext ctx) {
        Token t = ctx.getStart();
        Pos pos = pos(t);
        return switch (t.getType()) {
            case TotalLexer.INT_LITERAL, TotalLexer.LEADING_ZERO_LITERAL -> intLiteral(t, false, pos);
            case TotalLexer.FLOAT_LITERAL -> {
                checkUnderscores(t.getText().replaceAll("[eE][+-]?", "_E_").replaceAll("[dD]$", ""), pos);
                yield new DoubleLit(t.getText(), pos);
            }
            case TotalLexer.STRING_LITERAL -> new StringLit(string(t), pos);
            case TotalLexer.TRUE -> new BoolLit(true, pos);
            case TotalLexer.FALSE -> new BoolLit(false, pos);
            case TotalLexer.NULL -> new NullLit(pos);
            default -> throw new IllegalStateException("unknown literal " + t.getText());
        };
    }

    private IntLit intLiteral(Token t, boolean negated, Pos pos) {
        String text = t.getText();
        boolean isLong = text.endsWith("L") || text.endsWith("l");
        String digits = isLong ? text.substring(0, text.length() - 1) : text;
        boolean leadingZero = t.getType() == TotalLexer.LEADING_ZERO_LITERAL;
        int radix = 10;
        if (digits.startsWith("0x") || digits.startsWith("0X")) {
            radix = 16;
            digits = digits.substring(2);
        } else if (digits.startsWith("0b") || digits.startsWith("0B")) {
            radix = 2;
            digits = digits.substring(2);
        }
        if (leadingZero) {
            diags.error(relativePath, pos, "T221", "integer literal " + text + " has a leading zero",
                    "Java would read it as octal; remove the leading zero");
            return new IntLit(text, BigInteger.ZERO, 10, isLong, true, negated, pos);
        }
        checkUnderscores(digits, pos);
        BigInteger magnitude = digits.replace("_", "").isEmpty() ? BigInteger.ZERO
                : new BigInteger(digits.replace("_", ""), radix);
        return new IntLit(text, magnitude, radix, isLong, false, negated, pos);
    }

    private void checkUnderscores(String digits, Pos pos) {
        for (String part : digits.split("[.]|_E_", -1)) {
            if (part.startsWith("_") || part.endsWith("_")) {
                diags.error(relativePath, pos, "T001", "misplaced '_' in number literal",
                        "underscores may only appear between digits, as in 1_000_000");
                return;
            }
        }
    }

    /** Decodes a string literal's escapes. */
    private String string(Token t) {
        String raw = t.getText().substring(1, t.getText().length() - 1);
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c != '\\') {
                s.append(c);
                continue;
            }
            char e = raw.charAt(++i);
            switch (e) {
                case 'b' -> s.append('\b');
                case 't' -> s.append('\t');
                case 'n' -> s.append('\n');
                case 'f' -> s.append('\f');
                case 'r' -> s.append('\r');
                case 's' -> s.append(' ');
                case '"' -> s.append('"');
                case '\'' -> s.append('\'');
                case '\\' -> s.append('\\');
                case 'u' -> {
                    int end = i + 1;
                    while (end < raw.length() && raw.charAt(end) == 'u') {
                        end++;
                    }
                    String hex = raw.length() >= end + 4 ? raw.substring(end, end + 4) : "";
                    if (!hex.matches("[0-9a-fA-F]{4}")) {
                        diags.error(relativePath, pos(t), "T001", "invalid unicode escape in string literal",
                                "write \\u followed by four hex digits");
                        return s.toString();
                    }
                    s.append((char) Integer.parseInt(hex, 16));
                    i = end + 3;
                }
                default -> {
                    diags.error(relativePath, pos(t), "T001", "invalid escape '\\" + e + "' in string literal",
                            "valid escapes are \\b \\t \\n \\f \\r \\s \\\" \\' \\\\ and \\uXXXX");
                    return s.toString();
                }
            }
        }
        return s.toString();
    }

    // ---- Helpers -------------------------------------------------------------------------------------------------

    private Name qualifiedName(QualifiedNameContext ctx) {
        return new Name(ctx.getText(), pos(ctx.getStart()));
    }

    private Name name(TerminalNode node) {
        return new Name(node.getText(), pos(node.getSymbol()));
    }

    private static Pos pos(Token t) {
        return new Pos(t.getLine(), t.getCharPositionInLine() + 1);
    }

    /** The doc comment directly before a declaration, with the comment markers and leading stars removed. */
    private Optional<String> doc(ParserRuleContext ctx) {
        List<Token> hidden = tokens.getHiddenTokensToLeft(ctx.getStart().getTokenIndex());
        if (hidden == null) {
            return Optional.empty();
        }
        Token docToken = null;
        for (Token t : hidden) {
            if (t.getChannel() == DOC_CHANNEL) {
                docToken = t;
            }
        }
        if (docToken == null) {
            return Optional.empty();
        }
        String body = docToken.getText();
        body = body.substring(3, body.length() - 2);
        List<String> lines = new ArrayList<>();
        for (String line : body.split("\r?\n", -1)) {
            String trimmed = line.strip();
            if (trimmed.startsWith("*")) {
                trimmed = trimmed.substring(1);
                if (trimmed.startsWith(" ")) {
                    trimmed = trimmed.substring(1);
                }
            }
            lines.add(trimmed.stripTrailing());
        }
        while (!lines.isEmpty() && lines.get(0).isEmpty()) {
            lines.remove(0);
        }
        while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
            lines.remove(lines.size() - 1);
        }
        return lines.isEmpty() ? Optional.empty() : Optional.of(String.join("\n", lines));
    }
}
