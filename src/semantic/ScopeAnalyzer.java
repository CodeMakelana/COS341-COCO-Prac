package semantic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import tree.Node;

/**
 * the tree crawler of project 2a: checks the scope rules for variable and
 * function names, and gives every name node a system-generated new name,
 * so that nodes get the same new name exactly when they are the same entity.
 *
 * works on the tree AFTER TreeRewriter, i.e. in the shape of the original grammar:
 *   P      = [V_DECL, :, F_DECL, :, ALGO]
 *   F_TYPE = [void|num, NAME, (, V_DECL, ), {, P, return, ...]   (num: TERM at index 9)
 *   V_DECL = [NAME, V_DECL] | []        F_DECL = [F_TYPE, F_DECL] | []
 *
 * scope levels (Fig.1): the main P is level 0; a function's name belongs to
 * the F_DECL that lists it, while its parameters, its body P and its return
 * TERM are one level deeper.
 */
public final class ScopeAnalyzer {

    private final ScopeStack scopes = new ScopeStack();
    private final SymbolTable table = new SymbolTable();
    private int nextVar = 1;
    private int nextFunc = 1;

    private ScopeAnalyzer() {
    }

    /** returns the filled symbol table; throws SemanticError on the first violated rule */
    public static SymbolTable analyze(Node splProg) {
        ScopeAnalyzer a = new ScopeAnalyzer();
        a.scopes.enter();
        a.visitP(splProg.getChildren().get(0), 0);
        a.scopes.exit();
        return a.table;
    }

    /**
     * the caller has already entered the frame for this level, so a function's
     * parameters and its body's local variables share one frame: that is how
     * a local "masking" a parameter is caught.
     * returns the functions of this P's F_DECL: the only ones its ALGO may call.
     */
    private Map<String, Symbol> visitP(Node p, int level) {
        List<Node> kids = p.getChildren();
        declareVariables(kids.get(0), level, Symbol.Kind.VARIABLE);

        List<Node> fTypes = new ArrayList<>();
        for (Node fDecl = kids.get(2); !fDecl.isLeaf(); fDecl = fDecl.getChildren().get(1)) {
            fTypes.add(fDecl.getChildren().get(0));
        }

        Map<String, Symbol> funcs = new HashMap<>();
        for (Node fType : fTypes) {
            Node name = fType.getChildren().get(1);
            Symbol earlier = funcs.get(name.getLabel());
            if (earlier != null) {
                throw new SemanticError(name, "the function " + name.getLabel()
                        + " is declared twice in the same function list.",
                        "function names at the same level must be unique (no overloading). Rename one of them.");
            }
            Symbol f = new Symbol(name.getLabel(), "f" + nextFunc++, Symbol.Kind.FUNCTION, level, name.getId());
            funcs.put(name.getLabel(), f);
            table.record(name.getId(), f);
        }

        for (Node fType : fTypes) {
            visitFunction(fType, level + 1);
        }

        visitUses(kids.get(4), funcs, level);
        return funcs;
    }

    private void visitFunction(Node fType, int level) {
        List<Node> kids = fType.getChildren();
        scopes.enter();
        declareVariables(kids.get(3), level, Symbol.Kind.PARAMETER);
        Map<String, Symbol> bodyFuncs = visitP(kids.get(6), level);
        if (kids.get(0).getLabel().equals("num")) {
            visitUses(kids.get(9), bodyFuncs, level);
        }
        scopes.exit();
    }

    private void declareVariables(Node vDecl, int level, Symbol.Kind kind) {
        for (; !vDecl.isLeaf(); vDecl = vDecl.getChildren().get(1)) {
            Node name = vDecl.getChildren().get(0);
            Symbol earlier = scopes.lookupInCurrentFrame(name.getLabel());
            if (earlier != null) {
                if (earlier.kind() == Symbol.Kind.PARAMETER && kind == Symbol.Kind.VARIABLE) {
                    throw new SemanticError(name, "the local variable " + name.getLabel()
                            + " masks the function's parameter of the same name.",
                            "a function body may not redeclare its own parameters. Rename the local variable,"
                            + " or remove it and use the parameter.");
                }
                throw new SemanticError(name, "the " + (kind == Symbol.Kind.PARAMETER ? "parameter " : "variable ")
                        + name.getLabel() + " is declared twice at the same scope level.",
                        "every name in one declaration list must be different. Remove or rename the second one.");
            }
            Symbol v = new Symbol(name.getLabel(), "v" + nextVar++, kind, level, name.getId());
            scopes.bind(name.getLabel(), v);
            table.record(name.getId(), v);
        }
    }

    /** resolves every name used under an ALGO (or a return TERM) */
    private void visitUses(Node node, Map<String, Symbol> funcs, int level) {
        if (node.getLabel().equals("CALL")) {
            Node name = node.getChildren().get(0);
            Symbol f = funcs.get(name.getLabel());
            if (f == null) {
                throw new SemanticError(name, "the function " + name.getLabel()
                        + " is not declared in the function list directly belonging to this algorithm.",
                        "an algorithm may only call functions declared in the F_DECL of its own program or"
                        + " function body: no recursion, and no calls to sibling, outer or sub-sub-functions.");
            }
            table.record(name.getId(), f);
            for (Node c : node.getChildren().subList(1, node.getChildren().size())) {
                visitUses(c, funcs, level);
            }
            return;
        }
        if (node.isLeaf()) {
            if (node.getLabel().startsWith("#")) {
                Symbol v = scopes.lookup(node.getLabel());
                if (v == null) {
                    throw new SemanticError(node, "the variable " + node.getLabel()
                            + " is not declared in this scope (level " + level + ") or any enclosing one.",
                            "declare it in the variable list of this function or of a function/program around it."
                            + " Declarations in sibling functions are not visible here.");
                }
                table.record(node.getId(), v);
            }
            return;
        }
        for (Node c : node.getChildren()) {
            visitUses(c, funcs, level);
        }
    }
}
