package lexer;

public class LexerException extends RuntimeException {

    public LexerException(String badChunk, int position) {
        super("Syntax error: unrecognised token '" + badChunk + "' at position "
                + position + ". Expected a keyword, symbol, NUM, STRING, or "
                + "USER-DEFINED-NAME (a '#' followed by digits/lowercase letters).");
    }
}
