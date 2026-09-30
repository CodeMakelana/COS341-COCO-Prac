import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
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

    public static void main(String[] args) {
        Path input = Path.of(args.length > 0 ? args[0] : "SPL.txt");
        Path output = Path.of("tree.xml");

        //remove the previous run's tree first, so an error never leaves an old tree behind
        try {
            Files.deleteIfExists(output);
        } catch (IOException e) {
            System.out.println("Could not remove the old " + output.toAbsolutePath() + ": " + e.getMessage());
            System.exit(1);
        }

        String source;
        try {
            source = Files.readString(input);
        } catch (NoSuchFileException e) {
            System.out.println("Could not find the input file " + input.toAbsolutePath() + ".\n"
                    + "Put SPL.txt in this folder, or give the file to parse: java -jar <jar file> <file>");
            System.exit(1);
            return;
        } catch (IOException e) {
            System.out.println("Could not read " + input.toAbsolutePath() + ": " + e);
            System.exit(1);
            return;
        }

        try {
            List<Token> tokens = new Lexer().tokenize(source);
            Node root = TreeRewriter.rewrite(new Parser().recognize(tokens));
            new TreeWriter().writeXML(root, output);
            System.out.println("No syntax errors. The syntax tree was written to " + output.toAbsolutePath());
        } catch (LexerException | Parser.SyntaxError e) {
            System.out.println(e.getMessage());
            System.out.println("No tree.xml was written.");
            System.exit(1);
        } catch (IOException e) {
            System.out.println("Could not write " + output.toAbsolutePath() + ": " + e.getMessage());
            System.exit(1);
        }
    }
}
