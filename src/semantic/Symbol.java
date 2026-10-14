package semantic;

/**
 * one declared entity: a variable, a parameter, or a function.
 * every tree node that refers to the same entity maps to the same Symbol,
 * and so carries the same system-generated newName.
 */
public record Symbol(String name, String newName, Kind kind, int level, int declNodeId) {

    public enum Kind {
        VARIABLE, PARAMETER, FUNCTION
    }
}
