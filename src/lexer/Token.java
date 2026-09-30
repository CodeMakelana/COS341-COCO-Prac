package lexer;

// position = index of the token in the whole file, line = 1-based source line
public record Token(TokenType type, String lexeme, int position, int line) {
}
