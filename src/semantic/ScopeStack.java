package semantic;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * the "simple imperative symbol table" of Mogensen sect. 3.1.3, used while
 * crawling the tree: one frame per scope level on the path from the main
 * program down to the function being checked. a sibling function's frame
 * is already popped when its neighbour is visited, so a lookup can never
 * find a declaration "sideways" (A#21).
 *
 * holds variables and parameters only; function names live in a separate
 * name space (sect. 3.1.5) and are checked against the immediate F_DECL.
 */
final class ScopeStack {

    private final Deque<Map<String, Symbol>> frames = new ArrayDeque<>();

    void enter() {
        frames.push(new HashMap<>());
    }

    void exit() {
        frames.pop();
    }

    void bind(String name, Symbol symbol) {
        frames.peek().put(name, symbol);
    }

    /** searches from the innermost frame outwards, so the nearest declaration wins */
    Symbol lookup(String name) {
        for (Iterator<Map<String, Symbol>> it = frames.iterator(); it.hasNext();) {
            Symbol s = it.next().get(name);
            if (s != null) {
                return s;
            }
        }
        return null;
    }

    Symbol lookupInCurrentFrame(String name) {
        return frames.peek().get(name);
    }
}
