package spltest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import spltest.SplGrammar.Rule;

/**
 * Forward-generates syntactically valid SPL programs from the start symbol.
 *
 * Every program comes with the derivation tree that produced it, labelled
 * with the original grammar's nonterminals, so the parser's tree.xml can be
 * compared against it node by node.
 */
public final class ProgramGenerator {

    /** one node of the derivation tree: a nonterminal, or a leaf holding a lexeme */
    public record GenNode(String label, List<GenNode> children) {
    }

    public record Program(GenNode tree, List<String> tokens) {
    }

    private static final String NAME_CHARS = "0123456789abcdefghijklmnopqrstuvwxyz";
    private static final String STRING_CHARS = ",.:-?!" + NAME_CHARS;
    private static final String DIGITS = "0123456789";
    private static final String NONZERO = "123456789";

    private final int maxDepth;
    private final Map<String, Integer> minHeight = computeMinHeights();
    private final int[] ruleUse = new int[SplGrammar.RULES.size()];

    public ProgramGenerator(int maxDepth) {
        this.maxDepth = maxDepth;
    }

    /** how often each rule (indexed by rule number) was used, over all generated programs */
    public int[] ruleUse() {
        return ruleUse;
    }

    public Program generate(Random rnd) {
        List<String> tokens = new ArrayList<>();
        GenNode tree = expand(SplGrammar.START, 0, rnd, tokens);
        return new Program(tree, tokens);
    }

    private GenNode expand(String symbol, int depth, Random rnd, List<String> tokens) {
        if (!SplGrammar.isNonterminal(symbol)) {
            String lexeme = switch (symbol) {
                case SplGrammar.UDN -> randomName(rnd);
                case SplGrammar.NUM -> randomNumber(rnd);
                case SplGrammar.STRING -> randomString(rnd);
                default -> symbol;
            };
            tokens.add(lexeme);
            return new GenNode(lexeme, List.of());
        }

        Rule rule = chooseRule(symbol, depth, rnd);
        ruleUse[rule.number()]++;
        List<GenNode> children = new ArrayList<>();
        for (String s : rule.rhs()) {
            if (s.equals(SplGrammar.EOF)) {
                continue; // meta symbol: no token, no tree node
            }
            children.add(expand(s, depth + 1, rnd, tokens));
        }
        return new GenNode(symbol, children);
    }

    /**
     * The deeper we are, the more likely we pick one of the rules that ends the
     * derivation fastest; at maxDepth we always do, so generation terminates.
     */
    private Rule chooseRule(String nt, int depth, Random rnd) {
        List<Rule> rules = SplGrammar.BY_LHS.get(nt);
        double ratio = (double) depth / maxDepth;
        boolean shortest = depth >= maxDepth || rnd.nextDouble() < ratio * ratio;
        if (!shortest) {
            return rules.get(rnd.nextInt(rules.size()));
        }
        int best = Integer.MAX_VALUE;
        List<Rule> candidates = new ArrayList<>();
        for (Rule rule : rules) {
            int h = ruleHeight(rule);
            if (h < best) {
                best = h;
                candidates.clear();
            }
            if (h == best) {
                candidates.add(rule);
            }
        }
        return candidates.get(rnd.nextInt(candidates.size()));
    }

    private int ruleHeight(Rule rule) {
        int h = 0;
        for (String s : rule.rhs()) {
            h = Math.max(h, minHeight.getOrDefault(s, 0));
        }
        return h == Integer.MAX_VALUE ? h : h + 1;
    }

    /** fixed point: fewest derivation levels each nonterminal needs to reach only terminals */
    private Map<String, Integer> computeMinHeights() {
        Map<String, Integer> height = new HashMap<>();
        for (String nt : SplGrammar.BY_LHS.keySet()) {
            height.put(nt, Integer.MAX_VALUE);
        }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Rule rule : SplGrammar.RULES) {
                int h = 0;
                for (String s : rule.rhs()) {
                    h = Math.max(h, height.getOrDefault(s, 0));
                }
                if (h != Integer.MAX_VALUE && h + 1 < height.get(rule.lhs())) {
                    height.put(rule.lhs(), h + 1);
                    changed = true;
                }
            }
        }
        return height;
    }

    // ---- lexemes, straight from the regular expressions in the spec ----

    static String randomName(Random rnd) {
        // '#' followed by zero or more digits/lowercase letters; the bare '#' is legal too
        int length = rnd.nextInt(20) == 0 ? 0 : 1 + rnd.nextInt(5);
        return "#" + pick(NAME_CHARS, length, rnd);
    }

    static String randomNumber(Random rnd) {
        String sign = rnd.nextInt(3) == 0 ? "-" : "";
        return switch (rnd.nextInt(4)) {
            case 0 -> "0";
            case 1 -> sign + "0." + pick(DIGITS, rnd.nextInt(3), rnd) + pick(NONZERO, 1, rnd);
            case 2 -> sign + pick(NONZERO, 1, rnd) + pick(DIGITS, rnd.nextInt(3), rnd) + "."
                    + pick(DIGITS, rnd.nextInt(3), rnd) + pick(NONZERO, 1, rnd);
            default -> sign + pick(NONZERO, 1, rnd) + pick(DIGITS, rnd.nextInt(4), rnd);
        };
    }

    static String randomString(Random rnd) {
        return "\"" + pick(STRING_CHARS, rnd.nextInt(9), rnd) + "\"";
    }

    private static String pick(String alphabet, int count, Random rnd) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append(alphabet.charAt(rnd.nextInt(alphabet.length())));
        }
        return sb.toString();
    }

    // ---- rendering the token list as SPL source text ----

    /** human-readable layout: one instruction per line, blocks indented */
    public static String renderPretty(List<String> tokens) {
        StringBuilder sb = new StringBuilder();
        int indent = 0;
        boolean lineStart = true;
        for (int i = 0; i < tokens.size(); i++) {
            String t = tokens.get(i);
            String next = i + 1 < tokens.size() ? tokens.get(i + 1) : "";
            if (t.equals("}")) {
                indent = Math.max(0, indent - 1);
                if (!lineStart) {
                    sb.append('\n');
                    lineStart = true;
                }
            }
            if (lineStart) {
                sb.append("    ".repeat(indent));
                lineStart = false;
            }
            sb.append(t);
            if (t.equals("{")) {
                indent++;
            }
            boolean breakAfter = t.equals(";") || t.equals("{") || t.equals(":")
                    || (t.equals("}") && (next.equals("void") || next.equals("num") || next.equals(":")));
            if (breakAfter || next.isEmpty()) {
                sb.append('\n');
                lineStart = true;
            } else {
                sb.append(' ');
            }
        }
        return sb.toString();
    }

    /** every kind of blank the spec allows, in random amounts, always ending with a blank */
    public static String renderRandom(List<String> tokens, Random rnd) {
        String[] blanks = {" ", " ", " ", "   ", "\n", "\r\n", "\r", " \n  "};
        StringBuilder sb = new StringBuilder();
        if (rnd.nextInt(4) == 0) {
            sb.append(blanks[rnd.nextInt(blanks.length)]);
        }
        for (String t : tokens) {
            sb.append(t).append(blanks[rnd.nextInt(blanks.length)]);
        }
        return sb.toString();
    }
}
