package parser;

import lexer.TokenType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static parser.Nonterminal.*;
import static lexer.TokenType.*;

/**
 * the left-factored SPL grammar as data, so Nullable/FIRST/FOLLOW/PREDICT
 * can be computed generically instead of being hard-coded per rule.
 *
 * two differences from Prof.G'sgrammar, both to make the
 * grammar LL(1):
 *   -INSTR->ASSIGN|CALL  becomes   INSTR->NAME INSTR_TAIL
 *                                        INSTR_TAIL -> = TERM | ( INPUT )
 *   -TERM->NAME|CALL   becomes   TERM->NAME TERM_TAIL
 *                                        TERM_TAIL->(INPUT) | epsilon
 * the ASSIGN/CALL nonterminals themselves are not parsed directly; the
 * tree-builder reconstructs an ASSIGN or CALL node depending on which
 * alternative of the *_TAIL nonterminal matched, so tree.xml still uses
 * spls original nonterminal names.
 */
public final class Grammar {

    private Grammar() {
    }

    private static Production p(Nonterminal lhs, String label, Object... rhs) {
        return new Production(lhs, List.of(rhs), label);
    }

    private static Production epsilon(Nonterminal lhs, String label) {
        return new Production(lhs, List.of(), label);
    }

    public static final List<Production> PRODUCTIONS = List.of(
            // Rule 0
            p(SPL_PROG, "spl-prog", P, EOF),

            // P -> V_DECL : F_DECL : ALGO
            p(P, "p", V_DECL, COLON, F_DECL, COLON, ALGO),

            // V_DECL -> epsilon | NAME V_DECL
            epsilon(V_DECL, "vdecl-empty"),
            p(V_DECL, "vdecl-more", NAME, V_DECL),

            // F_DECL -> epsilon | F_TYPE F_DECL
            epsilon(F_DECL, "fdecl-empty"),
            p(F_DECL, "fdecl-more", F_TYPE, F_DECL),

            // F_TYPE -> void NAME ( V_DECL ) { P return }
            p(F_TYPE, "ftype-void", VOID, NAME, LPAREN, V_DECL, RPAREN, LBRACE, P, RETURN, RBRACE),
            // F_TYPE -> num NAME ( V_DECL ) { P return ( TERM ) }
            p(F_TYPE, "ftype-num", NUM_KW, NAME, LPAREN, V_DECL, RPAREN, LBRACE, P, RETURN, LPAREN, TERM, RPAREN, RBRACE),

            // ALGO -> epsilon | INSTR ; ALGO
            epsilon(ALGO, "algo-empty"),
            p(ALGO, "algo-more", INSTR, SEMI, ALGO),

            // OUTP -> ( TERM ) | STRING
            p(OUTP, "outp-term", LPAREN, TERM, RPAREN),
            p(OUTP, "outp-string", STRING),

            // INSTR -> print OUTP | nop | comment STRING | NAME INSTR_TAIL | BRANCH | LOOP
            p(INSTR, "instr-print", PRINT, OUTP),
            p(INSTR, "instr-nop", NOP),
            p(INSTR, "instr-comment", COMMENT, STRING),
            p(INSTR, "instr-name", NAME, INSTR_TAIL),
            p(INSTR, "instr-branch", BRANCH),
            p(INSTR, "instr-loop", LOOP),

            // INSTR_TAIL -> = TERM   (reconstruct ASSIGN)  |  ( INPUT )   (reconstruct CALL)
            p(INSTR_TAIL, "instrtail-assign", ASSIGN, TERM),
            p(INSTR_TAIL, "instrtail-call", LPAREN, INPUT, RPAREN),

            // INPUT -> epsilon | TERM INPUT
            epsilon(INPUT, "input-empty"),
            p(INPUT, "input-more", TERM, INPUT),

            // TERM -> NAME TERM_TAIL | NUM | mod(..) | add(..) | sub(..) | mul(..) | div(..) | neg(..)
            p(TERM, "term-name", NAME, TERM_TAIL),
            p(TERM, "term-num", NUM),
            p(TERM, "term-mod", MOD, LPAREN, TERM, TERM, RPAREN),
            p(TERM, "term-add", ADD, LPAREN, TERM, TERM, RPAREN),
            p(TERM, "term-sub", SUB, LPAREN, TERM, TERM, RPAREN),
            p(TERM, "term-mul", MUL, LPAREN, TERM, TERM, RPAREN),
            p(TERM, "term-div", DIV, LPAREN, TERM, TERM, RPAREN),
            p(TERM, "term-neg", NEG, LPAREN, TERM, RPAREN),

            //TERM_TAIL -> epsilon (plain NAME) |( INPUT )   (reconstruct CALL)
            epsilon(TERM_TAIL, "termtail-empty"),
            p(TERM_TAIL, "termtail-call", LPAREN, INPUT, RPAREN),

            //BRANCH -> if BOOL then { ALGO } else { ALGO }
            p(BRANCH, "branch", IF, BOOL, THEN, LBRACE, ALGO, RBRACE, ELSE, LBRACE, ALGO, RBRACE),

            //BOOL -> not(BOOL) | and(BOOL BOOL) | or(BOOL BOOL) | eq(TERM TERM) | larger(TERM TERM) | lesser(TERM TERM)
            p(BOOL, "bool-not", NOT, LPAREN, BOOL, RPAREN),
            p(BOOL, "bool-and", AND, LPAREN, BOOL, BOOL, RPAREN),
            p(BOOL, "bool-or", OR, LPAREN, BOOL, BOOL, RPAREN),
            p(BOOL, "bool-eq", EQ, LPAREN, TERM, TERM, RPAREN),
            p(BOOL, "bool-larger", LARGER, LPAREN, TERM, TERM, RPAREN),
            p(BOOL, "bool-lesser", LESSER, LPAREN, TERM, TERM, RPAREN),

            // LOOP -> COND BOOL do { ALGO }  |  do { ALGO } COND BOOL
            p(LOOP, "loop-pre", COND, BOOL, DO, LBRACE, ALGO, RBRACE),
            p(LOOP, "loop-post", DO, LBRACE, ALGO, RBRACE, COND, BOOL),

            // COND -> while | until
            p(COND, "cond-while", WHILE),
            p(COND, "cond-until", UNTIL)
    );

    //All productions grouped by their left-hand-side nonterminalin declaration orde
    public static final Map<Nonterminal, List<Production>> BY_LHS = groupByLhs();

    private static Map<Nonterminal, List<Production>> groupByLhs() {
        Map<Nonterminal, List<Production>> map = new EnumMap<>(Nonterminal.class);
        for (Nonterminal nt : Nonterminal.values()) {
            map.put(nt, new ArrayList<>());
        }
        for (Production prod : PRODUCTIONS) {
            map.get(prod.lhs()).add(prod);
        }
        for (Nonterminal nt : Nonterminal.values()) {
            map.put(nt, Collections.unmodifiableList(map.get(nt)));
        }
        return Collections.unmodifiableMap(map);
    }

    public static List<Production> productionsFor(Nonterminal nt) {
        return BY_LHS.get(nt);
    }
}