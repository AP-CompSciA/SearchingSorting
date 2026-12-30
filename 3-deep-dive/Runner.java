import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.*;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Serves /web and checks Levels.java. Students do not need to edit this file. */
public class Runner {

    public static void main(String[] args) throws Exception {
        if (args.length == 3 && args[0].equals("--check")) {   // child process
            Files.writeString(Path.of(args[2]), check(Integer.parseInt(args[1])));
            System.exit(0);
        }
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        server.createContext("/", Runner::handle);
        server.start();
        System.out.println("Deep Dive running at http://localhost:" + port);
    }

    // ---------- web server ----------

    private static void handle(HttpExchange ex) throws IOException {
        try (ex) {
            String path = ex.getRequestURI().getPath();
            if (path.equals("/run") && ex.getRequestMethod().equals("POST")) {
                String query = String.valueOf(ex.getRequestURI().getQuery());
                String json = query.matches("level=[1-8]") ? run(query.substring(6)) : error("Unknown dive.");
                send(ex, 200, "application/json", json.getBytes(StandardCharsets.UTF_8));
                return;
            }
            String file = switch (path) {
                case "/", "/index.html" -> "index.html";
                case "/style.css" -> "style.css";
                case "/app.js" -> "app.js";
                default -> null;
            };
            if (file == null) {
                send(ex, 404, "text/plain", "Not found".getBytes());
                return;
            }
            String type = file.endsWith(".css") ? "text/css"
                    : file.endsWith(".js") ? "text/javascript" : "text/html";
            send(ex, 200, type + "; charset=utf-8", Files.readAllBytes(Path.of("web", file)));
        }
    }

