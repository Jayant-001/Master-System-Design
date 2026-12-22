import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import strategy.FixedWindowCounter;
import strategy.RateLimiter;
import strategy.SlidingWindowCounter;
import strategy.SlidingWindowLog;
import strategy.TokenBucket;

/**
 * Rate Limiter practice runner. Problem and rules: README.md
 *
 *   java src/App.java               all algorithms, your output only
 *   java src/App.java -e            + expected output and score
 *   java src/App.java log -e        one algorithm: fixed | log | counter | token
 *   java src/App.java log -e 6      one case
 */
public class App {

    // ─────────────────────────── Algorithms under test ───────────────────────────

    record Algo(String key, String name, Supplier<RateLimiter> create) {}

    static final List<Algo> ALGOS = List.of(
            new Algo("fixed",   "FixedWindowCounter",   FixedWindowCounter::new),
            new Algo("log",     "SlidingWindowLog",     SlidingWindowLog::new),
            new Algo("counter", "SlidingWindowCounter", SlidingWindowCounter::new),
            new Algo("token",   "TokenBucket",          TokenBucket::new));

    // ──────────────────────────────── Test cases ─────────────────────────────────
    // calls:    "client@timestamp", space separated, timestamp in seconds
    // expected: T = allowed, F = rejected. One string per algorithm, in ALGOS order.
    // Add your own cases at the end. A fresh limiter is created for every case.

    record Case(String name, String calls, String... expected) {}

    static final List<Case> CASES = List.of(
            //        name
            //        calls                                         fixed       log         counter     token
            new Case("Under the limit",
                     "a@0 a@10 a@20",                               "TTT",      "TTT",      "TTT",      "TTT"),
            new Case("Over the limit",
                     "a@0 a@1 a@2 a@3 a@4",                         "TTTFF",    "TTTFF",    "TTTFF",    "TTTFF"),
            new Case("Same timestamp repeated",
                     "a@5 a@5 a@5 a@5",                             "TTTF",     "TTTF",     "TTTF",     "TTTF"),
            new Case("Clients are independent",
                     "a@0 a@1 a@2 b@3 b@4 a@5 b@6 b@7",             "TTTTTFTF", "TTTTTFTF", "TTTTTFTF", "TTTTTFTF"),
            new Case("Rejected requests are not counted",
                     "a@0 a@1 a@2 a@30 a@30 a@30 a@61",             "TTTFFFT",  "TTTFFFT",  "TTTFFFT",  "TTTTFFT"),
            new Case("Boundary: a request from exactly 60s ago no longer counts",
                     "a@0 a@10 a@20 a@59 a@60 a@69 a@70",           "TTTFTTT",  "TTTFTFT",  "TTTFFTF",  "TTTTTTF"),
            new Case("Burst across a fixed-window boundary",
                     "a@50 a@55 a@59 a@60 a@61 a@62",               "TTTTTT",   "TTTFFF",   "TTTFTF",   "TTTFFF"),
            new Case("Next minute after hitting the limit",
                     "a@0 a@1 a@2 a@3 a@60 a@61 a@62 a@63",         "TTTFTTTF", "TTTFTTTF", "TTTFFTFF", "TTTFTTTF"),
            new Case("Steady rate: one request every 20s",
                     "a@0 a@20 a@40 a@60 a@80 a@100 a@120",         "TTTTTTT",  "TTTTTTT",  "TTTFTTT",  "TTTTTTT"),
            new Case("Partial refill time carries over",
                     "a@0 a@1 a@2 a@30 a@45 a@55",                  "TTTFFF",   "TTTFFF",   "TTTFFF",   "TTTTTF"),
            new Case("Long idle gap",
                     "a@0 a@1 a@2 a@1000 a@1001 a@1002 a@1003",     "TTTTTTF",  "TTTTTTF",  "TTTTTTF",  "TTTTTTF"),
            new Case("Gap of more than one window: older windows are forgotten",
                     "a@0 a@1 a@2 a@130 a@131 a@132",               "TTTTTT",   "TTTTTT",   "TTTTTT",   "TTTTTT"));

    // ───────────────────────────────── Runner ────────────────────────────────────
    // You don't need to edit below this line.

    record Result(String out, boolean todo, String error) {}

