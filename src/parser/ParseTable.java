package parser;

import lexer.TokenType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ParseTable {

    private ParseTable() {
    }

    /**
     * One reported LL(1) conflict: two productions of the same nonterminal
     * whose PREDICT sets both contain lookahead token 'token'.
     */
    public record Conflict(Nonterminal nonterminal, TokenType token, Production first, Production second) {
        @Override
        public String toString() {
            return nonterminal + " on lookahead " + token + ":  ["
                    + first.label() + "]  vs  [" + second.label() + "]";
        }
    }

    //PREDICT(A->alpha)=FIRST(alpha) UNION(FOLLOW(A),if alpha is nullable)
    public static Map<Production, Set<TokenType>> computePredictSets(GrammarAnalyzer.Result r) {
        Map<Production, Set<TokenType>> predict = new LinkedHashMap<>();
        for (Production prod : Grammar.PRODUCTIONS) {
            Set<TokenType> set = EnumSet.noneOf(TokenType.class);
            set.addAll(GrammarAnalyzer.firstOf(prod.rhs(), r.nullable(), r.first()));
            if (GrammarAnalyzer.isSequenceNullable(prod.rhs(), r.nullable())) {
                set.addAll(r.follow().get(prod.lhs()));
            }
            predict.put(prod, set);
        }
        return predict;
    }

    public static List<Conflict> findConflicts(Map<Production, Set<TokenType>> predict) {
        List<Conflict> conflicts = new ArrayList<>();
        for (Nonterminal nt : Nonterminal.values()) {
            List<Production> prods = Grammar.productionsFor(nt);
            for (int i = 0; i < prods.size(); i++) {
                for (int j = i + 1; j < prods.size(); j++) {
                    Set<TokenType> a = predict.get(prods.get(i));
                    Set<TokenType> b = predict.get(prods.get(j));
                    for (TokenType token : a) {
                        if (b.contains(token)) {
                            conflicts.add(new Conflict(nt, token, prods.get(i), prods.get(j)));
                        }
                    }
                }
            }
        }
        return conflicts;
    }

    public static Map<Nonterminal, Map<TokenType, Production>> build(Map<Production, Set<TokenType>> predict) {
        Map<Nonterminal, Map<TokenType, Production>> table = new EnumMap<>(Nonterminal.class);
        for (Nonterminal nt : Nonterminal.values()) {
            table.put(nt, new EnumMap<>(TokenType.class));
        }
        for (Production prod : Grammar.PRODUCTIONS) {
            Map<TokenType, Production> row = table.get(prod.lhs());
            for (TokenType token : predict.get(prod)) {
                Production existing = row.put(token, prod);
                if (existing != null && existing != prod) {
                    throw new IllegalStateException(
                            "table[" + prod.lhs() + "][" + token + "] claimed by both ["
                                    + existing.label() + "] and [" + prod.label() + "]");
                }
            }
        }
        return table;
    }

    public static Map<Nonterminal, Map<TokenType, Production>> buildOrThrow() {
        GrammarAnalyzer.Result r = GrammarAnalyzer.analyze();
        Map<Production, Set<TokenType>> predict = computePredictSets(r);
        List<Conflict> conflicts = findConflicts(predict);
        if (!conflicts.isEmpty()) {
            StringBuilder sb = new StringBuilder("Grammar is NOT LL(1) - " + conflicts.size() + " conflict(s):\n");
            for (Conflict c : conflicts) {
                sb.append("  ").append(c).append('\n');
            }
            throw new IllegalStateException(sb.toString());
        }
        return build(predict);
    }
}