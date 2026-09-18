package parser;

import java.util.List;

/**
 * One grammar rule: lhs -> rhs.
 *
 * Each element of rhs is EITHER a lexer.TokenType (terminal) or a
 * Nonterminal (nonterminal) - checked with instanceof, not a shared
 * interface, so we don't have to touch the lexer package.
 *
 * rhs.isEmpty() represents an epsilon production (lhs -> ε).
 */
public record Production(Nonterminal lhs, List<Object> rhs, String label) {

    public boolean isEpsilon() {
        return rhs.isEmpty();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(lhs.name()).append(" -> ");
        if (isEpsilon()) {
            sb.append("epsilon");
        } else {
            for (Object symbol : rhs) {
                sb.append(symbolName(symbol)).append(' ');
            }
        }
        return sb.toString().trim() + "   [" + label + "]";
    }

    static String symbolName(Object symbol) {
        if (symbol instanceof Nonterminal nt) {
            return nt.name();
        } else if (symbol instanceof lexer.TokenType tt) {
            return tt.name();
        }
        throw new IllegalStateException("Grammar symbol must be a Nonterminal or a lexer.TokenType, got: " + symbol);
    }
}