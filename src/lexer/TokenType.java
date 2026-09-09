package lexer;

public enum TokenType {
    // punctuation
    LPAREN, //left parenthesis
    RPAREN, //right parenthesis
    LBRACE, // left brace
    RBRACE, // right brace
    SEMI,
    ASSIGN,
    COLON,
    EOF, // end of file

    // keywords
    VOID,
    NUM_KW, //num keyword. Basically we created our own type and called it num
    PRINT,
    NOP,
    COMMENT,
    IF,
    THEN,
    ELSE,
    WHILE,
    UNTIL,
    DO,
    NOT,
    AND,
    OR,
    EQ,
    LARGER,
    LESSER,
    MOD,
    ADD,
    SUB,
    MUL,
    DIV,
    NEG,
    RETURN,

    // the rest
    NAME,
    STRING,
    NUM
}
