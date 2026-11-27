package total.compiler.parser;

import java.nio.file.Path;
import java.util.Optional;
import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;
import total.compiler.Diagnostics;
import total.compiler.ast.Ast.CompilationUnit;
import total.compiler.ast.Ast.Pos;

/** Phase 1: parses one {@code .tl} file into an AST, reporting the first syntax error as T001. */
public final class SourceParser {
    private SourceParser() {}

    public static Optional<CompilationUnit> parse(Path path, Path relativePath, String source, Diagnostics diags) {
        TotalLexer lexer = new TotalLexer(CharStreams.fromString(source, path.toString()));
        lexer.removeErrorListeners();
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        TotalParser parser = new TotalParser(tokens);
        parser.removeErrorListeners();
        FirstErrorListener errors = new FirstErrorListener(tokens);
        parser.addErrorListener(errors);

        TotalParser.CompilationUnitContext tree = parser.compilationUnit();
        if (errors.pos != null) {
            diags.error(relativePath, errors.pos, "T001", errors.message, errors.hint);
            return Optional.empty();
        }
        int before = diags.sorted().size();
        CompilationUnit unit = new AstBuilder(path, relativePath, tokens, diags).build(tree);
        return diags.sorted().size() == before ? Optional.of(unit) : Optional.empty();
    }

    /** Keeps only the first syntax error, which is the useful one; later ones are usually cascades. */
    private static final class FirstErrorListener extends BaseErrorListener {
        private final CommonTokenStream tokens;
        Pos pos;
        String message;
        String hint;

        FirstErrorListener(CommonTokenStream tokens) {
            this.tokens = tokens;
        }

        @Override
        public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line, int col, String msg,
                RecognitionException e) {
            if (pos != null) {
                return;
            }
            pos = new Pos(line, col + 1);
            Token token = offendingSymbol instanceof Token t ? t : null;
            String[] explained = token == null ? null : SyntaxHints.explain(token, previous(token));
            if (explained != null) {
                message = explained[0];
                hint = explained[1];
            } else {
                message = "syntax error: " + msg;
                hint = "see Total.g4 for the grammar";
            }
        }

        private Token previous(Token token) {
            for (int i = token.getTokenIndex() - 1; i >= 0; i--) {
                Token t = tokens.get(i);
                if (t.getChannel() == Token.DEFAULT_CHANNEL) {
                    return t;
                }
            }
            return null;
        }
    }
}
