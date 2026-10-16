package semantic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import tree.Node;

/**
 * the tree crawler of project 2b: type analysis, run after ScopeAnalyzer
 * (so every name node already maps to a uniquely renamed Symbol).
 *
 * one check method per nonterminal, each returning the synthesised type of
 * its node, written to match the rule table of the 2b spec row by row.
 * a function's type is set only after its F_TYPE is "ok", exactly as the spec
 * says; one left-to-right pass is enough because a P's F_DECL is checked
 * before its ALGO, and 2a only lets an ALGO call functions of that F_DECL.
 *
 * argument counts are deliberately NOT checked: the spec's CALL/INPUT rules
 * only ask for numeric arguments, and no error may be emitted otherwise.
 */
public final class TypeChecker {

    static final String FLOAT_INT_CONFLICT = "A float-integer-conflict might perhaps be possible";

    private final SymbolTable table;
    private final Map<Integer, Type> nodeTypes = new HashMap<>();

    private TypeChecker(SymbolTable table) {
        this.table = table;
    }

    /**
     * fills the entity types into the symbol table and returns the type of
     * every nonterminal node (by node id); throws TypeError on the first violated rule.
     */
    public static Map<Integer, Type> check(Node splProg, SymbolTable table) {
        TypeChecker c = new TypeChecker(table);
        c.checkModDiv(splProg);
        Node p = splProg.getChildren().get(0);
        if (c.checkP(p) == Type.OK) {
            c.set(splProg, Type.OK);
        }
        return c.nodeTypes;
    }

    // ---- the "Important Advice": whole-tree rules, checked before any finer analysis ----

    private void checkModDiv(Node root) {
        List<Node> mods = new ArrayList<>();
        List<Node> divs = new ArrayList<>();
        List<Node> nums = new ArrayList<>();
        collect(root, mods, divs, nums);
        if (mods.isEmpty()) {
            //no mod: whole numbers suffice unless div or a decimal NUM needs reals
            boolean real = !divs.isEmpty() || nums.stream().anyMatch(n -> n.getLabel().contains("."));
            table.setNumberType(real ? NumberType.FLOAT : NumberType.INT);
            return;
        }
        if (!divs.isEmpty()) {
            throw new TypeError(FLOAT_INT_CONFLICT + ".\n"
                    + "  The program uses mod (line " + mods.get(0).getLine() + ", integers only) and div (line "
                    + divs.get(0).getLine() + ", floats only).\n"
                    + "  Hint: a program may use mod or div, but not both.");
        }
        for (Node num : nums) {
            if (num.getLabel().contains(".")) {
                throw new TypeError(num, "the number " + num.getLabel()
                        + " has a decimal point, but this program uses mod (line " + mods.get(0).getLine()
                        + "), so all numbers must be integers.",
                        "write it as a whole number, or do not use mod in this program.");
            }
        }
        table.setNumberType(NumberType.INT);
    }

    private static void collect(Node n, List<Node> mods, List<Node> divs, List<Node> nums) {
        if (n.isLeaf()) {
            String s = n.getLabel();
            if (s.equals("mod")) {
                mods.add(n);
            } else if (s.equals("div")) {
                divs.add(n);
            } else if (!s.isEmpty() && (Character.isDigit(s.charAt(0)) || s.charAt(0) == '-')) {
                nums.add(n);
            }
            return;
        }
        for (Node c : n.getChildren()) {
            collect(c, mods, divs, nums);
        }
    }

    // ---- one method per nonterminal ----

    // P -> V_DECL : F_DECL : ALGO
    private Type checkP(Node p) {
        List<Node> k = p.getChildren();
        Type v = checkVDecl(k.get(0));
        Type f = checkFDecl(k.get(2));
        Type a = checkAlgo(k.get(4));
        return set(p, v == Type.OK && f == Type.OK && a == Type.OK ? Type.OK : Type.UNKNOWN);
    }

    // V_DECL -> epsilon | NAME V_DECL
    private Type checkVDecl(Node vDecl) {
        if (vDecl.isLeaf()) {
            return set(vDecl, Type.OK);
        }
        if (checkVDecl(vDecl.getChildren().get(1)) == Type.OK) {
            setEntity(vDecl.getChildren().get(0), Type.NUMERIC);
            return set(vDecl, Type.OK);
        }
        return Type.UNKNOWN;
    }

