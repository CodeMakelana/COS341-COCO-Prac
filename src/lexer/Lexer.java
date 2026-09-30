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
        String[] lines = source.split("\r\n|\r|\n", -1);

        List<Token> tokens = new ArrayList<>();
        int position = 0;
        for (int i = 0; i < lines.length; i++) {
            for (String chunk : lines[i].split(" ")) {
                if (chunk.isEmpty()) {
                    continue;
                }
                tokens.add(matchChunk(chunk, position, i + 1));
                position++;
            }
        }

        //The "$" of rule 0 (SPL_PROG -> P $) is a meta symbol, never part of the
        //source, so the end-of-file token is added here instead of being read.
        int lastLine = tokens.isEmpty() ? 1 : tokens.get(tokens.size() - 1).line();
        tokens.add(new Token(TokenType.EOF, "$", position, lastLine));
        return tokens;
    }

    private Token matchChunk(String chunk, int position, int line) {
        for (TokenRule rule : RULES) {
            if (rule.pattern().matcher(chunk).matches()) {
                return new Token(rule.type(), chunk, position, line);
            }
        }
        throw new LexerException(chunk, position, line);
    }
}
