package total.compiler.check;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import total.compiler.ast.Ast;
import total.compiler.check.Builtins.Builtin;
import total.compiler.check.Symbols.ConstantSymbol;
import total.compiler.check.Symbols.Field;
import total.compiler.check.Symbols.FileSymbol;
import total.compiler.check.Symbols.FunctionSymbol;
import total.compiler.check.Symbols.LocalVar;
import total.compiler.check.Symbols.TypeSymbol;

/**
 * What the Check phase learned, keyed by AST node identity. The generator reads it; it never re-derives types.
 */
public final class Checked {
    public final Program program;

    /** The type of every checked expression, before any implicit widening. */
    public final Map<Ast.Expr, Type> types = new IdentityHashMap<>();
    /**
     * Expressions of primitive type that are implicitly widened (int to long, or to double) in a position where the
     * generated Java boxes the value, such as {@code Some(5)} with type {@code Option<long>}. Java does not widen
     * while boxing, so the generator must write the conversion.
     */
    public final Map<Ast.Expr, Type> boxedWidening = new IdentityHashMap<>();
    /** What each name, call, method call and field access refers to. */
    public final Map<Ast.Expr, Ref> refs = new IdentityHashMap<>();
    /** The declared or inferred type of each local. */
    public final Map<Ast.LocalDecl, Type> localTypes = new IdentityHashMap<>();
    /** The parameter types of each lambda. */
    public final Map<Ast.Lambda, List<Type>> lambdaParams = new IdentityHashMap<>();
    /** The static type of the value each pattern is matched against. */
    public final Map<Ast.Pattern, Type> patternTypes = new IdentityHashMap<>();
    /** The Total type named by a record or type pattern. */
    public final Map<Ast.Pattern, TypeSymbol> patternSyms = new IdentityHashMap<>();
    /** The type of a switch expression or statement subject. */
    public final Map<Object, Type> switchSubjects = new IdentityHashMap<>();
    /** The bindings each pattern introduces, keyed by the binding pattern or type pattern. */
    public final Map<Ast.Pattern, LocalVar> bindings = new IdentityHashMap<>();
    /** The locals declared by each function, so the generator can invent temporaries that do not clash. */
    public final Map<FunctionSymbol, List<String>> localNames = new IdentityHashMap<>();
    /** Each file's constants in an order where every constant is initialized before it is used. */
    public final Map<FileSymbol, List<ConstantSymbol>> constantOrder = new LinkedHashMap<>();

    Checked(Program program) {
        this.program = program;
    }

    /** What a name or call resolved to. */
    public sealed interface Ref {}

    public record LocalRef(LocalVar local) implements Ref {}

    public record ConstantRef(ConstantSymbol constant) implements Ref {}

    public record FunctionRef(FunctionSymbol function) implements Ref {}

    public record ConstructorRef(TypeSymbol type) implements Ref {}

    public record AccessorRef(TypeSymbol type, Field field) implements Ref {}

    /** {@code Some}, {@code None}, {@code Ok} or {@code Err}. */
    public record WrapperRef(String name) implements Ref {}

    /** A table built-in, with the type variables it was instantiated with. */
    public record BuiltinRef(Builtin builtin, Map<String, Type> bindings) implements Ref {}

    /** A free built-in function such as {@code divide} or {@code abs}, with its argument types. */
    public record FreeFunctionRef(String name, List<Type> argTypes) implements Ref {}

    /** {@code Map.of(k1, v1, ...)}. */
    public record MapOfRef(Type keyType, Type valueType) implements Ref {}
}
