package codegen;

import java.util.List;

import semantic.SymbolTable;
import tree.Node;

/** project 3a: generates the target code for the main ALGO, "in the spirit of" Chapter 6 */
public final class CodeGenerator {

    /** thrown for function calls: they belong to part 3b */
    public static final class NotImplementedYet extends RuntimeException {
        public NotImplementedYet(String m) { super(m); }
    }

    private final String typ;                 // "int" or "float", decided by the type checker
    private final SymbolTable table;
    private final StringBuilder out = new StringBuilder();
    private int nextTemp = 1;
    private int nextLabel = 1;

    private CodeGenerator(SymbolTable table) {
        this.table = table;
        this.typ = table.numberType().cType();
    }

    /** P = [V_DECL, :, F_DECL, :, ALGO]; 3a only translates the ALGO of the main P */
    public static String generate(Node splProg, SymbolTable table) {
        CodeGenerator g = new CodeGenerator(table);
        g.algo(splProg.getChildren().get(0).getChildren().get(4));
        return g.out.toString();
    }

    // ---------- helpers ----------

    private void line(String s) { out.append(s).append('\n'); }

    /** new temp. Prefix t, because ScopeAnalyzer already uses v<n> for user names */
    private String temp() {
        String t = "t" + nextTemp++;
        line(typ + " " + t + ";");
        return t;
    }

    private String newLabel() { return "L" + nextLabel++; }

    /** a C label must be followed by a statement, so we add an empty one */
    private void placeLabel(String l, String comment) { line(l + ": ; /* " + comment + " */"); }

