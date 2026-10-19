import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;

import lexer.Lexer;
import lexer.LexerException;
import lexer.Token;
import parser.Parser;
import semantic.ScopeAnalyzer;
import semantic.SemanticError;
import semantic.SymbolTable;
import semantic.TypeChecker;
import semantic.TypeError;
import tree.Node;
import tree.TreeRewriter;
import tree.TreeWriter;
import codegen.CodeGenerator;

public class Main {

    public static void main(String[] args) {
        Path input = Path.of(args.length > 0 ? args[0] : "SPL.txt");
        Path output = Path.of("tree.xml");
        Path symbols = Path.of("symbol-table.txt");
        Path code=Path.of("output.txt");

        //remove the previous run's outputs first, so an error never leaves an old one behind
        for (Path old : List.of(output, symbols,code)) {
            try {
                Files.deleteIfExists(old);
            } catch (IOException e) {
                System.out.println("Could not remove the old " + old.toAbsolutePath() + ": " + e.getMessage());
                System.exit(1);
            }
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
            SymbolTable table = ScopeAnalyzer.analyze(root);
            TypeChecker.check(root, table);

            new TreeWriter().writeXML(root, output);
            table.write(symbols);

            String target=CodeGenerator.generate(root, table);
            Files.writeString(code, target);
            
            System.out.println("No syntax, scope or type errors. The syntax tree was written to " + output.toAbsolutePath()
                    + "\nand the symbol table to " + symbols.toAbsolutePath());
        } catch (LexerException | Parser.SyntaxError | SemanticError | TypeError | CodeGenerator.NotImplementedYet e) {
            System.out.println(e.getMessage());
            System.out.println("No tree.xml or symbol-table.txt was written.");
            System.exit(1);
        } catch (IOException e) {
            System.out.println("Could not write " + output.toAbsolutePath() + ": " + e.getMessage());
            System.exit(1);
        }
    }
}
