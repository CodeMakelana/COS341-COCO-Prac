package spltest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

/**
 * Differential test for the 3a BOOL/BRANCH/LOOP translation (used by test/codegen/codegen-test.sh).
 *
 *   java -cp "out;out-test" spltest.ConditionProgram PROGRAM.txt EXPECTED.out SEED
 *
 * writes a random SPL program to PROGRAM.txt: 60 branches and 40 loops (all four kinds)
 * whose conditions are random nests of not/and/or over eq/larger/lesser. Java evaluates
 * the same conditions to work out the exact output the compiled program must print,
 * which goes to EXPECTED.out.
 */
public final class ConditionProgram {

    private static final int BRANCHES = 60;
    private static final int LOOPS = 40;
    private static final int LOOP_BOUND = 6; // every loop stops once #i reaches 6

    private final Random rng;
    private final Map<String, Integer> env = new HashMap<>();

    /** a BOOL as SPL text plus a Java evaluation of it over env */
    private record Bool(String spl, Predicate<Map<String, Integer>> value) {
    }

    /** a TERM operand: a variable (constant == null) or a number */
    private record Operand(String spl, Integer constant) {
        int value(Map<String, Integer> env) {
            return constant != null ? constant : env.get(spl);
        }
    }

    private ConditionProgram(long seed) {
        rng = new Random(seed);
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 3) {
            System.err.println("usage: ConditionProgram PROGRAM.txt EXPECTED.out SEED");
            System.exit(2);
        }
        new ConditionProgram(Long.parseLong(args[2])).write(Path.of(args[0]), Path.of(args[1]));
    }

    private int randomNumber() {
        return rng.nextInt(9) - 3; // -3 .. 5
    }

    private Operand operand(List<String> vars) {
        if (rng.nextBoolean()) {
            return new Operand(vars.get(rng.nextInt(vars.size())), null);
        }
        int n = randomNumber();
        return new Operand(Integer.toString(n), n);
    }

    private Bool bool(int depth, List<String> vars) {
        double r = rng.nextDouble();
        if (depth <= 0 || r < 0.3) {
            String op = List.of("eq", "larger", "lesser").get(rng.nextInt(3));
            Operand a = operand(vars);
            Operand b = operand(vars);
            Predicate<Map<String, Integer>> value = switch (op) {
                case "eq" -> e -> a.value(e) == b.value(e);
                case "larger" -> e -> a.value(e) > b.value(e);
                default -> e -> a.value(e) < b.value(e);
            };
            return new Bool(op + " ( " + a.spl() + " " + b.spl() + " )", value);
        }
        if (r < 0.5) {
            Bool inner = bool(depth - 1, vars);
            return new Bool("not ( " + inner.spl() + " )", inner.value().negate());
        }
        Bool left = bool(depth - 1, vars);
        Bool right = bool(depth - 1, vars);
        if (rng.nextBoolean()) {
            return new Bool("and ( " + left.spl() + " " + right.spl() + " )", left.value().and(right.value()));
        }
        return new Bool("or ( " + left.spl() + " " + right.spl() + " )", left.value().or(right.value()));
    }

    private void write(Path programFile, Path expectedFile) throws IOException {
        List<String> program = new ArrayList<>();
        StringBuilder expected = new StringBuilder();

        for (int n = 0; n < BRANCHES; n++) {
            int x = randomNumber();
            int y = randomNumber();
            env.put("#x", x);
            env.put("#y", y);
            program.add("#x = " + x + " ;");
            program.add("#y = " + y + " ;");
            Bool b = bool(rng.nextInt(5), List.of("#x", "#y"));
            program.add("if " + b.spl() + " then { print \"" + n + "t\" ; } else { print \"" + n + "e\" ; } ;");
            expected.append(n).append(b.value().test(env) ? "t" : "e");
        }

        for (int n = 0; n < LOOPS; n++) {
            int x = randomNumber();
            env.put("#x", x);
            Bool b = bool(rng.nextInt(4), List.of("#i", "#x"));
            program.add("#x = " + x + " ;");
            program.add("#i = 0 ;");
            program.add("print \"l" + n + ":\" ;");
            expected.append('l').append(n).append(':');
            int i = 0;
            switch (rng.nextInt(4)) {
                case 0 -> { // while: test first, run while true
                    program.add("while and ( lesser ( #i " + LOOP_BOUND + " ) " + b.spl()
                            + " ) do { #i = add ( #i 1 ) ; } ;");
                    while (i < LOOP_BOUND && holds(b, i)) {
                        i++;
                    }
                }
                case 1 -> { // until: test first, stop when true
                    program.add("until or ( larger ( #i " + (LOOP_BOUND - 1) + " ) " + b.spl()
                            + " ) do { #i = add ( #i 1 ) ; } ;");
                    while (!(i > LOOP_BOUND - 1 || holds(b, i))) {
                        i++;
                    }
                }
                case 2 -> { // do-while: body first, repeat while true
                    program.add("do { #i = add ( #i 1 ) ; } while and ( lesser ( #i " + LOOP_BOUND + " ) "
                            + b.spl() + " ) ;");
                    do {
                        i++;
                    } while (i < LOOP_BOUND && holds(b, i));
                }
                default -> { // do-until: body first, stop when true
                    program.add("do { #i = add ( #i 1 ) ; } until or ( larger ( #i " + (LOOP_BOUND - 1) + " ) "
                            + b.spl() + " ) ;");
                    do {
                        i++;
                    } while (!(i > LOOP_BOUND - 1 || holds(b, i)));
                }
            }
            program.add("print ( #i ) ;");
            expected.append(i);
        }

        Files.writeString(programFile, "#x #y #i :\n:\n" + String.join("\n", program) + "\n");
        Files.writeString(expectedFile, expected.toString());
    }

    /** the condition's value when the loop counter #i is i */
    private boolean holds(Bool b, int i) {
        env.put("#i", i);
        return b.value().test(env);
    }
}
