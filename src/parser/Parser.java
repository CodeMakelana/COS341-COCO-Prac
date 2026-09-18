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
        public SyntaxError(String message) {
            super(message);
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
                    throw new SyntaxError("Syntax error: input ended early, expected " + expected);
                }
                Token actual = tokens.get(pos);
                if (actual.type() != expected) {
                    throw new SyntaxError("Syntax error at token #" + actual.position()
                            + ": expected " + expected + " but found " + actual.type()
                            + " ('" + actual.lexeme() + "')");
                }
                pos++;
                Node leaf = new Node(nextId++, actual.lexeme(), parent);
                if(parent != null){
                    parent.addChild(leaf);
                }
                continue;
            }

            Nonterminal nt = (Nonterminal) top;
            if (pos >= tokens.size()) {
                throw new SyntaxError("Syntax error: input ended early while parsing " + nt);
            }
            Token actual = tokens.get(pos);
            Production prod = table.get(nt).get(actual.type());
            if (prod == null) {
                throw new SyntaxError("Syntax error at token #" + actual.position()
                        + ": unexpected " + actual.type() + " ('" + actual.lexeme()
                        + "') while parsing " + nt + ". Expected one of: " + table.get(nt).keySet());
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
            throw new SyntaxError("Syntax error: unexpected extra input starting at token #"
                    + leftover.position() + " ('" + leftover.lexeme() + "')");
        }
        return root;
    }

    //Nomzi
    private record StackEntry(Object symbol, Node parent){}
    private int nextId = 0;
    Node root = null;
}

   