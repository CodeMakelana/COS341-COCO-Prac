package lexer;

public enum TokenType {
    // punctuation
    LPAREN("'('"), //left parenthesis
    RPAREN("')'"), //right parenthesis
    LBRACE("'{'"), // left brace
    RBRACE("'}'"), // right brace
    SEMI("';'"),
    ASSIGN("'='"),
    COLON("':'"),
    EOF("the end of the file"), // end of file, never read from the source (see Lexer)

    // keywords
    VOID("'void'"),
    NUM_KW("'num'"),
    PRINT("'print'"),
    NOP("'nop'"),
    COMMENT("'comment'"),
    IF("'if'"),
    THEN("'then'"),
    ELSE("'else'"),
    WHILE("'while'"),
    UNTIL("'until'"),
    DO("'do'"),
    NOT("'not'"),
    AND("'and'"),
    OR("'or'"),
    EQ("'eq'"),
    LARGER("'larger'"),
    LESSER("'lesser'"),
    MOD("'mod'"),
    ADD("'add'"),
    SUB("'sub'"),
    MUL("'mul'"),
    DIV("'div'"),
    NEG("'neg'"),
    RETURN("'return'"),

    // the rest
    NAME("a user-defined name such as #x"),
    STRING("a string such as \"hi\""),
    NUM("a number");

    // how the token is named in error messages, e.g. ')' instead of RPAREN
    private final String display;

    TokenType(String display) {
        this.display = display;
    }

    public String display() {
        return display;
    }
}
