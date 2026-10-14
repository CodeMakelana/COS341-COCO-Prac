package tree;

import java.util.List;

public final class TreeRewriter {

    private TreeRewriter() {}

    public static Node rewrite(Node oldRoot) {
        return copy(oldRoot, null, new int[]{0});
    }

    private static Node copy(Node old, Node newParent, int[] next) {
        List<Node> kids = old.getChildren();
        Node made;

        if (old.getLabel().equals("INSTR") && kids.size() == 2
                && kids.get(1).getLabel().equals("INSTR_TAIL")) {
            made = make(old.getLabel(), newParent, next, old.getLine());
            Node tail = kids.get(1);
            boolean isAssign = tail.getChildren().get(0).getLabel().equals("=");
            Node wrapper = make(isAssign ? "ASSIGN" : "CALL", made, next, -1);
            copy(kids.get(0), wrapper, next);                
            for (Node c : tail.getChildren()) {
                copy(c, wrapper, next);                      
            }

        } else if (old.getLabel().equals("TERM") && kids.size() == 2
                && kids.get(1).getLabel().equals("TERM_TAIL")) {
            made = make(old.getLabel(), newParent, next, old.getLine());
            Node tail = kids.get(1);
            if (tail.getChildren().isEmpty()) {
                copy(kids.get(0), made, next);               
            } else {
                Node call = make("CALL", made, next, -1);
                copy(kids.get(0), call, next);                
                for (Node c : tail.getChildren()) {
                    copy(c, call, next);                      
                }
            }

        } else {
            made = make(old.getLabel(), newParent, next, old.getLine());
            for (Node c : kids) {
                copy(c, made, next);
            }
        }
        return made;
    }

    private static Node make(String label, Node parent, int[] next, int line) {
        Node n = new Node(next[0]++, label, parent, line);
        if (parent != null) {
            parent.addChild(n);
        }
        return n;
    }
}
