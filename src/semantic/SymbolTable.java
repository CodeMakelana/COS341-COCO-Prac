package semantic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

/**
 * the "static" symbol table: a ScopeStack frame is gone once its scope is
 * exited, so every name node's binding is copied here
 * for the later phases (type analysis, code generation).
 *
 * key: the tree.xml id of a name node (declaration or use).
 */
public final class SymbolTable {

    private final Map<Integer, Symbol> byNode = new TreeMap<>();

    void record(int nodeId, Symbol symbol) {
        byNode.put(nodeId, symbol);
    }

    /** the symbol the name node with this id refers to, or null if it is not a name node */
    public Symbol get(int nodeId) {
        return byNode.get(nodeId);
    }

    public Map<Integer, Symbol> entries() {
        return byNode;
    }

    public void write(Path file) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-8s %-20s %-10s %-6s %s%n", "node", "name", "kind", "level", "new name"));
        for (Map.Entry<Integer, Symbol> e : byNode.entrySet()) {
            Symbol s = e.getValue();
            sb.append(String.format("%-8d %-20s %-10s %-6d %s%n",
                    e.getKey(), s.name(), s.kind().name().toLowerCase(), s.level(), s.newName()));
        }
        Files.writeString(file, sb.toString());
    }
}
