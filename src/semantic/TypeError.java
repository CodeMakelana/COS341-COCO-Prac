package semantic;

import tree.Node;

public class TypeError extends RuntimeException {

    public TypeError(Node at, String problem, String hint) {
        super("Type error on line " + at.getLine() + " near '" + at.getLabel() + "':\n  "
                + problem + "\n  Hint: " + hint);
    }

    /** for the whole-tree rules of the spec's "Important Advice", which have their own wording */
    public TypeError(String message) {
        super(message);
    }
}
