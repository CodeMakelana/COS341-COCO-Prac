package lexer;

public class LexerException extends RuntimeException {

    private final int position;
    private final int line;

    public LexerException(String badChunk, int position, int line) {
        super("Syntax error on line " + line + ": unrecognised token '" + badChunk + "'.\n"
                + "  Expected a keyword, a symbol, a NUM, a STRING, or a USER-DEFINED-NAME.\n"
                + "  Hint: " + hintFor(badChunk));
        this.position = position;
        this.line = line;
    }

    public int position() {
        return position;
    }

    public int line() {
        return line;
    }

    private static String hintFor(String chunk) {
        if (chunk.contains("$")) {
            return "'$' is not part of SPL. The end of the file is detected automatically, so remove the '$'.";
        }
        boolean hasSymbol = chunk.chars().anyMatch(c -> "(){};:=".indexOf(c) >= 0);
        if (chunk.length() > 1 && hasSymbol && !chunk.matches("\"[^\"]*\"")) {
            return "every token must be followed by a blank space (space or new line). "
                    + "Did you write two tokens together, e.g. 'add(' instead of 'add ('?";
        }
        if (!chunk.equals(chunk.toLowerCase())) {
            return "SPL uses lowercase letters only, for keywords, names and strings.";
        }
        if (chunk.startsWith("\"")) {
            return "a string must start and end with '\"' and may contain only lowercase letters, "
                    + "digits and , . : - ? ! (no spaces).";
        }
        if (chunk.matches("-?[0-9.]+")) {
            return "numbers may not have leading zeros (007), a trailing zero after the "
                    + "decimal point (1.50), or '-0'. Examples: 0, 42, -7, 0.25, -13.5";
        }
        if (chunk.matches("[a-z]+")) {
            return "'" + chunk + "' is not an SPL keyword. Check the spelling, or write '#"
                    + chunk + "' if you meant a user-defined name.";
        }
        if (chunk.startsWith("#")) {
            return "a user-defined name is '#' followed only by lowercase letters and digits.";
        }
        return "check the spelling, and that every token is followed by a blank space.";
    }
}
