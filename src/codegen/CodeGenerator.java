package codegen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import semantic.Symbol;
import semantic.SymbolTable;
import tree.Node;

/**
 * projects 3a + 3b: generates executable C++ "in the spirit of" Chapter 6,
 * with function calls translated by inlining (lecture L14, spec 3b).
 *
 * every call is inlined by translating the callee's body AGAIN at the call site,
 * so each copy gets fresh labels and temps from the global counters (no duplicate
 * labels when a function is called twice), and calls inside that body are inlined
 * by the same recursion. this terminates because 2a forbids recursive calls.
 */
public final class CodeGenerator {

    private final String typ;                 // "int" or "float", decided by the type checker
    private final SymbolTable table;
    private final Map<Integer, Node> nodesById = new HashMap<>();
    private final Map<String, String> returnVars = new HashMap<>(); // function new name -> r = f ++ n
    private StringBuilder out = new StringBuilder();
    private int nextTemp = 1;
    private int nextLabel = 1;
    private int nextParam = 1;
    private int nextReturn = 1;

    private CodeGenerator(SymbolTable table) {
        this.table = table;
        this.typ = table.numberType().cType();
    }

    // SPL_PROG -> P $ ;  P = [V_DECL, :, F_DECL, :, ALGO]
    public static String generate(Node splProg, SymbolTable table) {
        CodeGenerator g = new CodeGenerator(table);
        g.index(splProg);
        Node p = splProg.getChildren().get(0);

        g.line("/* begin of the non-executable code-mine for later inlining */");
        g.out.append(asLineComments(g.capture(() -> g.fDecl(p.getChildren().get(2)))));
        g.line("/* end of the non-executable code-mine */");
        g.line("/* begin of executable C code */");
        g.line("#include <iostream>");
        g.line("int main()");
        g.line("{");
        g.declarations(p.getChildren().get(0));
        g.algo(p.getChildren().get(4));
        g.line("std::cout << \"\\n\";"); //ends the output with a newline, so the shell prompt starts on its own line
        g.line("return 0; } /* end of executable C */");
        return g.out.toString();
    }

    // ---------- helpers ----------

    private void line(String s) { out.append(s).append('\n'); }

    /** runs a translation into a separate buffer and returns its text */
    private String capture(Runnable translation) {
        StringBuilder saved = out;
        out = new StringBuilder();
        translation.run();
        String text = out.toString();
        out = saved;
        return text;
    }

    /**
     * C comments do not nest, and the code mine contains comments of its own
     * (e.g. if-labels), so every line of the mine becomes a // comment instead
     */
    private static String asLineComments(String code) {
        StringBuilder sb = new StringBuilder();
        for (String l : code.split("\n")) {
            sb.append("// ").append(l).append('\n');
        }
        return sb.toString();
    }

    private void index(Node n) {
        nodesById.put(n.getId(), n);
        for (Node c : n.getChildren()) {
            index(c);
        }
    }

    /** new temp. Prefix t, because ScopeAnalyzer already uses v<n> for user names */
    private String temp() {
        String t = "t" + nextTemp++;
        line(typ + " " + t + ";");
        return t;
    }

    /** new variable that captures the value of one call argument (spec 3b: pN) */
    private String paramTemp() {
        String p = "p" + nextParam++;
        line(typ + " " + p + ";");
        return p;
    }

    /** r = f ++ n: the variable a num function's result is left in, one per function */
    private String returnVar(String function) {
        return returnVars.computeIfAbsent(function, f -> f + "r" + nextReturn++);
    }

