package semantic;

/**
 * whether all numbers of a program are whole or real (the 2b "Important Advice":
 * never both), i.e. the C type every generated variable is declared with
 */
public enum NumberType {
    INT, FLOAT;

    /** the C type name, e.g. "int" */
    public String cType() {
        return name().toLowerCase();
    }
}
