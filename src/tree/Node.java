package tree;

import java.util.ArrayList;
import java.util.List;

public class Node{
    private final int nodeId;
    private final String label;
    private Node parentNode;
    private final List<Node> children;
    private final int line; //source line of a leaf's token, -1 for nonterminals

    public Node(int newId, String newLabel, Node newParent){
        this(newId, newLabel, newParent, -1);
    }

    public Node(int newId, String newLabel, Node newParent, int newLine){
        this.nodeId = newId;
        this.label = newLabel;
        this.parentNode = newParent;
        this.children = new ArrayList<>();
        this.line = newLine;
    }

    public void addChild(Node newChild){
        this.children.add(newChild);
        newChild.parentNode = this;
    }

    public boolean isLeaf(){
        return this.children.isEmpty();
    }

    public int getId(){
        return nodeId;
    }

    public String getLabel(){
        return label;
    }

    public int getLine(){
        return line;
    }

    public Node getParent(){
        return parentNode;
    }

    public List<Node> getChildren(){
        return children;
    }
}