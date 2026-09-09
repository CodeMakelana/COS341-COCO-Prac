package lexer;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class Lexer {

    private record TokenRule(TokenType type, Pattern pattern) {
    }

    private static final List<TokenRule> RULES = List.of(
            rule(TokenType.LPAREN, "\\("),
            rule(TokenType.RPAREN, "\\)"),
            rule(TokenType.LBRACE, "\\{"),
            rule(TokenType.RBRACE, "\\}"),
            rule(TokenType.SEMI, ";"),
            rule(TokenType.ASSIGN, "="),
            rule(TokenType.COLON, ":"),
            rule(TokenType.EOF, "\\$"),

            rule(TokenType.VOID, "void"),
            rule(TokenType.NUM_KW, "num"),
            rule(TokenType.PRINT, "print"),
            rule(TokenType.NOP, "nop"),
            rule(TokenType.COMMENT, "comment"),
            rule(TokenType.IF, "if"),
            rule(TokenType.THEN, "then"),
            rule(TokenType.ELSE, "else"),
            rule(TokenType.WHILE, "while"),
            rule(TokenType.UNTIL, "until"),
            rule(TokenType.DO, "do"),
            rule(TokenType.NOT, "not"),
            rule(TokenType.AND, "and"),
            rule(TokenType.OR, "or"),
            rule(TokenType.EQ, "eq"),
            rule(TokenType.LARGER, "larger"),
            rule(TokenType.LESSER, "lesser"),
            rule(TokenType.MOD, "mod"),
            rule(TokenType.ADD, "add"),
            rule(TokenType.SUB, "sub"),
            rule(TokenType.MUL, "mul"),
            rule(TokenType.DIV, "div"),
            rule(TokenType.NEG, "neg"),
            rule(TokenType.RETURN, "return"),

            rule(TokenType.NAME, "#[0-9a-z]*"),
            rule(TokenType.STRING, "\"[,.:\\-?!0-9a-z]*\""),
            rule(TokenType.NUM, "0|-?0\\.[0-9]*[1-9]|-?[1-9][0-9]*\\.[0-9]*[1-9]|-?[1-9][0-9]*"));

    private static TokenRule rule(TokenType type, String regex) {
        return new TokenRule(type, Pattern.compile(regex));
    }

    public List<Token> tokenize(String source) {
        String normalized = normalize(source);
        String[] chunks = normalized.split(" ");

        List<Token> tokens = new ArrayList<>();
        int position = 0;
        for (String chunk : chunks) {
            if (chunk.isEmpty()) {
                continue;
            }
            tokens.add(matchChunk(chunk, position));
            position++;
        }
        return tokens;
    }

    //A trailing "$" marks end-of-file per grammar rule 0 (SPL_PROG -> P $).
    private String normalize(String source) {
        String withoutNewlines = source.replace("\r\n", " ")
                .replace('\r', ' ')
                .replace('\n', ' ');
        String collapsed = withoutNewlines.trim().replaceAll(" +", " ");
        return collapsed.isEmpty() ? "$" : collapsed + " $";
    }

    private Token matchChunk(String chunk, int position) {
        for (TokenRule rule : RULES) {
            if (rule.pattern().matcher(chunk).matches()) {
                return new Token(rule.type(), chunk, position);
            }
        }
        throw new LexerException(chunk, position);
    }
}