    private static void send(HttpExchange ex, int status, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, body.length);
        ex.getResponseBody().write(body);
    }

    /** Recompiles the student file, then checks them in a separate JVM so bad loops can be stopped. */
    private static String run(String level) {
        Path dir = null;
        try {
            dir = Files.createTempDirectory("deepdive");
            JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
            if (compiler == null) return error("No compiler found. Run this with a JDK.");
            ByteArrayOutputStream errors = new ByteArrayOutputStream();
            if (compiler.run(null, null, errors, "-d", dir.toString(), "Levels.java") != 0) {
                return error("Compile error:\n" + errors);
            }
            Path out = dir.resolve("result.json");
            Path log = dir.resolve("console.txt");
            String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            String classPath = dir + File.pathSeparator + System.getProperty("java.class.path");
            Process p = new ProcessBuilder(java, "-Xmx128m", "-cp", classPath,
                    "Runner", "--check", level, out.toString())
                    .redirectErrorStream(true).redirectOutput(log.toFile()).start();
            if (!p.waitFor(5, TimeUnit.SECONDS)) {
                p.destroyForcibly().waitFor();
                return error("Timed out after 5 seconds. Check for an infinite loop.");
            }
            if (!Files.exists(out)) return error("Your program stopped early.");
            String printed;
            try (InputStream in = Files.newInputStream(log)) {
                printed = new String(in.readNBytes(4000), StandardCharsets.UTF_8);
            }
            printed = printed.replaceAll("(?m)^Picked up .*\\R", "");   // JVM startup notices
            String json = Files.readString(out);
            return json.substring(0, json.length() - 1) + ",\"console\":" + quote(printed) + "}";
        } catch (Exception e) {
            return error("Runner error: " + e);
        } finally {
            if (dir != null) delete(dir.toFile());
        }
    }

    private static void delete(File f) {
        File[] children = f.listFiles();
        if (children != null) for (File c : children) delete(c);
        f.delete();
    }

    // ---------- dive checks (run in the child process) ----------

    private static final Random RNG = new Random();
    private static final List<String> CASES = new ArrayList<>();
    private static boolean allPassed = true;

    private static String check(int level) throws IOException {
        switch (level) {
            case 1 -> { requireRecursion("sumTo"); sums(); }
            case 2 -> { requireRecursion("sumDigits"); digits(); }
            case 3 -> { requireRecursion("reverse"); reverses(); }
            case 4 -> { requireRecursion("sumFrom"); readings(); }
            case 5 -> { requireRecursion("isPalindrome"); palindromes(); }
            case 6 -> { requireRecursion("binarySearch"); searches(); }
            case 7 -> { requireNoSort("merge"); merges(); }
            default -> { requireMergeSort(); mergeSorts(); }
        }
        return "{\"pass\":" + allPassed + ",\"error\":\"\",\"cases\":[" + String.join(",", CASES) + "]}";
    }

    // ---------- how the method is written ----------

    /** The bodies of every method with this name in Levels.java, without comments, Strings or chars. */
    private static String body(String method) throws IOException {
        String code = Pattern.compile("//[^\\n]*|/\\*.*?\\*/|\"(\\\\.|[^\"\\\\\\n])*\"|'(\\\\.|[^'\\\\\\n])+'",
                Pattern.DOTALL).matcher(Files.readString(Path.of("Levels.java"))).replaceAll(" ");
        Matcher m = Pattern.compile("\\bstatic\\s+[\\w\\[\\]]+\\s+" + method + "\\s*\\([^)]*\\)[^{;]*\\{").matcher(code);
        StringBuilder found = new StringBuilder();
        while (m.find()) {
            int depth = 1, i = m.end();
            for (; i < code.length() && depth > 0; i++) {
                if (code.charAt(i) == '{') depth++;
                else if (code.charAt(i) == '}') depth--;
            }
            found.append(code, m.end(), i).append('\n');
        }
        return found.toString();
    }

    private static int calls(String body, String method) {
        Matcher m = Pattern.compile("(?:(?<![\\w.])|\\bLevels\\.)" + method + "\\s*\\(").matcher(body);
        int count = 0;
        while (m.find()) count++;
        return count;
    }

    private static boolean loops(String body) {
        return Pattern.compile("\\b(for|while)\\b").matcher(body).find();
    }

    private static boolean librarySort(String body) {
        return Pattern.compile("\\.\\s*(sort|parallelSort|sorted)\\s*\\(").matcher(body).find();
    }

    private static void requireRecursion(String method) throws IOException {
        String body = body(method);
        rule("uses recursion", calls(body, method) == 0 ? method + " should call itself, but it does not yet."
                : loops(body) ? method + " should have no loops. Let the recursive call do the repeating." : null);
    }

    private static void requireNoSort(String method) throws IOException {
        rule("your own merging", librarySort(body(method))
                ? "Expected your own merging, but " + method + " calls a library sort." : null);
    }

    private static void requireMergeSort() throws IOException {
        String body = body("mergeSort");
        String problem = null;
        if (calls(body, "mergeSort") < 2) {
            problem = "Expected mergeSort to call itself twice (once per half), found " + calls(body, "mergeSort") + ".";
        } else if (calls(body, "merge") == 0) {
            problem = "Expected mergeSort to call your merge method from Dive 7.";
        } else if (loops(body)) {
            problem = "mergeSort should have no loops. The loops belong in merge.";
        } else if (librarySort(body) || librarySort(body("merge"))) {
            problem = "Remove the library sort and write the sorting yourself.";
        }
        rule("is a merge sort", problem);
    }

    private static void rule(String name, String problem) {
        record(name, "How your method is written", problem);
    }

    // ---------- test cases ----------

    private static void sums() {
        for (int n : new int[]{0, 1, 2, 5, 10, 500, 2 + RNG.nextInt(90), 2 + RNG.nextInt(90)}) {
            returns("sumTo(" + n + ")", n * (n + 1) / 2, "sumTo", n);
        }
    }

    private static void digits() {
        for (int n : new int[]{0, 7, 10, 472, 1000, 99999, 2000000000,
                RNG.nextInt(1000000), RNG.nextInt(1000000)}) {
            int want = 0;
            for (char c : String.valueOf(n).toCharArray()) want += c - '0';
            returns("sumDigits(" + n + ")", want, "sumDigits", n);
        }
    }

    private static void reverses() {
        for (String s : new String[]{"", "a", "ab", "submarine", "level", "Deep Sea", word(6), word(9)}) {
            returns("reverse(\"" + s + "\")", new StringBuilder(s).reverse().toString(), "reverse", s);
        }
    }

    private static void readings() {
        int[] some = {4, 9, 2, 7};
        reading(some, 0);
        reading(some, 1);
        reading(some, 3);
        reading(some, 4);   // just past the end
        reading(new int[]{}, 0);
        reading(new int[]{-3, 8, -10}, 0);
        for (int n = 0; n < 3; n++) reading(RNG.ints(8, 1, 50).toArray(), RNG.nextInt(8));
    }

    private static void reading(int[] data, int index) {
        int want = 0;
        for (int i = index; i < data.length; i++) want += data[i];
        returns("sumFrom(" + Arrays.toString(data) + ", " + index + ")", want, "sumFrom", data.clone(), index);
    }

    private static void palindromes() {
        String half = word(4);
        String mirror = new StringBuilder(half).reverse().toString();
        for (String s : new String[]{"", "a", "aa", "ab", "kayak", "noon", "diver", "abca", "abcdba", "Anna",
                half + mirror, half + "q" + mirror, half + "xy" + mirror}) {
            boolean want = new StringBuilder(s).reverse().toString().equals(s);
            returns("isPalindrome(\"" + s + "\")", want, "isPalindrome", new String(s));
        }
    }

    private static void searches() {
        int[] data = {3, 8, 12, 20, 31, 44, 59};
        for (int target : data) search(data, target, 0, 6);
        search(data, 1, 0, 6);
        search(data, 99, 0, 6);
        search(data, 25, 0, 6);
        search(data, 3, 2, 5);    // in the array, but left of low
        search(data, 59, 2, 5);   // in the array, but right of high
        search(data, 31, 2, 5);
        search(new int[]{}, 5, 0, -1);
        int[] random = RNG.ints(1, 1000).distinct().limit(12).sorted().toArray();
        search(random, random[RNG.nextInt(12)], 0, 11);
        // So long that checking one value per call runs out of memory for calls.
        int[] trench = new int[5_000_000];
        Arrays.setAll(trench, i -> 2 * i);
        int target = 2 * (trench.length - 2);
        returns("binarySearch(5,000,000 depths, " + target + ", 0, 4999999)", trench.length - 2,
                "binarySearch", trench, target, 0, trench.length - 1);
    }

    private static void search(int[] data, int target, int low, int high) {
        int want = -1;
        for (int i = low; i <= high; i++) if (data[i] == target) want = i;
        returns("binarySearch(" + Arrays.toString(data) + ", " + target + ", " + low + ", " + high + ")",
                want, "binarySearch", data.clone(), target, low, high);
    }

    private static void merges() {
        merge(new int[]{2, 9, 4, 7}, 0, 1, 3);
        merge(new int[]{5, 6, 1, 2}, 0, 1, 3);
        merge(new int[]{1, 2, 5, 6}, 0, 1, 3);
        merge(new int[]{8, 3}, 0, 0, 1);
        merge(new int[]{4, 10, 12, 1}, 0, 2, 3);
        merge(new int[]{7, 1, 2, 3}, 0, 0, 3);
        merge(new int[]{3, 3, 8, 3, 8}, 0, 2, 4);
        merge(new int[]{99, 0, 5, 9, 2, 6, -4}, 2, 3, 5);   // only the middle part
        for (int n = 0; n < 4; n++) {
            int[] data = RNG.ints(12, 1, 40).toArray();
            int low = RNG.nextInt(3), mid = 4 + RNG.nextInt(3), high = 8 + RNG.nextInt(4);
            Arrays.sort(data, low, mid + 1);
            Arrays.sort(data, mid + 1, high + 1);
            merge(data, low, mid, high);
        }
    }

    private static void merge(int[] start, int low, int mid, int high) {
        sorted("merge", start, low, high, low, mid, high);
    }

    private static void mergeSorts() {
        int[][] all = {{38, 27, 43, 3, 9, 82, 10}, {2, 1}, {1, 2, 3, 4}, {9, 7, 5, 3, 1}, {4, 2, 4, 1, 2},
                {0, -4, 7, -4}, {5}, {}};
        for (int[] data : all) sorted("mergeSort", data, 0, data.length - 1, 0, data.length - 1);
        sorted("mergeSort", new int[]{9, 8, 7, 6, 5, 4}, 1, 4, 1, 4);   // only the middle part
        for (int n = 0; n < 4; n++) {
            int[] data = RNG.ints(6 + RNG.nextInt(9), 1, 60).toArray();
            sorted("mergeSort", data, 0, data.length - 1, 0, data.length - 1);
        }
    }

    /** Checks a void method that should sort data from index low to index high and leave the rest. */
    private static void sorted(String method, int[] start, int low, int high, int... indexes) {
        int[] want = start.clone();
        Arrays.sort(want, low, high + 1);
        int[] given = start.clone();
        Object[] args = new Object[indexes.length + 1];
        args[0] = given;
        for (int i = 0; i < indexes.length; i++) args[i + 1] = indexes[i];
        StringJoiner label = new StringJoiner(", ", method + "(" + Arrays.toString(start) + ", ", ")");
        for (int i : indexes) label.add(String.valueOf(i));
        String problem;
        try {
            call(method, args);
            problem = Arrays.equals(want, given) ? null
                    : "Expected " + Arrays.toString(want) + ", got " + Arrays.toString(given) + ".";
        } catch (Exception e) {
            problem = explain(e);
        }
        record(method + " range " + low + " to " + high, label.toString(), problem);
    }

    /** Checks a method that returns a value and must not change any array it is given. */
    private static void returns(String label, Object want, String method, Object... args) {
        int[] before = args[0] instanceof int[] a ? a.clone() : null;
        String problem;
        try {
            Object got = call(method, args);
            if (!Objects.equals(want, got)) problem = "Expected " + show(want) + ", got " + show(got) + ".";
            else if (before != null && !Arrays.equals(before, (int[]) args[0])) {
                problem = "Expected the array to stay the same, but your method changed it.";
            } else problem = null;
        } catch (Exception e) {
            problem = explain(e);
        }
        record(method, label, problem);
    }

    private static String explain(Exception e) {
        if (!(e instanceof InvocationTargetException)) {
            return "Could not call your method. Keep its original header. " + e;
        }
        Throwable cause = e.getCause();
        if (cause instanceof StackOverflowError) {
            return "StackOverflowError: too many calls. Does every path reach a base case, "
                    + "and is each call working on a smaller problem?";
        }
        String where = "";
        for (StackTraceElement s : cause.getStackTrace()) {
            if ("Levels.java".equals(s.getFileName())) {
                where = " (Levels.java line " + s.getLineNumber() + ")";
                break;
            }
        }
        return cause.getClass().getSimpleName() + where + ": " + cause.getMessage();
    }

    private static void record(String name, String call, String problem) {
        allPassed &= problem == null;
        CASES.add("{\"name\":" + quote(name) + ",\"call\":" + quote(call) + ",\"pass\":" + (problem == null)
                + ",\"detail\":" + quote(problem == null ? "Passed." : problem) + "}");
    }

    private static Object call(String name, Object... args) throws Exception {
        for (Method m : Class.forName("Levels").getDeclaredMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length
                    && Modifier.isPublic(m.getModifiers())) return m.invoke(null, args);
        }
        throw new NoSuchMethodException(name);
    }

    private static String show(Object o) {
        return o instanceof String s ? "\"" + s + "\"" : String.valueOf(o);
    }

    private static String word(int length) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < length; i++) b.append((char) ('a' + RNG.nextInt(26)));
        return b.toString();
    }

    private static String error(String message) {
        return "{\"pass\":false,\"error\":" + quote(message) + ",\"cases\":[]}";
    }

    private static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char ch : s.toCharArray()) {
            if (ch == '"' || ch == '\\') b.append('\\').append(ch);
            else if (ch == '\n') b.append("\\n");
            else if (ch < 32) b.append(String.format("\\u%04x", (int) ch));
            else b.append(ch);
        }
        return b.append('"').toString();
    }
}
