import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import lexer.Lexer;
import lexer.LexerException;
import lexer.Token;
import parser.Parser;
import tree.Node;
import tree.TreeRewriter;
import tree.TreeWriter;

public class Main {

    public static void main(String[] args) throws IOException {
        String filePath = args.length > 0 ? args[0] : "samples/valid-basic.txt";
        String source = Files.readString(Path.of(filePath));

        try {
            List<Token> tokens = new Lexer().tokenize(source);
            for (Token token : tokens) {
                System.out.printf("[%3d] %-10s %s%n", token.position(), token.type(), token.lexeme());
            }

            Parser parser = new Parser();
            Node root = parser.recognize(tokens);

            root = TreeRewriter.rewrite(root);  
            new TreeWriter().writeXML(root, Path.of("tree.xml"));
            System.out.println("Wrote a tree");

        } catch (LexerException e) {
            System.out.println(e.getMessage());
        } catch (Parser.SyntaxError e) {
            System.err.println(e.getMessage());
        }
    }
}
