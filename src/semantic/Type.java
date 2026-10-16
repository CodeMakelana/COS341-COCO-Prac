package semantic;

/** the type attributes of project 2b; every node and every entity starts as UNKNOWN */
public enum Type {
    UNKNOWN, OK, NUMERIC, BOOLEAN, PROCEDURE;

    /** the word the spec uses, e.g. "numeric" */
    public String word() {
        return name().toLowerCase();
    }
}
