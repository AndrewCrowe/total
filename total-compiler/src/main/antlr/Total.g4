/*
 * The formal syntax of Total v0.2.
 *
 * The grammar is deliberately a little more permissive than the language: it accepts some constructs that Total
 * forbids (assignments, `null`, non-empty record bodies, field access without parentheses, lambdas anywhere) so
 * that the checker can report them with a specific error code and hint instead of a bare syntax error.
 */
grammar Total;

compilationUnit
    : packageDecl importDecl* topLevelDecl* EOF
    ;

packageDecl
    : 'package' qualifiedName ';'
    ;

importDecl
    : 'import' qualifiedName ';'
    ;

qualifiedName
    : IDENT ('.' IDENT)*
    ;

topLevelDecl
    : recordDecl
    | sealedInterfaceDecl
    | functionDecl
    | constantDecl
    ;

recordDecl
    : 'record' IDENT '(' (component (',' component)*)? ')' ('implements' IDENT (',' IDENT)*)? declBody
    ;

component
    : type IDENT
    ;

sealedInterfaceDecl
    : 'sealed' 'interface' IDENT ('extends' IDENT (',' IDENT)*)? ('permits' IDENT (',' IDENT)*)? declBody
    ;

// Bodies must be empty; anything inside is parsed loosely and rejected with T102.
declBody
    : '{' bodyItem* '}'
    ;

bodyItem
    : '{' bodyItem* '}'
    | ~('{' | '}')
    ;

functionDecl
    : PRIVATE? type IDENT '(' (param (',' param)*)? ')' block
    ;

param
    : type IDENT
    ;

constantDecl
    : PRIVATE? type IDENT '=' expr ';'
    ;

type
    : primitiveType                        # primitive
    | IDENT ('<' type (',' type)* '>')?    # namedType
    ;

primitiveType
    : 'int' | 'long' | 'double' | 'boolean'
    ;

block
    : '{' statement* '}'
    ;

statement
    : type IDENT '=' expr ';'                         # localDecl
    | 'val' IDENT '=' expr ';'                        # valDecl
    | ifStatement                                     # ifStmt
    | 'switch' '(' expr ')' '{' switchStmtArm* '}'    # switchStmt
    | 'return' expr? ';'                              # returnStmt
    | 'fail' expr ';'                                 # failStmt
    | IDENT ('=' | ASSIGN_OP) expr ';'                # assignStmt
    | IDENT ('++' | '--') ';'                         # postIncrementStmt
    | ('++' | '--') IDENT ';'                         # preIncrementStmt
    | expr ';'                                        # exprStmt
    ;

ifStatement
    : 'if' '(' expr ')' block ('else' (ifStatement | block))?
    ;

switchStmtArm
    : caseLabel '->' (block | armStatement)
    ;

armStatement
    : 'return' expr? ';'                              # armReturn
    | 'fail' expr ';'                                 # armFail
    | expr ';'                                        # armExpr
    ;

switchExprArm
    : caseLabel '->' expr ';'
    ;

caseLabel
    : 'case' pattern (',' pattern)*
    | 'default'
    ;

pattern
    : '-'? (INT_LITERAL | LEADING_ZERO_LITERAL)      # numberPattern
    | STRING_LITERAL                                  # stringPattern
    | 'val' IDENT                                     # bindingPattern
    | IDENT '(' (pattern (',' pattern)*)? ')'         # recordPattern
    | IDENT IDENT                                     # typePattern
    | IDENT                                           # namePattern
    ;

expr
    : primary                                                   # primaryExpr
    | expr '.' IDENT '(' arguments? ')'                         # methodCall
    | expr '.' IDENT                                            # fieldAccess
    | expr QUESTION                                             # propagate
    | ('-' | '!') expr                                          # unary
    | expr ('*' | '/' | '%') expr                               # multiplicative
    | expr ('+' | '-') expr                                     # additive
    | expr ('<' | '>' | '<=' | '>=') expr                       # relational
    | expr ('==' | '!=') expr                                   # equality
    | expr '&&' expr                                            # and
    | expr '||' expr                                            # or
    | lambdaParams '->' expr                                    # lambda
    ;

lambdaParams
    : IDENT
    | '(' (IDENT (',' IDENT)*)? ')'
    ;

primary
    : literal                                                   # literalExpr
    | IDENT '(' arguments? ')'                                  # call
    | IDENT                                                     # name
    | '(' expr ')'                                              # parens
    | 'switch' '(' expr ')' '{' switchExprArm* '}'              # switchExpr
    ;

arguments
    : expr (',' expr)*
    ;

literal
    : INT_LITERAL
    | LEADING_ZERO_LITERAL
    | FLOAT_LITERAL
    | STRING_LITERAL
    | TRUE
    | FALSE
    | NULL
    ;

// ---------------------------------------------------------------------------------------------------------------
// Lexer

PRIVATE : 'private';
TRUE    : 'true';
FALSE   : 'false';
NULL    : 'null';

// Java keywords and other words Total reserves. They are never identifiers; the parser's error listener turns them
// into a specific message ("loops are not supported", "use val", ...).
RESERVED
    : 'abstract' | 'assert' | 'break' | 'byte' | 'catch' | 'char' | 'class' | 'const' | 'continue' | 'do'
    | 'enum' | 'final' | 'finally' | 'float' | 'for' | 'goto' | 'instanceof' | 'native' | 'new'
    | 'protected' | 'public' | 'short' | 'static' | 'strictfp' | 'super' | 'synchronized' | 'this' | 'throw'
    | 'throws' | 'transient' | 'try' | 'var' | 'void' | 'volatile' | 'while' | 'yield'
    ;

QUESTION  : '?';
ASSIGN_OP : '+=' | '-=' | '*=' | '/=' | '%=' | '&=' | '|=' | '^=' | '<<=' | '>>=' | '>>>=';

// Integers: decimal without a leading zero, hex, binary, each with optional `_` separators and an `L` suffix.
INT_LITERAL
    : ( '0'
      | [1-9] [0-9_]*
      | '0' [xX] [0-9a-fA-F_]+
      | '0' [bB] [01_]+
      ) [lL]?
    ;

// `017` would be octal in Java; Total rejects it with T221 rather than with a syntax error.
LEADING_ZERO_LITERAL
    : '0' [0-9_]+ [lL]?
    ;

FLOAT_LITERAL
    : [0-9] [0-9_]* '.' [0-9] [0-9_]* EXPONENT? [dD]?
    | [0-9] [0-9_]* EXPONENT [dD]?
    ;

fragment EXPONENT : [eE] [+-]? [0-9]+ ;

STRING_LITERAL
    : '"' (~["\\\r\n] | '\\' .)* '"'
    ;

UNTERMINATED_STRING
    : '"' (~["\\\r\n] | '\\' .)*
    ;

CHAR_LITERAL
    : '\'' (~['\\\r\n] | '\\' .)* '\''
    ;

IDENT
    : [a-zA-Z] [a-zA-Z0-9_]*
    | '_' [a-zA-Z0-9_]+
    ;

DOC_COMMENT    : '/**' .*? '*/' -> channel(2);
BLOCK_COMMENT  : '/*' .*? '*/' -> channel(HIDDEN);
LINE_COMMENT   : '//' ~[\r\n]* -> channel(HIDDEN);
WS             : [ \t\r\n\f]+ -> channel(HIDDEN);

// Anything else is a single bad character, reported as a syntax error.
OTHER : . ;