    // F_DECL -> epsilon | F_TYPE F_DECL
    private Type checkFDecl(Node fDecl) {
        if (fDecl.isLeaf()) {
            return set(fDecl, Type.OK);
        }
        Type t = checkFType(fDecl.getChildren().get(0));
        Type rest = checkFDecl(fDecl.getChildren().get(1));
        return set(fDecl, t == Type.OK && rest == Type.OK ? Type.OK : Type.UNKNOWN);
    }

    // F_TYPE -> void NAME ( V_DECL ) { P return }
    //         | num NAME ( V_DECL ) { P return ( TERM ) }
    private Type checkFType(Node fType) {
        List<Node> k = fType.getChildren();
        Node name = k.get(1);
        Type params = checkVDecl(k.get(3));
        Type body = checkP(k.get(6));
        if (k.get(0).getLabel().equals("void")) {
            if (body == Type.OK && params == Type.OK) {
                setEntity(name, Type.PROCEDURE);
                return set(fType, Type.OK);
            }
            return Type.UNKNOWN;
        }
        Node ret = k.get(9);
        if (checkTerm(ret) != Type.NUMERIC) {
            throw new TypeError(firstLeaf(ret), "the return value of the num function " + name.getLabel()
                    + " is not numeric.",
                    "a num function must return a number. A void function returns nothing, so its call cannot be returned.");
        }
        if (body == Type.OK && params == Type.OK) {
            setEntity(name, Type.NUMERIC);
            return set(fType, Type.OK);
        }
        return Type.UNKNOWN;
    }

    // ALGO -> epsilon | INSTR ; ALGO
    private Type checkAlgo(Node algo) {
        if (algo.isLeaf()) {
            return set(algo, Type.OK);
        }
        Type i = checkInstr(algo.getChildren().get(0));
        Type rest = checkAlgo(algo.getChildren().get(2));
        return set(algo, i == Type.OK && rest == Type.OK ? Type.OK : Type.UNKNOWN);
    }

    // INSTR -> print OUTP | nop | comment STRING | ASSIGN | BRANCH | LOOP | CALL
    private Type checkInstr(Node instr) {
        Node first = instr.getChildren().get(0);
        switch (first.getLabel()) {
            case "print":
                return set(instr, checkOutp(instr.getChildren().get(1)) == Type.OK ? Type.OK : Type.UNKNOWN);
            case "nop":
            case "comment":
                return set(instr, Type.OK);
            case "ASSIGN":
                return set(instr, checkAssign(first) == Type.OK ? Type.OK : Type.UNKNOWN);
            case "BRANCH":
                return set(instr, checkBranch(first) == Type.OK ? Type.OK : Type.UNKNOWN);
            case "LOOP":
                return set(instr, checkLoop(first) == Type.OK ? Type.OK : Type.UNKNOWN);
            case "CALL":
                Type call = checkCall(first);
                if (call != Type.PROCEDURE) {
                    Node name = first.getChildren().get(0);
                    throw new TypeError(name, "the num function " + name.getLabel()
                            + " is called as an instruction, but only a void function can be.",
                            "use its result, e.g. '#x = " + name.getLabel() + " ( ... ) ;', or make it a void function.");
                }
                return set(instr, Type.OK);
            default:
                throw new IllegalStateException("unexpected INSTR child " + first.getLabel());
        }
    }

    // OUTP -> ( TERM ) | STRING
    private Type checkOutp(Node outp) {
        List<Node> k = outp.getChildren();
        if (k.size() == 1) {
            return set(outp, Type.OK);
        }
        requireNumeric(k.get(1), "the value printed by print ( ... )");
        return set(outp, Type.OK);
    }

    // CALL -> NAME ( INPUT )
    private Type checkCall(Node call) {
        Node name = call.getChildren().get(0);
        Type input = checkInput(call.getChildren().get(2), name.getLabel());
        Type f = entityType(name);
        if (f == Type.UNKNOWN) {
            //cannot happen after 2a: a called function is always declared, and checked before this call
            throw new TypeError(name, "the type of the function " + name.getLabel() + " is unknown.",
                    "a function can only be called after its declaration has been type checked.");
        }
        return set(call, input == Type.OK ? f : Type.UNKNOWN);
    }

    // INPUT -> epsilon | TERM INPUT
    private Type checkInput(Node input, String callee) {
        if (input.isLeaf()) {
            return set(input, Type.OK);
        }
        requireNumeric(input.getChildren().get(0), "an argument of the call to " + callee);
        return set(input, checkInput(input.getChildren().get(1), callee) == Type.OK ? Type.OK : Type.UNKNOWN);
    }