    public static void main(String[] args) {
        boolean showExpected = false;
        String onlyAlgo = null;
        int onlyCase = 0;
        for (String arg : args) {
            if (arg.equals("-e")) showExpected = true;
            else if (arg.matches("\\d+")) onlyCase = Integer.parseInt(arg);
            else onlyAlgo = arg;
        }
        checkCases();
        if (onlyCase > CASES.size()) {
            System.out.println("No case " + onlyCase + ". There are " + CASES.size() + " cases.");
            return;
        }

        String algoFilter = onlyAlgo;
        if (algoFilter != null && ALGOS.stream().noneMatch(x -> x.key().equals(algoFilter))) {
            System.out.println("Unknown algorithm '" + algoFilter + "'. Use one of: " + keys());
            return;
        }

        System.out.println("T = allowed · F = rejected");
        List<String> summary = new ArrayList<>();
        for (int a = 0; a < ALGOS.size(); a++) {
            Algo algo = ALGOS.get(a);
            if (onlyAlgo != null && !algo.key().equals(onlyAlgo)) continue;

            System.out.println("\n━━━━━━━━━━ " + algo.name() + " ━━━━━━━━━━");
            int passed = 0, ran = 0;
            String status = null;
            for (int c = 0; c < CASES.size(); c++) {
                if (onlyCase != 0 && onlyCase != c + 1) continue;
                Case tc = CASES.get(c);
                Result r = run(algo.create(), tc.calls());
                if (r.todo()) {
                    status = "⏳ not implemented";
                    System.out.println("  ⏳ not implemented yet");
                    break;
                }
                ran++;
                if (print(c + 1, tc, r, tc.expected()[a], showExpected)) passed++;
            }
            if (status == null) {
                status = showExpected
                        ? String.format("%d/%d %s", passed, ran, passed == ran ? "✅" : "❌")
                        : "ran " + ran + " case(s)";
            }
            summary.add(String.format("  %-22s %s", algo.name(), status));
        }

        System.out.println("\n━━━━━━━━━━ Summary ━━━━━━━━━━");
        summary.forEach(System.out::println);
        if (!showExpected) System.out.println("\n  Expected output is hidden. Add -e to compare.");
    }

    static Result run(Supplier<RateLimiter> create, String calls) {
        String[] parts = split(calls);
        RateLimiter limiter;
        try {
            limiter = create.get();
        } catch (UnsupportedOperationException e) {
            return new Result("", true, null);
        } catch (RuntimeException e) {
            return new Result("!".repeat(parts.length), false, "constructor → " + e);
        }

        StringBuilder out = new StringBuilder();
        String error = null;
        for (String call : parts) {
            String[] p = call.split("@");
            try {
                out.append(limiter.isAllowed(p[0], Long.parseLong(p[1])) ? 'T' : 'F');
            } catch (UnsupportedOperationException e) {
                return new Result("", true, null);
            } catch (RuntimeException e) {
                out.append('!');
                if (error == null) error = call + " → " + e;
            }
        }
        return new Result(out.toString(), false, error);
    }

    static boolean print(int no, Case tc, Result r, String expected, boolean showExpected) {
        String[] calls = split(tc.calls());
        boolean ok = r.out().equals(expected);

        System.out.println("\nCase " + no + " · " + tc.name() + (showExpected ? (ok ? "  ✅" : "  ❌") : ""));
        System.out.println(row("calls", calls, calls));
        System.out.println(row("you", chars(r.out()), calls));
        if (showExpected) {
            System.out.println(row("expected", chars(expected), calls));
            if (!ok) System.out.println(row("", diff(r.out(), expected), calls));
        }
        if (r.error() != null) System.out.println("  💥 " + r.error());
        return ok;
    }

    static String row(String label, String[] cells, String[] calls) {
        StringBuilder sb = new StringBuilder(String.format("  %-10s", label));
        for (int i = 0; i < calls.length; i++) {
            String cell = i < cells.length ? cells[i] : "";
            sb.append(String.format("%-" + (calls[i].length() + 2) + "s", cell));
        }
        return sb.toString().stripTrailing();
    }

    static String[] chars(String s) {
        return s.split("");
    }

    static String[] diff(String you, String expected) {
        String[] marks = new String[expected.length()];
        for (int i = 0; i < marks.length; i++) {
            marks[i] = i < you.length() && you.charAt(i) == expected.charAt(i) ? "" : "^";
        }
        return marks;
    }

    static String[] split(String calls) {
        return calls.trim().split("\\s+");
    }

    static String keys() {
        return String.join(" | ", ALGOS.stream().map(Algo::key).toList());
    }

    static void checkCases() {
        for (int c = 0; c < CASES.size(); c++) {
            Case tc = CASES.get(c);
            int n = split(tc.calls()).length;
            if (tc.expected().length != ALGOS.size()) {
                throw new IllegalStateException("Case " + (c + 1) + ": needs " + ALGOS.size()
                        + " expected strings (" + keys() + ")");
            }
            for (String e : tc.expected()) {
                if (e.length() != n || !e.matches("[TF]+")) {
                    throw new IllegalStateException("Case " + (c + 1) + ": expected \"" + e
                            + "\" must be " + n + " characters of T/F");
                }
            }
        }
    }
}
