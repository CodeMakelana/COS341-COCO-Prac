package tree;

import java.util.ArrayList;
import java.util.List;

public class Node{
    private final int nodeId;
    private final String label;
    private Node parentNode;
    private final List<Node> children;

    public Node(int newId, String newLabel, Node newParent){
        this.nodeId = newId;
        this.label = newLabel;
        this.parentNode = newParent;
        this.children = new ArrayList<>();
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

    public Node getParent(){
        return parentNode;
    }

    public List<Node> getChildren(){
        return children;
    }
}