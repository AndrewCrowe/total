package total.compiler.ast;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * The abstract syntax tree. The ANTLR parse tree is converted into these records immediately after parsing; every
 * later phase works on them. Nodes are compared by identity in the checker's side tables, never by value.
 */
public final class Ast {
    private Ast() {}

    /** A 1-based line and column in a source file. */
    public record Pos(int line, int col) {
        @Override
        public String toString() {
            return line + ":" + col;
        }
    }

    /** A name together with where it was written. */
    public record Name(String name, Pos pos) {}

    // ---- Files and declarations ----------------------------------------------------------------------------------

    /**
     * One {@code .tl} file.
     *
     * @param path the file on disk
     * @param relativePath the path relative to the source root, used to check the package
     * @param className the file name without {@code .tl}, which becomes the Java class name
     */
    public record CompilationUnit(
            Path path,
            Path relativePath,
            String className,
            Name packageName,
            List<Name> imports,
            List<RecordDecl> records,
            List<SealedDecl> sealedInterfaces,
            List<ConstantDecl> constants,
            List<FunctionDecl> functions) {

        public String qualifiedClassName() {
            return packageName.name() + "." + className;
        }
    }

    /** A record or a sealed interface declared in Total. */
    public sealed interface TypeDecl permits RecordDecl, SealedDecl {
        Name name();

        Optional<String> doc();

        /** Where the body starts, if it is not empty (T102). */
        Optional<Pos> nonEmptyBody();
    }

    public record RecordDecl(
            Name name,
            List<Component> components,
            List<Name> implementsNames,
            Optional<Pos> nonEmptyBody,
            Optional<String> doc) implements TypeDecl {}

    public record Component(TypeRef type, Name name) {}

    public record SealedDecl(
            Name name,
            List<Name> extendsNames,
            Optional<List<Name>> permits,
            Optional<Pos> nonEmptyBody,
            Optional<String> doc) implements TypeDecl {}

    public record FunctionDecl(
            boolean isPrivate, TypeRef returnType, Name name, List<Param> params, Block body, Optional<String> doc) {}

    public record Param(TypeRef type, Name name) {}

    public record ConstantDecl(boolean isPrivate, TypeRef type, Name name, Expr init, Optional<String> doc) {}

    /** A written type: {@code int}, {@code String}, {@code List<OrderLine>}. Primitives use their keyword as name. */
    public record TypeRef(String name, List<TypeRef> args, Pos pos) {
        @Override
        public String toString() {
            if (args.isEmpty()) {
                return name;
            }
            StringBuilder s = new StringBuilder(name).append('<');
            for (int i = 0; i < args.size(); i++) {
                s.append(i == 0 ? "" : ", ").append(args.get(i));
            }
            return s.append('>').toString();
        }
    }

    // ---- Statements ----------------------------------------------------------------------------------------------

    public record Block(List<Stmt> stmts, Pos pos) {}

    public sealed interface Stmt permits LocalDecl, If, SwitchStmt, Return, Fail, Assign, ExprStmt {
        Pos pos();
    }

    /** {@code Type name = init;} or, when {@code type} is empty, {@code val name = init;}. */
    public record LocalDecl(Optional<TypeRef> type, Name name, Expr init, Pos pos) implements Stmt {}

    /** An {@code if} / {@code else if} chain, with an optional final {@code else}. */
    public record If(List<Branch> branches, Optional<Block> elseBlock, Pos pos) implements Stmt {}

    public record Branch(Expr condition, Block body) {}

    public record SwitchStmt(Expr subject, List<StmtArm> arms, Pos pos) implements Stmt {}

    /** A switch statement arm. A single-statement arm is stored as a block of one statement. */
    public record StmtArm(CaseLabel label, Block body) {}

    public record Return(Optional<Expr> value, Pos pos) implements Stmt {}

    public record Fail(Expr value, Pos pos) implements Stmt {}

    /** An assignment, compound assignment or increment. Always rejected (T206); parsed for the message. */
    public record Assign(Name target, Pos pos) implements Stmt {}

    public record ExprStmt(Expr expr, Pos pos) implements Stmt {}

    // ---- Switch labels and patterns ------------------------------------------------------------------------------

    /** {@code case p1, p2} or, when {@code patterns} is empty, {@code default}. */
    public record CaseLabel(List<Pattern> patterns, Pos pos) {
        public boolean isDefault() {
            return patterns.isEmpty();
        }
    }

    public sealed interface Pattern
            permits IntPattern, StringPattern, BindingPattern, RecordPattern, TypePattern, NamePattern {
        Pos pos();
    }

    public record IntPattern(IntLit literal, Pos pos) implements Pattern {}

    public record StringPattern(String value, Pos pos) implements Pattern {}

    /** {@code val x}. */
    public record BindingPattern(Name name, Pos pos) implements Pattern {}

    /** {@code Some(p)}, {@code Ok(p)}, {@code Err(p)} or a record deconstruction {@code ParseError(p1, p2)}. */
    public record RecordPattern(Name type, List<Pattern> args, Pos pos) implements Pattern {}

    /** {@code ParseError e}. */
    public record TypePattern(Name type, Name binding, Pos pos) implements Pattern {}

    /** A bare name: only {@code None} is valid. */
    public record NamePattern(Name name, Pos pos) implements Pattern {}

    // ---- Expressions ---------------------------------------------------------------------------------------------

    public sealed interface Expr
            permits IntLit, DoubleLit, StringLit, BoolLit, NullLit, NameRef, Call, MethodCall, FieldAccess,
                    Propagate, Unary, Binary, Lambda, SwitchExpr {
        Pos pos();
    }

    /**
     * An integer literal as written. {@code magnitude} is the unsigned value of the digits; {@code negated} is set
     * when the literal is the direct operand of unary minus, which Java needs for {@code -2147483648}.
     */
    public record IntLit(String text, java.math.BigInteger magnitude, int radix, boolean isLong, boolean leadingZero,
            boolean negated, Pos pos) implements Expr {}

    public record DoubleLit(String text, Pos pos) implements Expr {}

    public record StringLit(String value, Pos pos) implements Expr {}

    public record BoolLit(boolean value, Pos pos) implements Expr {}

    public record NullLit(Pos pos) implements Expr {}

    public record NameRef(String name, Pos pos) implements Expr {}

    /** {@code name(args)}: a function, a record constructor, or {@code Some}/{@code Ok}/{@code Err}. */
    public record Call(Name name, List<Expr> args, Pos pos) implements Expr {}

    /** {@code receiver.name(args)}. The receiver may be a file or built-in type name, such as {@code List.of}. */
    public record MethodCall(Expr receiver, Name name, List<Expr> args, Pos pos) implements Expr {}

    /** {@code receiver.name} with no parentheses: a constant in another file, or a mistake. */
    public record FieldAccess(Expr receiver, Name name, Pos pos) implements Expr {}

    /** Postfix {@code ?}. {@code spaceBefore} records whitespace between the operand and {@code ?} (T212). */
    public record Propagate(Expr operand, boolean spaceBefore, Pos pos) implements Expr {}

    public record Unary(String op, Expr operand, Pos pos) implements Expr {}

    /** A binary operator; {@code pos} is the left operand's start and {@code opPos} the operator's. */
    public record Binary(String op, Expr left, Expr right, Pos opPos, Pos pos) implements Expr {}

    public record Lambda(List<Name> params, Expr body, Pos pos) implements Expr {}

    public record SwitchExpr(Expr subject, List<ExprArm> arms, Pos pos) implements Expr {}

    public record ExprArm(CaseLabel label, Expr body) {}
}