    /** the name leaves of a V_DECL, in order */
    private static List<Node> names(Node vDecl) {
        List<Node> names = new ArrayList<>();
        for (Node v = vDecl; !v.isLeaf(); v = v.getChildren().get(1)) {
            names.add(v.getChildren().get(0));
        }
        return names;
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
        line("/* end */");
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
            case "CALL": inline(first, null); break; // 2b: an INSTR call is always a void procedure
            default: throw new IllegalStateException("unexpected INSTR child " + first.getLabel());
        }
    }

    // ---------- 3b: declarations, code mine, inlining ----------

    /**
     * the main V_DECL (spec: typ v ;), then every other variable and parameter of the
     * program, and the return variable of every num function. 2a gave each entity a
     * program-wide unique new name, so declaring each one once at the top of main is
     * enough, however often its function gets inlined
     */
    private void declarations(Node mainVDecl) {
        Set<String> declared = new LinkedHashSet<>();
        for (Node name : names(mainVDecl)) {
            declared.add(renamed(name));
        }
        for (Symbol s : table.entries().values()) {
            if (s.kind() == Symbol.Kind.FUNCTION) {
                Node fType = nodesById.get(s.declNodeId()).getParent();
                if (fType.getChildren().get(0).getLabel().equals("num")) {
                    declared.add(returnVar(s.newName()));
                }
            } else {
                declared.add(s.newName());
            }
        }
        for (String v : declared) {
            line(typ + " " + v + " ;");
        }
    }

    // F_DECL -> epsilon | F_TYPE F_DECL   (code mine only: never executed)
    private void fDecl(Node fDecl) {
        for (Node f = fDecl; !f.isLeaf(); f = f.getChildren().get(1)) {
            fType(f.getChildren().get(0));
        }
    }

    // F_TYPE -> void NAME ( V_DECL ) { P return } | num NAME ( V_DECL ) { P return ( TERM ) }
    private void fType(Node fType) {
        List<Node> k = fType.getChildren();
        String f = renamed(k.get(1));
        boolean isNum = k.get(0).getLabel().equals("num");
        String what = isNum ? "Function " : "void-procedure ";
        line("begin of code-mine for " + what + f);
        line("Parameters for inlining:");
        for (Node param : names(k.get(3))) {
            line(typ + " " + renamed(param) + " ;");
        }
        line("Body of the procedure:");
        Node body = k.get(6);
        for (Node local : names(body.getChildren().get(0))) {
            line(typ + " " + renamed(local) + " ;");
        }
        fDecl(body.getChildren().get(2)); // nested functions get their own code mine
        algo(body.getChildren().get(4));  // calls to them are inlined here already
        if (isNum) {
            String r = returnVar(f);
            term(k.get(9), r);
            line("end of code-mine for " + what + f);
            line("The result is found in the return value " + r);
        } else {
            line("end of code-mine for " + what + f);
        }
    }

    /**
     * CALL -> NAME ( INPUT ), translated by inlining (lecture L14):
     * capture each argument in a new pN, hand pN to the callee's parameter,
     * translate a fresh copy of the callee's body, and for a num function
     * copy its return value r into res (res is null for a void call)
     */
    private void inline(Node call, String res) {
        Node name = call.getChildren().get(0);
        String f = renamed(name);
        Node fType = nodesById.get(table.get(name.getId()).declNodeId()).getParent();
        List<Node> k = fType.getChildren();

        line("/* inline " + f + " */");
        List<String> captured = new ArrayList<>();
        for (Node in = call.getChildren().get(2); !in.isLeaf(); in = in.getChildren().get(1)) {
            String p = paramTemp();
            term(in.getChildren().get(0), p);
            captured.add(p);
        }
        //2b does not check argument counts, so only the pairs that exist are handed over
        List<Node> params = names(k.get(3));
        for (int i = 0; i < Math.min(captured.size(), params.size()); i++) {
            line(renamed(params.get(i)) + " = " + captured.get(i) + ";");
        }
        algo(k.get(6).getChildren().get(4));
        if (k.get(0).getLabel().equals("num")) {
            String r = returnVar(f);
            term(k.get(9), r);
            if (res != null) {
                line(res + " = " + r + ";");
            }
        }
        line("/* end of inline " + f + " */");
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
                inline(first, res);              // 2b: a TERM call is always a num function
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
                    case "eq": rel = "=="; break;
                    case "larger": rel = ">"; break;
                    case "lesser": rel = "<"; break;
                    default: throw new IllegalStateException("unexpected BOOL operator " + op);
                }
                if (whenTrue) {
                    line("if ( " + x + " " + rel + " " + y + " ) goto " + label + ";");
                } else {
                    // the target grammar only has == > <, so "jump when false" hops over a goto
                    String skip = newLabel();
                    line("if ( " + x + " " + rel + " " + y + " ) goto " + skip + ";");
                    line("goto " + label + ";");
                    placeLabel(skip, "skip");
                }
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