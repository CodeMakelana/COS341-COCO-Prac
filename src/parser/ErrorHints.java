package parser;

import lexer.TokenType;

/**
 * plain-language wording for syntax errors, so a message never mentions
 * parser internals such as INSTR_TAIL or RPAREN.
 */
final class ErrorHints {

    private ErrorHints() {
    }

    private static final String PROGRAM_SHAPE =
            "a program (and every function body) has the form  variables : functions : algorithm."
            + " Both ':' are required, even when a section is empty (the smallest program is ': :').";

    private static final String INSTRUCTION_START =
            "an instruction starts with print, nop, comment, if, while, until, do, or a #name,"
            + " and every instruction is followed by ';'.";

    /** what the parser was reading, in words */
    static String describe(Nonterminal nt) {
        return switch (nt) {
            case SPL_PROG -> "the program";
            case P -> "a program body (variables : functions : algorithm)";
            case V_DECL -> "a list of variable names";
            case F_DECL -> "the function declarations";
            case F_TYPE -> "a function declaration";
            case ALGO -> "the list of instructions";
            case OUTP -> "what print should output";
            case INSTR -> "an instruction";
            case INSTR_TAIL -> "an assignment or function call";
            case INPUT -> "the arguments of a function call";
            case TERM, TERM_TAIL -> "a term";
            case BRANCH -> "an if-then-else";
            case BOOL -> "a condition";
            case LOOP -> "a loop";
            case COND -> "the loop keyword";
        };
    }

    /** hint for: no production of nt starts with the current token */
    static String forNonterminal(Nonterminal nt) {
        return switch (nt) {
            case SPL_PROG, P -> PROGRAM_SHAPE;
            case V_DECL -> "variables are listed as #names separated by blanks; the list ends with ':'"
                    + " (or with ')' for function parameters).";
            case F_DECL -> "functions are declared with 'void' or 'num', and the function section ends with ':'."
                    + " Did you forget the second ':' before the algorithm?";
            case F_TYPE -> "a function declaration starts with 'void' or 'num'.";
            case ALGO, INSTR -> INSTRUCTION_START;
            case OUTP -> "print must be followed by a string such as \"hi\" or by ( term ), e.g. print ( #x ).";
            case INSTR_TAIL -> "after a #name at the start of an instruction, write '=' for an assignment"
                    + " (#x = 5) or '(' for a function call (#f ( 5 )).";
            case INPUT -> "function arguments are terms separated by blanks, closed by ')'.";
            case TERM -> "a term is a #name, a number, a call #f ( ... ), or mod/add/sub/mul/div ( term term )"
                    + " or neg ( term ). Operators come before their arguments, e.g. add ( #x 1 ).";
            case TERM_TAIL -> "did you forget ';' at the end of the instruction, or a ')' to close a bracket?";
            case BRANCH -> "an if is written  if condition then { ... } else { ... }";
            case BOOL -> "a condition is not ( condition ), and/or ( condition condition ), or"
                    + " eq/larger/lesser ( term term ). There are no extra brackets around it:"
                    + " write  if eq ( #x 1 ) then  and not  if ( eq ( #x 1 ) ) then.";
            case LOOP -> "a loop is  while/until condition do { ... }  or  do { ... } while/until condition";
            case COND -> "a do { ... } loop must end with 'while' or 'until' and a condition,"
                    + " e.g. do { ... } until eq ( #x 0 ) ;";
        };
    }

    /** hint for: the grammar required token 'expected' while reading 'context' */
    static String forExpected(TokenType expected, Nonterminal context) {
        return switch (expected) {
            case SEMI -> "every instruction must be followed by ';'. Did you forget ';' after the previous instruction?";
            case COLON -> PROGRAM_SHAPE;
            case LPAREN -> switch (context) {
                case TERM -> "operators are written before their arguments, in brackets: add ( #x 1 ), neg ( #x ).";
                case BOOL -> "not/and/or/eq/larger/lesser must be followed by ( ... ), e.g. eq ( #x 1 ).";
                case F_TYPE -> "a function name is followed by ( parameters ), even when there are none:"
                        + " void #f ( ) { ... }. In a num function, return is written return ( term ).";
                default -> "an opening '(' is required here.";
            };
            case RPAREN -> switch (context) {
                case F_TYPE -> "function parameters are #names only, separated by blanks, closed by ')'.";
                case TERM, BOOL -> "check that every '(' has a matching ')'. add/sub/mul/div/mod/eq/larger/lesser"
                        + "/and/or take exactly two arguments, neg/not take exactly one.";
                default -> "check that every '(' has a matching ')'.";
            };
            case LBRACE -> "blocks are written in braces: then { ... } else { ... }, do { ... }, and function"
                    + " bodies { ... }.";
            case RBRACE -> switch (context) {
                case F_TYPE -> "a function body ends with 'return' (void) or 'return ( term )' (num),"
                        + " directly followed by '}'.";
                default -> "every '{' needs a matching '}', and the last instruction inside must end with ';'.";
            };
            case RETURN -> "a function body must end with 'return' (void function) or 'return ( term )'"
                    + " (num function), just before its closing '}'.";
            case THEN -> "an if needs 'then' after its condition: if eq ( #x 1 ) then { ... } else { ... }";
            case ELSE -> "every if needs an else-part in SPL. For an empty else, write else { nop ; }";
            case DO -> "a while/until loop is written  while condition do { ... }";
            case NAME -> "a #name is required here, e.g. a function name after 'void' or 'num'.";
            case STRING -> "comment must be followed by a string such as \"note\" (no spaces inside).";
            case EOF -> "the program is already complete at this point, but more input follows."
                    + " Check for an extra '}' or text after the algorithm.";
            default -> "the token " + expected.display() + " is required here.";
        };
    }
}
