package parser;

import lexer.Lexer;
import lexer.LexerException;
import lexer.Token;
import lexer.TokenType;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;

import tree.Node;
public class Parser {

    public static class SyntaxError extends RuntimeException {
        private final Token token;

        public SyntaxError(String message, Token token) {
            super(message);
            this.token = token;
        }

        /** the token at which the error was detected */
        public Token token() {
            return token;
        }
    }

    private final Map<Nonterminal, Map<TokenType, Production>> table;

    public Parser() {
        this.table = ParseTable.buildOrThrow(); //throws if the grammar isn't actually LL(1)
    }

    /** Returns normally if tokens form a valid SPL_PROG; throws SyntaxError otherwise. */
    public Node recognize(List<Token> tokens) {
        Deque<StackEntry> stack = new ArrayDeque<>();
        stack.push(new StackEntry(Nonterminal.SPL_PROG, null));

        int pos = 0;
        while (!stack.isEmpty()) {
            StackEntry entry = stack.pop();
            Object top = entry.symbol();
            Node parent = entry.parent();

            if (top instanceof TokenType expected) {
                if (pos >= tokens.size()) {
                    throw error(tokens.get(tokens.size() - 1), "expected " + expected.display()
                            + " but the input ended.", ErrorHints.forExpected(expected, contextOf(parent)));
                }
                Token actual = tokens.get(pos);
                if (actual.type() != expected) {
                    throw error(actual, "expected " + expected.display() + " but " + found(actual) + ".",
                            ErrorHints.forExpected(expected, contextOf(parent)));
                }
                pos++;
                //the $ of rule 0 is a meta symbol that was never "eaten" from SPL.txt,
                //so it gets no leaf in the tree
                if (expected == TokenType.EOF) {
                    continue;
                }
                Node leaf = new Node(nextId++, actual.lexeme(), parent, actual.line());
                if(parent != null){
                    parent.addChild(leaf);
                }
                continue;
            }

            Nonterminal nt = (Nonterminal) top;
            if (pos >= tokens.size()) {
                throw error(tokens.get(tokens.size() - 1), "the input ended while reading "
                        + ErrorHints.describe(nt) + ".", ErrorHints.forNonterminal(nt));
            }
            Token actual = tokens.get(pos);
            Production prod = table.get(nt).get(actual.type());
            if (prod == null) {
                StringBuilder options = new StringBuilder();
                for (TokenType t : table.get(nt).keySet()) {
                    options.append(options.length() == 0 ? "" : ", ").append(t.display());
                }
                throw error(actual, "unexpected " + (actual.type() == TokenType.EOF
                                ? "end of the file" : "'" + actual.lexeme() + "'")
                                + " while reading " + ErrorHints.describe(nt) + ".\n"
                                + "  Expected one of: " + options + ".",
                        ErrorHints.forNonterminal(nt));
            }

            Node current = new Node(nextId++, nt.name(), parent);
            if(parent != null){
                parent.addChild(current);
            }else{
                root = current;
            }
            
            List<Object> rhs = prod.rhs();
            for (int i = rhs.size() - 1; i >= 0; i--) {
                stack.push(new StackEntry(rhs.get(i), current));
            }
        }

        if (pos != tokens.size()) {
            Token leftover = tokens.get(pos);
            throw error(leftover, "unexpected extra input '" + leftover.lexeme() + "'.",
                    ErrorHints.forExpected(TokenType.EOF, Nonterminal.SPL_PROG));
        }
        return root;
    }

    private static SyntaxError error(Token at, String problem, String hint) {
        String where = at.type() == TokenType.EOF
                ? "at the end of the file (line " + at.line() + ")"
                : "on line " + at.line() + " near '" + at.lexeme() + "'";
        return new SyntaxError("Syntax error " + where + ":\n  " + problem + "\n  Hint: " + hint, at);
    }

    private static String found(Token t) {
        return t.type() == TokenType.EOF ? "reached the end of the file" : "found '" + t.lexeme() + "'";
    }

    private static Nonterminal contextOf(Node parent) {
        return parent == null ? Nonterminal.SPL_PROG : Nonterminal.valueOf(parent.getLabel());
    }

    //Nomzi
    private record StackEntry(Object symbol, Node parent){}
    private int nextId = 0;
    Node root = null;
}

   