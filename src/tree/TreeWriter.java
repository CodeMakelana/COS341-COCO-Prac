package tree;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class TreeWriter{
    public void writeXML(Node root, Path file) throws IOException{
        StringBuilder xmlBuilder = new StringBuilder();
        xmlBuilder.append("<?xml version=\"1.0\"?>");
        xmlBuilder.append("<tree>");
        buildXML(root, xmlBuilder);
        xmlBuilder.append("</tree>");
        Files.writeString(file, xmlBuilder.toString());
    }
    
    private boolean isTerminal(Node node){
        return !node.getLabel().matches("[A-Z_]+");
    }

    private void buildXML(Node node, StringBuilder builder){
        builder.append("<node>");
        builder.append("<id>").append(node.getId()).append("</id>");
        builder.append("<contents>").append(node.getLabel()).append("</contents>");

        if(node.getParent() != null){
            builder.append("<parent>").append(node.getParent().getId()).append("</parent>");
        }

        if(!isTerminal(node)){
            builder.append("<children>");
            for(Node child : node.getChildren()){
                builder.append("<child>").append(child.getId()).append("</child>");
            }
            builder.append("</children>");
        }
        builder.append("</node>");

        for(Node child : node.getChildren()){
            buildXML(child, builder);
        }
    }
}
