package parser;

/**
 * The nonterminals of the LEFT-FACTORED SPL grammar.
 *
 * INSTR_TAIL and TERM_TAIL are NOT in Prof.G's original grammar — they exist
 * purely to resolve the two FIRST/FIRST conflicts (INSTR -> ASSIGN | CALL,
 * and TERM -> NAME | CALL both start with NAME). The original ASSIGN and
 * CALL nonterminals are folded into these tails during parsing; when the
 * tree gets built, the tree-builder must reconstruct ASSIGN / CALL nodes
 * from context (which alternative of the tail matched), so tree.xml still
 * reflects Prof.G's grammar, not our parsing-only rewrite.
 */
public enum Nonterminal {
    SPL_PROG,   //SPL_PROG -> P $                      
    P,          
    V_DECL,
    F_DECL,
    F_TYPE,
    ALGO,
    OUTP,
    INSTR,
    INSTR_TAIL, 
    INPUT,
    TERM,
    TERM_TAIL,  
    BRANCH,
    BOOL,
    LOOP,
    COND
}