package spltest;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BiFunction;
import java.util.function.Predicate;

/**
 * Inserts ONE syntax flaw into a valid SPL program. Only flaws that are
 * guaranteed to make the program invalid are used, so a parser that accepts
 * a mutant is always wrong:
 *
 *   delete/insert ( ) { }   every grammar rule has balanced brackets
 *   delete/insert :         every program has  #':' = 2 * (1 + #void + #num)
 *   insert $                $ is a meta symbol, not part of SPL
 *   glue two tokens         the glued chunk matches no token regex
 *   corrupt a lexeme        uppercase in a name, leading zero in a number,
 *                           space inside a string
 *
 * Works on the source text, so the rest of the file keeps its layout.
 */
public final class Mutator {

    private Mutator() {
    }

    /** one whitespace-separated chunk of the source, split the same way the Lexer does */
    public record Chunk(String text, int start, int end, int line) {
    }

    /**
     * index   = token position of the first token that differs from the valid program
     * lexical = true if the flaw is a bad token (the lexer must report exactly 'index')
     */
    public record Mutant(String source, String kind, String description, int index, int line, boolean lexical) {
    }

    private static final String BRACKETS = "(){}";
    private static final String GLUE_SYMBOLS = "(){};:=";
    private static final String NUM_REGEX = "0|-?0\\.[0-9]*[1-9]|-?[1-9][0-9]*\\.[0-9]*[1-9]|-?[1-9][0-9]*";

    public static List<Chunk> chunks(String source) {
        List<Chunk> chunks = new ArrayList<>();
        int line = 1;
        int i = 0;
        while (i < source.length()) {
            char c = source.charAt(i);
            if (c == ' ') {
                i++;
            } else if (c == '\r' || c == '\n') {
                i += (c == '\r' && i + 1 < source.length() && source.charAt(i + 1) == '\n') ? 2 : 1;
                line++;
            } else {
                int start = i;
                while (i < source.length() && " \r\n".indexOf(source.charAt(i)) < 0) {
                    i++;
                }
                chunks.add(new Chunk(source.substring(start, i), start, i, line));
            }
        }
        return chunks;
    }

    public static Mutant mutate(String source, Random rnd) {
        List<Chunk> cs = chunks(source);
        List<Mutant> options = new ArrayList<>();

        options.add(deleteOne(source, cs, rnd, "delete bracket", c -> isOneOf(c.text(), BRACKETS)));
        options.add(insertAt(source, cs, rnd, "insert bracket", String.valueOf(BRACKETS.charAt(rnd.nextInt(4))), false));
        options.add(deleteOne(source, cs, rnd, "delete colon", c -> c.text().equals(":")));
        options.add(insertAt(source, cs, rnd, "insert colon", ":", false));
        options.add(insertAt(source, cs, rnd, "insert $", "$", true));
        options.add(glue(source, cs, rnd));
        options.add(corrupt(source, cs, rnd, c -> c.text().startsWith("#"), "uppercase in name", "changed name", Mutator::uppercase));
        options.add(corrupt(source, cs, rnd, c -> c.text().matches(NUM_REGEX), "leading zero in number", "changed number", Mutator::leadingZero));
        options.add(corrupt(source, cs, rnd, c -> c.text().startsWith("\""), "space in string", "put a space inside string", Mutator::spaceInside));

        options.removeIf(m -> m == null); // kinds that don't apply to this program
        return options.get(rnd.nextInt(options.size()));
    }

    private static Mutant deleteOne(String src, List<Chunk> cs, Random rnd, String kind, Predicate<Chunk> which) {
        List<Integer> candidates = indicesWhere(cs, which);
        if (candidates.isEmpty()) {
            return null;
        }
        int i = candidates.get(rnd.nextInt(candidates.size()));
        Chunk c = cs.get(i);
        String out = src.substring(0, c.start()) + src.substring(c.end());
        return new Mutant(out, kind, "deleted '" + c.text() + "'", i, c.line(), false);
    }

    private static Mutant insertAt(String src, List<Chunk> cs, Random rnd, String kind, String token, boolean lexical) {
        int i = rnd.nextInt(cs.size() + 1);
        String out;
        int line;
        if (i < cs.size()) {
            Chunk c = cs.get(i);
            out = src.substring(0, c.start()) + token + " " + src.substring(c.start());
            line = c.line();
        } else {
            out = src + " " + token + " ";
            line = cs.isEmpty() ? 1 : cs.get(cs.size() - 1).line();
        }
        String where = i < cs.size() ? "before '" + cs.get(i).text() + "'" : "at the end";
        return new Mutant(out, kind, "inserted '" + token + "' " + where, i, line, lexical);
    }

    private static Mutant glue(String src, List<Chunk> cs, Random rnd) {
        List<Integer> candidates = new ArrayList<>();
        for (int i = 0; i + 1 < cs.size(); i++) {
            if (isOneOf(cs.get(i).text(), GLUE_SYMBOLS) || isOneOf(cs.get(i + 1).text(), GLUE_SYMBOLS)) {
                candidates.add(i);
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        int i = candidates.get(rnd.nextInt(candidates.size()));
        Chunk a = cs.get(i);
        Chunk b = cs.get(i + 1);
        String out = src.substring(0, a.end()) + src.substring(b.start());
        return new Mutant(out, "glue tokens", "removed the blank between '" + a.text() + "' and '" + b.text() + "'",
                i, a.line(), true);
    }

    private static Mutant corrupt(String src, List<Chunk> cs, Random rnd, Predicate<Chunk> which,
                                  String kind, String what, BiFunction<String, Random, String> change) {
        List<Integer> candidates = indicesWhere(cs, which);
        if (candidates.isEmpty()) {
            return null;
        }
        int i = candidates.get(rnd.nextInt(candidates.size()));
        Chunk c = cs.get(i);
        String bad = change.apply(c.text(), rnd);
        String out = src.substring(0, c.start()) + bad + src.substring(c.end());
        return new Mutant(out, kind, what + " '" + c.text() + "' to '" + bad + "'", i, c.line(), true);
    }

    private static String uppercase(String name, Random rnd) {
        if (name.length() == 1) {
            return "#X";
        }
        int p = 1 + rnd.nextInt(name.length() - 1);
        char ch = name.charAt(p);
        char upper = Character.isLetter(ch) ? Character.toUpperCase(ch) : 'X';
        return name.substring(0, p) + upper + name.substring(p + 1);
    }

    private static String leadingZero(String num, Random rnd) {
        return num.startsWith("-") ? "-0" + num.substring(1) : "0" + num;
    }

    private static String spaceInside(String str, Random rnd) {
        int p = 1 + rnd.nextInt(str.length() - 1); // somewhere between the quotes
        return str.substring(0, p) + " " + str.substring(p);
    }

    private static boolean isOneOf(String text, String symbols) {
        return text.length() == 1 && symbols.indexOf(text.charAt(0)) >= 0;
    }

    private static List<Integer> indicesWhere(List<Chunk> cs, Predicate<Chunk> which) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < cs.size(); i++) {
            if (which.test(cs.get(i))) {
                out.add(i);
            }
        }
        return out;
    }
}
