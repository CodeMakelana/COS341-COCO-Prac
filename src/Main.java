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
        Path code = Path.of("output.cpp"); //.cpp so that "g++ output.cpp" compiles it as C++ without renaming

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

        banner("STARTING SPL COMPILATION");
        System.out.println("Source file: " + input);
        int stage = 1;
        try {
            List<Token> tokens = new Lexer().tokenize(source);
            passed(stage, "Lexical Analysis Passed (" + (tokens.size() - 1) + " tokens)."); //minus the synthetic EOF

            stage = 2;
            Node root = TreeRewriter.rewrite(new Parser().recognize(tokens));
            passed(stage, "Syntax Analysis Passed.");

            stage = 3;
            SymbolTable table = ScopeAnalyzer.analyze(root);
            passed(stage, "Semantic Analysis & Scope Resolution Passed.");

            stage = 4;
            TypeChecker.check(root, table);
            passed(stage, "Type Analysis Passed (" + table.numberType().cType() + " program).");

            stage = 5;
            String target = CodeGenerator.generate(root, table);
            new TreeWriter().writeXML(root, output);
            table.write(symbols);
            Files.writeString(code, target);
            passed(stage, "Code Generation Passed.");

            banner(color(GREEN, "COMPILATION COMPLETED SUCCESSFULLY"));
            System.out.println("Syntax tree:  " + output.toAbsolutePath());
            System.out.println("Symbol table: " + symbols.toAbsolutePath());
            System.out.println("C++ code:     " + code.toAbsolutePath());
        } catch (LexerException | Parser.SyntaxError | SemanticError | TypeError e) {
            failed(stage, e.getMessage());
        } catch (IOException e) {
            failed(stage, "Could not write an output file: " + e.getMessage());
        }
    }

    private static final String[] STAGES = {
        "", "Lexical Analysis", "Syntax Analysis", "Semantic Analysis", "Type Analysis", "Code Generation"
    };
    private static final String GREEN = "\033[32m";
    private static final String RED = "\033[31m";
    private static final boolean COLOR = colorSupported();

    private static void banner(String title) {
        String line = "==============================================";
        System.out.println(line + "\n          " + title + "\n" + line);
    }

    private static void passed(int stage, String message) {
        System.out.println(color(GREEN, "[STAGE " + stage + "] " + message));
    }

    /** prints the error of the stage that failed, removes partial outputs, and exits 1 */
    private static void failed(int stage, String message) {
        System.out.println(color(RED, "[STAGE " + stage + "] " + STAGES[stage] + " Failed:"));
        System.out.println(message);
        for (String name : List.of("tree.xml", "symbol-table.txt", "output.cpp")) {
            try {
                Files.deleteIfExists(Path.of(name));
            } catch (IOException ignored) {
                //nothing more can be done; the message above already says the run failed
            }
        }
        banner(color(RED, "COMPILATION FAILED") + "  (no output files written)");
        System.exit(1);
    }

    private static String color(String code, String text) {
        return COLOR ? code + text + "\033[0m" : text;
    }

    /**
     * colours only on a real terminal that understands ANSI codes: never when the
     * output is redirected to a file, and on Windows only in Windows Terminal or
     * the VS Code terminal (the old cmd/PowerShell window would print the codes as text)
     */
    private static boolean colorSupported() {
        if (System.getenv("NO_COLOR") != null || System.console() == null) {
            return false;
        }
        try { //Java 22+ returns a console even when redirected; isTerminal() tells them apart
            Object terminal = System.console().getClass().getMethod("isTerminal").invoke(System.console());
            if (Boolean.FALSE.equals(terminal)) {
                return false;
            }
        } catch (ReflectiveOperationException olderJava) {
            //before Java 22, a non-null console already means a terminal
        }
        boolean windows = System.getProperty("os.name", "").startsWith("Windows");
        return !windows || System.getenv("WT_SESSION") != null || System.getenv("TERM_PROGRAM") != null;
    }
}
