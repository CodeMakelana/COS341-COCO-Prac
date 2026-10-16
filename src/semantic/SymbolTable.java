package semantic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * the "static" symbol table: a ScopeStack frame is gone once its scope is
 * exited, so every name node's binding is copied here
 * for the later phases (type analysis, code generation).
 *
 * key: the tree.xml id of a name node (declaration or use).
 *
 * the type of each entity (project 2b) is kept per new name, so every node
 * of the same entity shares one type; it is UNKNOWN until TypeChecker sets it.
 */
public final class SymbolTable {

    private final Map<Integer, Symbol> byNode = new TreeMap<>();
    private final Map<String, Type> typeByNewName = new HashMap<>();
    private NumberType numberType = NumberType.INT;

    void record(int nodeId, Symbol symbol) {
        byNode.put(nodeId, symbol);
        typeByNewName.putIfAbsent(symbol.newName(), Type.UNKNOWN);
    }

    public Type typeOf(String newName) {
        return typeByNewName.getOrDefault(newName, Type.UNKNOWN);
    }

    void setType(String newName, Type type) {
        typeByNewName.put(newName, type);
    }

    /** int or float for the whole program, as decided by TypeChecker (int until it has run) */
    public NumberType numberType() {
        return numberType;
    }

    void setNumberType(NumberType numberType) {
        this.numberType = numberType;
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
        sb.append(String.format("%-8s %-20s %-10s %-6s %-9s %s%n", "node", "name", "kind", "level", "new name", "type"));
        for (Map.Entry<Integer, Symbol> e : byNode.entrySet()) {
            Symbol s = e.getValue();
            sb.append(String.format("%-8d %-20s %-10s %-6d %-9s %s%n", e.getKey(), s.name(),
                    s.kind().name().toLowerCase(), s.level(), s.newName(), typeOf(s.newName()).word()));
        }
        Files.writeString(file, sb.toString());
    }
}