    // ASSIGN -> NAME = TERM
    private Type checkAssign(Node assign) {
        Node name = assign.getChildren().get(0);
        requireNumeric(assign.getChildren().get(2), "the value assigned to " + name.getLabel());
        return set(assign, entityType(name) == Type.NUMERIC ? Type.OK : Type.UNKNOWN);
    }

    // TERM -> NAME | NUM | CALL | mod/add/sub/mul/div ( TERM TERM ) | neg ( TERM )
    private Type checkTerm(Node term) {
        List<Node> k = term.getChildren();
        Node first = k.get(0);
        if (k.size() == 1) {
            if (first.getLabel().equals("CALL")) {
                return set(term, checkCall(first) == Type.NUMERIC ? Type.NUMERIC : Type.UNKNOWN);
            }
            if (first.getLabel().startsWith("#")) {
                return set(term, entityType(first) == Type.NUMERIC ? Type.NUMERIC : Type.UNKNOWN);
            }
            return set(term, Type.NUMERIC); //NUM
        }
        String op = first.getLabel();
        requireNumeric(k.get(2), "the first operand of " + op);
        if (!op.equals("neg")) {
            requireNumeric(k.get(3), "the second operand of " + op);
        }
        return set(term, Type.NUMERIC);
    }

    // BRANCH -> if BOOL then { ALGO } else { ALGO }
    private Type checkBranch(Node branch) {
        List<Node> k = branch.getChildren();
        Type b = checkBool(k.get(1));
        Type a1 = checkAlgo(k.get(4));
        Type a2 = checkAlgo(k.get(8));
        return set(branch, b == Type.BOOLEAN && a1 == Type.OK && a2 == Type.OK ? Type.OK : Type.UNKNOWN);
    }

    // BOOL -> not ( BOOL ) | and/or ( BOOL BOOL ) | eq/larger/lesser ( TERM TERM )
    private Type checkBool(Node bool) {
        List<Node> k = bool.getChildren();
        String op = k.get(0).getLabel();
        switch (op) {
            case "not":
                return set(bool, checkBool(k.get(2)) == Type.BOOLEAN ? Type.BOOLEAN : Type.UNKNOWN);
            case "and":
            case "or":
                Type b1 = checkBool(k.get(2));
                Type b2 = checkBool(k.get(3));
                return set(bool, b1 == Type.BOOLEAN && b2 == Type.BOOLEAN ? Type.BOOLEAN : Type.UNKNOWN);
            default: //eq, larger, lesser
                requireNumeric(k.get(2), "the first operand of " + op);
                requireNumeric(k.get(3), "the second operand of " + op);
                return set(bool, Type.BOOLEAN);
        }
    }

    // LOOP -> COND BOOL do { ALGO } | do { ALGO } COND BOOL
    private Type checkLoop(Node loop) {
        List<Node> k = loop.getChildren();
        boolean pre = k.get(0).getLabel().equals("COND");
        Node cond = pre ? k.get(0) : k.get(4);
        Node bool = pre ? k.get(1) : k.get(5);
        Node algo = pre ? k.get(4) : k.get(2);
        Type c = set(cond, Type.OK); // COND -> while | until
        Type b = checkBool(bool);
        Type a = checkAlgo(algo);
        return set(loop, a == Type.OK && c == Type.OK && b == Type.BOOLEAN ? Type.OK : Type.UNKNOWN);
    }

    // ---- helpers ----

    /** a TERM in a place the spec requires "numeric"; the only way to fail is a call to a void function */
    private void requireNumeric(Node term, String what) {
        if (checkTerm(term) != Type.NUMERIC) {
            throw new TypeError(firstLeaf(term), what + " is not numeric.",
                    callHint(term));
        }
    }

    private String callHint(Node term) {
        Node first = term.getChildren().get(0);
        if (first.getLabel().equals("CALL")) {
            String f = first.getChildren().get(0).getLabel();
            return f + " is a void function, so it returns no value. Call it as an instruction ('"
                    + f + " ( ... ) ;'), or make it a num function.";
        }
        return "only numbers, variables and calls to num functions have a numeric value.";
    }

    private Type entityType(Node name) {
        return table.typeOf(table.get(name.getId()).newName());
    }

    private void setEntity(Node name, Type t) {
        table.setType(table.get(name.getId()).newName(), t);
    }

    private Type set(Node n, Type t) {
        nodeTypes.put(n.getId(), t);
        return t;
    }

    private static Node firstLeaf(Node n) {
        while (!n.isLeaf()) {
            n = n.getChildren().get(0);
        }
        return n;
    }
}
