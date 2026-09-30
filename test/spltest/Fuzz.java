package spltest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import lexer.Lexer;
import lexer.LexerException;
import parser.Parser;
import spltest.Mutator.Mutant;
import spltest.ProgramGenerator.GenNode;
import spltest.ProgramGenerator.Program;
import tree.Node;
import tree.TreeRewriter;
import tree.TreeWriter;

/**
 * Test driver for the front end (announcement #23).
 *
 *   gen    [-o SPL.txt] [--seed N] [--depth D] [--min-tokens T]
 *            write one valid SPL program
 *   mutate [-i SPL.txt] [-o SPL-bad.txt] [--seed N]
 *            put one guaranteed syntax flaw into a valid program and show the error it gets
 *   fuzz   [--count N (default 2000)] [--seed N] [--depth D]
 *            generate N programs, check each parses to the right tree, and check that
 *            3 mutants of each are rejected
 */
public final class Fuzz {

    private Fuzz() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            System.out.println("usage: Fuzz gen|mutate|fuzz [options]   (see Fuzz.java for the options)");
            System.exit(2);
        }
        Map<String, String> opts = options(args);
        long seed = Long.parseLong(opts.getOrDefault("--seed", String.valueOf(System.nanoTime() % 100000)));
        int depth = Integer.parseInt(opts.getOrDefault("--depth", "12"));

        switch (args[0]) {
            case "gen" -> gen(Path.of(opts.getOrDefault("-o", "SPL.txt")), seed, depth,
                    Integer.parseInt(opts.getOrDefault("--min-tokens", "60")));
            case "mutate" -> mutate(Path.of(opts.getOrDefault("-i", "SPL.txt")),
                    Path.of(opts.getOrDefault("-o", "SPL-bad.txt")), seed);
            case "fuzz" -> System.exit(fuzz(Integer.parseInt(opts.getOrDefault("--count", "2000")), seed, depth));
            default -> {
                System.out.println("unknown command '" + args[0] + "', expected gen, mutate or fuzz");
                System.exit(2);
            }
        }
    }

    // ---------------------------------------------------------------- gen

    private static void gen(Path out, long seed, int depth, int minTokens) throws IOException {
        Random rnd = new Random(seed);
        ProgramGenerator generator = new ProgramGenerator(depth);
        Program p = generator.generate(rnd);
        for (int tries = 0; p.tokens().size() < minTokens && tries < 1000; tries++) {
            p = generator.generate(rnd);
        }
        Files.writeString(out, ProgramGenerator.renderPretty(p.tokens()));
        System.out.println("Wrote a valid SPL program (" + p.tokens().size() + " tokens, seed " + seed + ") to " + out);
    }

    // ---------------------------------------------------------------- mutate

    private static void mutate(Path in, Path out, long seed) throws IOException {
        String source = Files.readString(in);
        RuntimeException before = run(source).error();
        if (before != null) {
            System.out.println(in + " is not a valid program to start from:\n" + before.getMessage());
            System.exit(1);
        }
        Mutant m = Mutator.mutate(source, new Random(seed));
        Files.writeString(out, m.source());
        System.out.println("Flaw inserted into " + out + " (seed " + seed + "):");
        System.out.println("  " + m.description() + " on line " + m.line() + " (token " + m.index() + ")");
        System.out.println();
        RuntimeException e = run(m.source()).error();
        System.out.println(e == null ? "NOT DETECTED: the parser accepted the flawed program!" : e.getMessage());
        String problem = checkMutant(m);
        if (problem != null) {
            System.out.println("\nFAIL: " + problem);
            System.exit(1);
        }
    }

    // ---------------------------------------------------------------- fuzz

    private record Sample(String flaw, String message) {
    }

    private static int fuzz(int count, long firstSeed, int depth) throws Exception {
        ProgramGenerator generator = new ProgramGenerator(depth);
        XmlCheck xml = new XmlCheck();
        List<Sample> samples = new ArrayList<>();
        Random sampler = new Random(firstSeed); // separate, so each seed stays reproducible on its own
        Map<String, int[]> perKind = new HashMap<>(); // kind -> {count, sum of detection distance}
        int failures = 0;
        long tokenTotal = 0;
        int tokenMax = 0;
        int mutants = 0;

        for (long seed = firstSeed; seed < firstSeed + count; seed++) {
            Random rnd = new Random(seed);
            Program p = generator.generate(rnd);
            String text = rnd.nextBoolean()
                    ? ProgramGenerator.renderPretty(p.tokens())
                    : ProgramGenerator.renderRandom(p.tokens(), rnd);
            tokenTotal += p.tokens().size();
            tokenMax = Math.max(tokenMax, p.tokens().size());

            String problem = checkValid(p, text, xml);
            if (problem != null) {
                failures++;
                report("seed-" + seed + "-valid.txt", text, "valid program, seed " + seed + ": " + problem);
                continue;
            }

            for (int k = 0; k < 3; k++) {
                Mutant m = Mutator.mutate(text, rnd);
                mutants++;
                problem = checkMutant(m);
                if (problem != null) {
                    failures++;
                    report("seed-" + seed + "-mutant-" + k + ".txt", m.source(),
                            "mutant of seed " + seed + " (" + m.description() + ", token " + m.index() + "): " + problem);
                    continue;
                }
                RuntimeException e = run(m.source()).error();
                int[] stats = perKind.computeIfAbsent(m.kind(), x -> new int[2]);
                stats[0]++;
                stats[1] += detectedAt(e) - m.index();
                if (samples.size() < 15 && (samples.isEmpty() || sampler.nextInt(20) == 0)) {
                    samples.add(new Sample(m.description() + " on line " + m.line(), e.getMessage()));
                }
            }
        }

        System.out.println("\n=== fuzz: " + count + " programs (seeds " + firstSeed + ".." + (firstSeed + count - 1)
                + "), " + mutants + " mutants ===");
        System.out.printf("program size: avg %d tokens, max %d%n", tokenTotal / count, tokenMax);

        System.out.println("\nproduction coverage (original grammar):");
        int[] use = generator.ruleUse();
        int covered = 0;
        for (SplGrammar.Rule rule : SplGrammar.RULES) {
            if (use[rule.number()] > 0) {
                covered++;
            } else {
                System.out.println("  NEVER USED: " + rule);
            }
        }
        System.out.println("  " + covered + "/" + SplGrammar.RULES.size() + " rules used");

        System.out.println("\nmutants by kind (avg tokens between flaw and where the error was reported):");
        perKind.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(en ->
                System.out.printf("  %-24s %6d   avg distance %.1f%n", en.getKey(), en.getValue()[0],
                        en.getValue()[1] / (double) en.getValue()[0]));

        System.out.println("\nsample error messages, to judge by eye:");
        for (Sample s : samples) {
            System.out.println("\n  FLAW: " + s.flaw());
            System.out.println("  " + s.message().replace("\n", "\n  "));
        }

        System.out.println("\n" + (failures == 0 ? "PASS" : "FAIL") + ": " + failures + " failure(s)"
                + (failures > 0 ? ", see fuzz-failures/" : ""));
        return failures == 0 && covered == SplGrammar.RULES.size() ? 0 : 1;
    }

    private static void report(String file, String source, String problem) throws IOException {
        Path dir = Path.of("fuzz-failures");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(file), source);
        System.out.println("FAIL " + file + ": " + problem);
    }

    // ---------------------------------------------------------------- checks

    /** returns null if the valid program was handled correctly, otherwise what went wrong */
    private static String checkValid(Program p, String text, XmlCheck xml) {
        Result r = run(text);
        if (r.error() != null) {
            return "rejected a valid program:\n" + r.error().getMessage();
        }

        List<String> expected = new ArrayList<>();
        flatten(p.tree(), expected);
        List<String> actual = new ArrayList<>();
        flatten(r.tree(), actual);
        for (int i = 0; i < Math.max(expected.size(), actual.size()); i++) {
            String e = i < expected.size() ? expected.get(i) : "(nothing)";
            String a = i < actual.size() ? actual.get(i) : "(nothing)";
            if (!e.equals(a)) {
                return "tree differs from the derivation at pre-order node " + i
                        + ": expected [" + e + "] but tree has [" + a + "]";
            }
        }

        String links = checkLinks(r.tree());
        if (links != null) {
            return links;
        }
        return xml.check(r.tree(), actual.size());
    }

    /** returns null if the mutant was rejected at a sensible place, otherwise what went wrong */
    static String checkMutant(Mutant m) {
        RuntimeException e = run(m.source()).error();
        if (e == null) {
            return "the flawed program was ACCEPTED";
        }
        if (!(e instanceof LexerException) && !(e instanceof Parser.SyntaxError)) {
            return "crashed with " + e;
        }
        int at = detectedAt(e);
        if (m.lexical()) {
            if (!(e instanceof LexerException) || at != m.index()) {
                return "bad token at " + m.index() + " should be a lexer error there, got: " + e.getMessage();
            }
        } else if (at < m.index()) {
            // everything before the flaw is a prefix of a valid program, so an LL(1)
            // parser must not complain before reaching it
            return "error reported at token " + at + ", before the flaw at token " + m.index()
                    + ":\n" + e.getMessage();
        }
        return null;
    }

    private static int detectedAt(RuntimeException e) {
        if (e instanceof LexerException le) {
            return le.position();
        }
        return ((Parser.SyntaxError) e).token().position();
    }

    // ---------------------------------------------------------------- front end

    private record Result(Node tree, RuntimeException error) {
    }

    /** the same pipeline as Main, in-process */
    private static Result run(String source) {
        try {
            Node root = new Parser().recognize(new Lexer().tokenize(source));
            return new Result(TreeRewriter.rewrite(root), null);
        } catch (RuntimeException e) {
            return new Result(null, e);
        }
    }

    // ---------------------------------------------------------------- tree helpers

    private static void flatten(GenNode n, List<String> out) {
        out.add(n.label() + " /" + n.children().size());
        for (GenNode c : n.children()) {
            flatten(c, out);
        }
    }

    private static void flatten(Node n, List<String> out) {
        out.add(n.getLabel() + " /" + n.getChildren().size());
        for (Node c : n.getChildren()) {
            flatten(c, out);
        }
    }

    private static String checkLinks(Node root) {
        if (root.getParent() != null) {
            return "root node has a parent";
        }
        Set<Integer> ids = new HashSet<>();
        List<Node> todo = new ArrayList<>(List.of(root));
        while (!todo.isEmpty()) {
            Node n = todo.remove(todo.size() - 1);
            if (!ids.add(n.getId())) {
                return "node id " + n.getId() + " is used twice";
            }
            for (Node c : n.getChildren()) {
                if (c.getParent() != n) {
                    return "node " + c.getId() + " does not point back to its parent " + n.getId();
                }
                todo.add(c);
            }
        }
        return null;
    }

    /** writes tree.xml with the real TreeWriter and checks that it is well-formed XML */
    private static final class XmlCheck {
        private final Path file;
        private final DocumentBuilder builder;

        XmlCheck() throws Exception {
            file = Files.createTempFile("fuzz-tree", ".xml");
            file.toFile().deleteOnExit();
            builder = DocumentBuilderFactory.newInstance().newDocumentBuilder();
        }

        String check(Node root, int nodeCount) {
            try {
                new TreeWriter().writeXML(root, file);
                int nodes = builder.parse(file.toFile()).getElementsByTagName("node").getLength();
                return nodes == nodeCount ? null
                        : "tree.xml has " + nodes + " <node> elements but the tree has " + nodeCount + " nodes";
            } catch (Exception e) {
                return "tree.xml is not well-formed XML: " + e.getMessage();
            }
        }
    }

    private static Map<String, String> options(String[] args) {
        Map<String, String> opts = new HashMap<>();
        for (int i = 1; i + 1 < args.length; i += 2) {
            opts.put(args[i], args[i + 1]);
        }
        return opts;
    }
}
