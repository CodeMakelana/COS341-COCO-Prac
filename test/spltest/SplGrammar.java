package spltest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SplGrammar {

    private SplGrammar() {
    }

    public record Rule(int number, String lhs, List<String> rhs) {
        @Override
        public String toString() {
            return number + ". " + lhs + " -> " + (rhs.isEmpty() ? "ε" : String.join(" ", rhs));
        }
    }

    public static final String UDN = "<UDN>";
    public static final String NUM = "<NUM>";
    public static final String STRING = "<STRING>";
    public static final String EOF = "$";

    public static final List<Rule> RULES = List.of(
            r(0, "SPL_PROG", "P $"),
            r(1, "P", "V_DECL : F_DECL : ALGO"),
            r(2, "V_DECL", ""),
            r(3, "V_DECL", "<UDN> V_DECL"),
            r(4, "F_DECL", ""),
            r(5, "F_DECL", "F_TYPE F_DECL"),
            r(6, "F_TYPE", "void <UDN> ( V_DECL ) { P return }"),
            r(7, "F_TYPE", "num <UDN> ( V_DECL ) { P return ( TERM ) }"),
            r(8, "ALGO", ""),
            r(9, "ALGO", "INSTR ; ALGO"),
            r(10, "OUTP", "( TERM )"),
            r(11, "OUTP", "<STRING>"),
            r(12, "INSTR", "print OUTP"),
            r(13, "INSTR", "nop"),
            r(14, "INSTR", "comment <STRING>"),
            r(15, "INSTR", "ASSIGN"),
            r(16, "INSTR", "BRANCH"),
            r(17, "INSTR", "LOOP"),
            r(18, "INSTR", "CALL"),
            r(19, "CALL", "<UDN> ( INPUT )"),
            r(20, "INPUT", ""),
            r(21, "INPUT", "TERM INPUT"),
            r(22, "ASSIGN", "<UDN> = TERM"),
            r(23, "TERM", "<UDN>"),
            r(24, "TERM", "<NUM>"),
            r(25, "TERM", "CALL"),
            r(26, "TERM", "mod ( TERM TERM )"),
            r(27, "TERM", "add ( TERM TERM )"),
            r(28, "TERM", "sub ( TERM TERM )"),
            r(29, "TERM", "mul ( TERM TERM )"),
            r(30, "TERM", "div ( TERM TERM )"),
            r(31, "TERM", "neg ( TERM )"),
            r(32, "BRANCH", "if BOOL then { ALGO } else { ALGO }"),
            r(33, "BOOL", "not ( BOOL )"),
            r(34, "BOOL", "and ( BOOL BOOL )"),
            r(35, "BOOL", "or ( BOOL BOOL )"),
            r(36, "BOOL", "eq ( TERM TERM )"),
            r(37, "BOOL", "larger ( TERM TERM )"),
            r(38, "BOOL", "lesser ( TERM TERM )"),
            r(39, "LOOP", "COND BOOL do { ALGO }"),
            r(40, "LOOP", "do { ALGO } COND BOOL"),
            r(41, "COND", "while"),
            r(42, "COND", "until"));

    public static final String START = "SPL_PROG";

    public static final Map<String, List<Rule>> BY_LHS = groupByLhs();

    public static boolean isNonterminal(String symbol) {
        return BY_LHS.containsKey(symbol);
    }

    private static Rule r(int number, String lhs, String rhs) {
        return new Rule(number, lhs, rhs.isEmpty() ? List.of() : List.of(rhs.split(" ")));
    }

    private static Map<String, List<Rule>> groupByLhs() {
        Map<String, List<Rule>> map = new LinkedHashMap<>();
        for (Rule rule : RULES) {
            map.computeIfAbsent(rule.lhs(), k -> new ArrayList<>()).add(rule);
        }
        return map;
    }
}
