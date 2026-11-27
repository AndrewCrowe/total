package total.compiler.parser;

import java.util.Map;
import org.antlr.v4.runtime.Token;

/** Turns the syntax errors agents hit most often into a specific message and hint. */
final class SyntaxHints {
    private SyntaxHints() {}

    private static final String LOOPS = "use List.range(start, end).map(...), filter or reduce";

    private static final Map<String, String[]> RESERVED = Map.ofEntries(
            Map.entry("for", new String[] {"loops are not supported", LOOPS}),
            Map.entry("while", new String[] {"loops are not supported", LOOPS}),
            Map.entry("do", new String[] {"loops are not supported", LOOPS}),
            Map.entry("break", new String[] {"break is not supported", "there are no loops; return early instead"}),
            Map.entry("continue", new String[] {"continue is not supported", "use filter to skip elements"}),
            Map.entry("var", new String[] {"'var' is not Total syntax", "write 'val x = ...;'"}),
            Map.entry("new", new String[] {"'new' is not Total syntax",
                    "construct a record by calling its type, as in OrderLine(\"id\", 1, 100)"}),
            Map.entry("throw", new String[] {"exceptions are not supported",
                    "return a Result and end with 'fail error;'"}),
            Map.entry("try", new String[] {"exceptions are not supported",
                    "Total code cannot throw; switch over a Result instead"}),
            Map.entry("catch", new String[] {"exceptions are not supported",
                    "Total code cannot throw; switch over a Result instead"}),
            Map.entry("finally", new String[] {"exceptions are not supported",
                    "Total code cannot throw; switch over a Result instead"}),
            Map.entry("static", new String[] {"'static' is not needed", "every function is static; remove it"}),
            Map.entry("public", new String[] {"'public' is not needed",
                    "functions are public by default; write 'private' to hide one"}),
            Map.entry("final", new String[] {"'final' is not needed", "every local is already final; remove it"}),
            Map.entry("void", new String[] {"'void' is not supported",
                    "a function without effects must return a value; validation steps return Result<Unit, E>"}),
            Map.entry("char", new String[] {"type 'char' is not supported in v0.2", "use a one-character String"}),
            Map.entry("byte", new String[] {"type 'byte' is not supported in v0.2", "use int, or Bytes for data"}),
            Map.entry("short", new String[] {"type 'short' is not supported in v0.2", "use int"}),
            Map.entry("float", new String[] {"type 'float' is not supported in v0.2", "use double"}),
            Map.entry("instanceof", new String[] {"'instanceof' is not supported",
                    "use switch with a type pattern: case ParseError e -> ..."}),
            Map.entry("this", new String[] {"'this' is not supported", "Total has only static functions"}),
            Map.entry("super", new String[] {"'super' is not supported", "Total has only static functions"}),
            Map.entry("class", new String[] {"classes are not supported",
                    "a .tl file is already a class; declare data with 'record'"}),
            Map.entry("enum", new String[] {"enums are not supported in v0.2",
                    "use a sealed interface with one record per case"}),
            Map.entry("yield", new String[] {"'yield' is not supported", "switch expression arms are expressions"}));

    /** Returns {message, hint} for a recognized mistake, or null. */
    static String[] explain(Token offending, Token previous) {
        String text = offending.getText();
        switch (offending.getType()) {
            case TotalLexer.RESERVED -> {
                String[] known = RESERVED.get(text);
                return known != null ? known
                        : new String[] {"'" + text + "' is a reserved word", "choose another name"};
            }
            case TotalLexer.CHAR_LITERAL -> {
                return new String[] {"char literals are not supported", "use a one-character String: \"a\""};
            }
            case TotalLexer.UNTERMINATED_STRING -> {
                return new String[] {"unterminated string literal", "close it with \" on the same line"};
            }
            default -> {
                // fall through to the checks below
            }
        }
        if (text.equals(":") || (previous != null && previous.getType() == TotalLexer.QUESTION
                && offending.getType() != TotalLexer.QUESTION && !text.equals(";") && !text.equals(")")
                && !text.equals(",") && !text.equals(".") && !isOperator(text))) {
            return new String[] {"the conditional operator 'c ? a : b' is not supported",
                    "branch with if or switch; postfix ? always means propagation"};
        }
        if (text.equals("[") || text.equals("]")) {
            return new String[] {"arrays and indexing are not supported", "use List and list.at(i)"};
        }
        return null;
    }

    private static boolean isOperator(String text) {
        return switch (text) {
            case "+", "-", "*", "/", "%", "<", ">", "<=", ">=", "==", "!=", "&&", "||", "}", "->" -> true;
            default -> false;
        };
    }
}