    private static String unquote(String s) {
        return s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"") ? s.substring(1, s.length() - 1) : s;
    }

    private String renamed(Node nameLeaf) { return table.get(nameLeaf.getId()).newName(); }

    // ---------- ALGO / INSTR ----------

    // ALGO -> epsilon | INSTR ; ALGO
    private void algo(Node a) {
        while (!a.isLeaf()) {
            instr(a.getChildren().get(0));
            a = a.getChildren().get(2);
        }
    }

    private void instr(Node instr) {
        List<Node> k = instr.getChildren();
        Node first = k.get(0);
        switch (first.getLabel()) {
            case "print": print(k.get(1)); break;
            case "nop": line("/* nop */"); break;
            case "comment": line("/* " + unquote(k.get(1).getLabel()) + " */"); break;
            case "ASSIGN": assign(first); break;
            case "BRANCH": branch(first); break;
            case "LOOP": loop(first); break;
            case "CALL": throw callNotYet(first);
            default: throw new IllegalStateException("unexpected INSTR child " + first.getLabel());
        }
    }

    private NotImplementedYet callNotYet(Node call) {
        Node name = call.getChildren().get(0);
        return new NotImplementedYet("The function call to " + name.getLabel() + " (line " + name.getLine()
                + ") cannot be translated yet: function calls belong to part 3b.");
    }

    // OUTP -> STRING | ( TERM )
    private void print(Node outp) {
        List<Node> k = outp.getChildren();
        if (k.size() == 1) {
            line("std::cout << \"" + unquote(k.get(0).getLabel()) + "\";");
        } else {
            String v = temp();
            term(k.get(1), v);
            line("std::cout << " + v + ";");
        }
    }

    // ASSIGN -> NAME = TERM
    private void assign(Node assign) {
        List<Node> k = assign.getChildren();
        String v = temp();
        term(k.get(2), v);
        line(renamed(k.get(0)) + " = " + v + ";");
    }

    // ---------- TERM (Fig. 6.3 style: the result goes into the variable 'res') ----------

    private void term(Node term, String res) {
        List<Node> k = term.getChildren();
        Node first = k.get(0);
        if (k.size() == 1) {
            String l = first.getLabel();
            if (l.equals("CALL")) {
                throw callNotYet(first);
            } else if (l.startsWith("#")) {
                line(res + " = " + renamed(first) + ";");
            } else {
                line(res + " = " + l + ";");     // NUM stays the same
            }
            return;
        }
        String op = first.getLabel();
        if (op.equals("neg")) {
            String t = temp();
            term(k.get(2), t);
            line(res + " = -" + t + ";");
            return;
        }
        String c;
        switch (op) {
            case "mod": c = "%"; break;
            case "div": c = "/"; break;
            case "add": c = "+"; break;
            case "sub": c = "-"; break;
            case "mul": c = "*"; break;
            default: throw new IllegalStateException("unexpected TERM operator " + op);
        }
        String t1 = temp();
        String t2 = temp();
        term(k.get(2), t1);
        term(k.get(3), t2);
        line(res + " = " + t1 + " " + c + " " + t2 + ";");
    }

    // ---------- BOOL ----------

    /**
     * emits code that jumps to 'label' when the BOOL has the value 'whenTrue',
     * and otherwise FALLS THROUGH to the next line (no ELSE, no boolean operators).
     * 'not' just flips whenTrue, which is the spec's "swap the labels" idea.
     */
    private void jump(Node bool, String label, boolean whenTrue) {
        List<Node> k = bool.getChildren();
        String op = k.get(0).getLabel();
        switch (op) {
            case "not":
                jump(k.get(2), label, !whenTrue);
                return;
            case "and":
            case "or": {
                Node b1 = k.get(2), b2 = k.get(3);
                boolean isAnd = op.equals("and");
                if (isAnd != whenTrue) {
                    // and-is-false / or-is-true: either operand alone decides
                    jump(b1, label, whenTrue);
                    jump(b2, label, whenTrue);
                } else {
                    // and-is-true / or-is-false: both operands must decide; skip if the first one fails
                    String skip = newLabel();
                    jump(b1, skip, !whenTrue);
                    jump(b2, label, whenTrue);
                    placeLabel(skip, "skip");
                }
                return;
            }
            default: {
                String x = temp();
                String y = temp();
                term(k.get(2), x);
                term(k.get(3), y);
                String rel;
                switch (op) {
                    case "eq": rel = whenTrue ? "==" : "!="; break;
                    case "larger": rel = whenTrue ? ">" : "<="; break;
                    case "lesser": rel = whenTrue ? "<" : ">="; break;
                    default: throw new IllegalStateException("unexpected BOOL operator " + op);
                }
                line("if ( " + x + " " + rel + " " + y + " ) goto " + label + ";");
            }
        }
    }

    // ---------- BRANCH / LOOP ----------

    // BRANCH -> if BOOL then { ALGO } else { ALGO }   (indices: 1, 4, 8)
    private void branch(Node branch) {
        List<Node> k = branch.getChildren();
        String la = newLabel(), lb = newLabel(), lc = newLabel();
        line("/* if */");
        jump(k.get(1), la, true);          // true -> then-code
        placeLabel(lb, "else");            // false falls through to here
        algo(k.get(8));
        line("goto " + lc + ";");
        placeLabel(la, "then");
        algo(k.get(4));
        placeLabel(lc, "continue");
    }

    // LOOP -> COND BOOL do { ALGO } | do { ALGO } COND BOOL
    private void loop(Node loop) {
        List<Node> k = loop.getChildren();
        boolean pre = k.get(0).getLabel().equals("COND");
        Node cond = pre ? k.get(0) : k.get(4);
        Node bool = pre ? k.get(1) : k.get(5);
        Node body = pre ? k.get(4) : k.get(2);
        boolean isWhile = cond.getChildren().get(0).getLabel().equals("while");

        if (pre) {
            String ls = newLabel(), le = newLabel();
            placeLabel(ls, isWhile ? "while" : "until");
            jump(bool, le, !isWhile);      // until: leave when true; while: leave when false
            line("/* do */");
            algo(body);
            line("goto " + ls + ";");
            placeLabel(le, "exit");
        } else {
            String ld = newLabel();
            placeLabel(ld, "do");
            algo(body);
            line(isWhile ? "/* while */" : "/* until */");
            jump(bool, ld, isWhile);       // while: repeat when true; until: repeat when false
            line("/* exit */");
        }
    }
}