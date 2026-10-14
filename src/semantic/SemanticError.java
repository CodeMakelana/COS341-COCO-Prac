package semantic;

import tree.Node;

public class SemanticError extends RuntimeException {
    private final Node node;

    public SemanticError(Node at, String problem, String hint) {
        super("Semantic error on line " + at.getLine() + " near '" + at.getLabel() + "':\n  "
                + problem + "\n  Hint: " + hint);
        this.node = at;
    }

    /** the name node at which the error was detected */
    public Node node() {
        return node;
    }
}
