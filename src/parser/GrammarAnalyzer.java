package parser;

import lexer.TokenType;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class GrammarAnalyzer {

    private GrammarAnalyzer() {}

    //NULLABLE(N)=true  iff  N can derive the empty string.
    public static Map<Nonterminal, Boolean> computeNullable() {
        Map<Nonterminal, Boolean> nullable = new EnumMap<>(Nonterminal.class);
        for (Nonterminal nt : Nonterminal.values()) {
            nullable.put(nt, false);
        }

        boolean changed = true;
        while (changed) {
            changed = false;
            for (Production prod : Grammar.PRODUCTIONS) {
                if (nullable.get(prod.lhs())) {
                    continue;
                }
                if (isSequenceNullable(prod.rhs(), nullable)) {
                    nullable.put(prod.lhs(), true);
                    changed = true;
                }
            }
        }
        return nullable;
    }

    /** True if every symbol in seq is a nullable nonterminal (or seq is empty). */
    public static boolean isSequenceNullable(List<Object> seq, Map<Nonterminal, Boolean> nullable) {
        for (Object symbol : seq) {
            if (symbol instanceof TokenType) {
                return false;
            }
            if (symbol instanceof Nonterminal nt && !nullable.get(nt)) {
                return false;
            }
        }
        return true;
    }

    //FIRST(N) = set of terminals that can start a string derived from N.
    public static Map<Nonterminal, Set<TokenType>> computeFirst(Map<Nonterminal, Boolean> nullable) {
        Map<Nonterminal, Set<TokenType>> first = new EnumMap<>(Nonterminal.class);
        for (Nonterminal nt : Nonterminal.values()) {
            first.put(nt, EnumSet.noneOf(TokenType.class));
        }

        boolean changed = true;
        while (changed) {
            changed = false;
            for (Production prod : Grammar.PRODUCTIONS) {
                Set<TokenType> target = first.get(prod.lhs());
                int before = target.size();
                target.addAll(firstOf(prod.rhs(), nullable, first));
                if (target.size() != before) {
                    changed = true;
                }
            }
        }
        return first;
    }

    ///FIRST of an arbitrary symbol sequence
    public static Set<TokenType> firstOf(List<Object> seq, Map<Nonterminal, Boolean> nullable,
                                          Map<Nonterminal, Set<TokenType>> first) {
        Set<TokenType> result = EnumSet.noneOf(TokenType.class);
        for (Object symbol : seq) {
            if (symbol instanceof TokenType tt) {
                result.add(tt);
                return result;
            }
            Nonterminal nt = (Nonterminal) symbol;
            result.addAll(first.get(nt));
            if (!nullable.get(nt)) {
                return result;
            }
        }
        return result; 
    }

    //FOLLOW(N)
    public static Map<Nonterminal, Set<TokenType>> computeFollow(Map<Nonterminal, Boolean> nullable,
                                                                   Map<Nonterminal, Set<TokenType>> first) {
        Map<Nonterminal, Set<TokenType>> follow = new EnumMap<>(Nonterminal.class);
        for (Nonterminal nt : Nonterminal.values()) {
            follow.put(nt, EnumSet.noneOf(TokenType.class));
        }
        
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Production prod : Grammar.PRODUCTIONS) {
                List<Object> rhs = prod.rhs();
                for (int i = 0; i < rhs.size(); i++) {
                    if (!(rhs.get(i) instanceof Nonterminal b)) {
                        continue;
                    }
                    List<Object> beta = rhs.subList(i + 1, rhs.size());
                    Set<TokenType> target = follow.get(b);
                    int before = target.size();

                    target.addAll(firstOf(beta, nullable, first));
                    if (isSequenceNullable(beta, nullable)) {
                        target.addAll(follow.get(prod.lhs()));
                    }

                    if (target.size() != before) {
                        changed = true;
                    }
                }
            }
        }
        return follow;
    }

    public record Result(Map<Nonterminal, Boolean> nullable,
                          Map<Nonterminal, Set<TokenType>> first,
                          Map<Nonterminal, Set<TokenType>> follow) {
    }

    public static Result analyze() {
        Map<Nonterminal, Boolean> nullable = computeNullable();
        Map<Nonterminal, Set<TokenType>> first = computeFirst(nullable);
        Map<Nonterminal, Set<TokenType>> follow = computeFollow(nullable, first);
        return new Result(nullable, first, follow);
    }
}