import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.*;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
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
        System.out.println("Sorting Library running at http://localhost:" + port);
    }

    // ---------- web server ----------

    private static void handle(HttpExchange ex) throws IOException {
        try (ex) {
            String path = ex.getRequestURI().getPath();
            if (path.equals("/run") && ex.getRequestMethod().equals("POST")) {
                String query = String.valueOf(ex.getRequestURI().getQuery());
                String json = query.matches("level=[1-8]") ? run(query.substring(6)) : error("Unknown task.");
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
            dir = Files.createTempDirectory("sortinglibrary");
            JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
            if (compiler == null) return error("No compiler found. Run this with a JDK.");
            String banned = librarySort(Files.readString(Path.of("Levels.java")));
            if (banned != null) return error(banned);
            ByteArrayOutputStream errors = new ByteArrayOutputStream();
            if (compiler.run(null, null, errors, "-d", dir.toString(), "Levels.java", "Book.java") != 0) {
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

    /** Sorting levels would be pointless with a library sort, so look for one outside comments and Strings. */
    private static String librarySort(String source) {
        String code = Pattern.compile("//[^\\n]*|/\\*.*?\\*/|\"(\\\\.|[^\"\\\\\\n])*\"", Pattern.DOTALL)
                .matcher(source).replaceAll(m -> m.group().replaceAll("[^\\n]", ""));
        Matcher m = Pattern.compile("\\.\\s*(sort|sorted|parallelSort)\\s*\\(|::\\s*(sort|sorted|parallelSort)\\b")
                .matcher(code);
        if (!m.find()) return null;
        long line = code.substring(0, m.start()).chars().filter(c -> c == '\n').count() + 1;
        return "Levels.java line " + line + " calls a library sort. Remove it and write the sorting yourself.";
    }

    // ---------- task checks (run in the child process) ----------

    private static final Random RNG = new Random();
    private static final List<String> CASES = new ArrayList<>();
    private static boolean allPassed = true;

    private static String check(int level) {
        switch (level) {
            case 1 -> swaps();
            case 2 -> smallest();
            case 3 -> selectionSteps();
            case 4 -> sorts("selectionSort");
            case 5 -> insertSteps();
            case 6 -> sorts("insertionSort");
            case 7 -> shifts();
            default -> books();
        }
        return "{\"pass\":" + allPassed + ",\"error\":\"\",\"cases\":[" + String.join(",", CASES) + "]}";
    }

    private static void swaps() {
        swap("two ends", new int[]{40, 10, 30, 20}, 0, 3);
        swap("neighbors", new int[]{40, 10, 30, 20}, 1, 2);
        swap("later index first", new int[]{8, 6, 4, 2}, 3, 1);
        swap("same spot twice", new int[]{5, 9, 7}, 1, 1);
        swap("equal values", new int[]{6, 2, 6}, 0, 2);
        for (int n = 1; n <= 3; n++) {
            int[] shelf = random(8);
            int i = RNG.nextInt(8);
            swap("random shelf " + n, shelf, i, (i + 1 + RNG.nextInt(7)) % 8);
        }
    }

    private static void swap(String name, int[] start, int i, int j) {
        int[] want = start.clone();
        want[i] = start[j];
        want[j] = start[i];
        changes(name, "swap", start, want, "i = " + i + ", j = " + j, new int[]{i, j}, i, j);
    }

    private static void smallest() {
        smallest("whole shelf", new int[]{30, 20, 50, 10, 40}, 0);
        smallest("smallest is first", new int[]{3, 8, 5}, 0);
        smallest("smaller value before start", new int[]{1, 9, 7, 8}, 1);
        smallest("tie", new int[]{9, 4, 6, 4}, 0);
        smallest("tie with a value before start", new int[]{2, 7, 2, 5}, 1);
        smallest("negative numbers", new int[]{0, -3, -8, 2}, 0);
        smallest("start at the last book", new int[]{1, 2, 3}, 2);
        smallest("one book", new int[]{12}, 0);
        for (int n = 1; n <= 4; n++) smallest("random shelf " + n, random(9), RNG.nextInt(6));
    }

    private static void smallest(String name, int[] start, int from) {
        int want = minIndex(start, from);
        test(name, () -> {
            int[] given = start.clone();
            int got = (int) call("indexOfSmallest", given, from);
            String input = "Shelf " + Arrays.toString(start) + ", start = " + from + ". ";
            expect(got == want, input + "Expected index " + want + ", got " + got + ".");
            expect(Arrays.equals(given, start), input + "Your method changed the shelf to "
                    + Arrays.toString(given) + ". It should only read it.");
        }, new String[]{"shelf"}, new String[][]{text(start)}, new int[]{0, want});
    }

    private static void selectionSteps() {
        selectionStep("first step", new int[]{30, 20, 50, 10, 40}, 0);
        selectionStep("middle step", new int[]{10, 20, 50, 40, 30}, 2);
        selectionStep("already in place", new int[]{1, 2, 9, 7}, 1);
        selectionStep("last index", new int[]{1, 2, 3}, 2);
        selectionStep("tie for smallest", new int[]{8, 3, 5, 3}, 0);
        selectionStep("several smaller values", new int[]{9, 7, 5, 3, 1}, 0);
        selectionStep("negative numbers", new int[]{4, -2, -9, 0}, 0);
        for (int n = 1; n <= 4; n++) selectionStep("random shelf " + n, random(8), RNG.nextInt(5));
    }

    private static void selectionStep(String name, int[] start, int i) {
        int m = minIndex(start, i);
        int[] want = start.clone();
        want[i] = start[m];
        want[m] = start[i];
        changes(name, "selectionStep", start, want, "i = " + i, new int[]{i}, i);
    }

    private static void insertSteps() {
        insertStep("slides into the middle", new int[]{10, 30, 50, 20}, 3);
        insertStep("slides to the front", new int[]{20, 30, 40, 10}, 3);
        insertStep("already fits", new int[]{10, 20, 30}, 2);
        insertStep("index 0", new int[]{7, 3, 5}, 0);
        insertStep("index 1", new int[]{7, 3, 5}, 1);
        insertStep("books after i stay put", new int[]{20, 40, 30, 10, 5}, 2);
        insertStep("equal value", new int[]{2, 4, 6, 4}, 3);
        insertStep("negative numbers", new int[]{-5, 0, 8, -9}, 3);
        for (int n = 1; n <= 4; n++) {
            int[] shelf = random(8);
            int i = 2 + RNG.nextInt(5);
            Arrays.sort(shelf, 0, i);
            insertStep("random shelf " + n, shelf, i);
        }
    }

    private static void insertStep(String name, int[] start, int i) {
        int[] want = start.clone();
        Arrays.sort(want, 0, i + 1);
        changes(name, "insertStep", start, want, "i = " + i, new int[]{i}, i);
    }

    private static void sorts(String method) {
        int[][] shelves = {{30, 10, 50, 20, 40}, {2, 1}, {1, 2, 3, 4}, {9, 7, 5, 3, 1}, {4, 2, 4, 1, 2},
                {6, 6, 6}, {0, -4, 7, -4}, {2, 3, 4, 1}, {9, 1, 2, 3}, {1, 2, 4, 3}, {5}, {}};
        String[] names = {"mixed up", "two books", "already sorted", "backwards", "repeated values",
                "all the same", "negative numbers", "smallest is last", "largest is first", "last two swapped",
                "one book", "empty shelf"};
        for (int i = 0; i < shelves.length; i++) sort(names[i], method, shelves[i]);
        for (int n = 1; n <= 4; n++) sort("random shelf " + n, method, random(6 + RNG.nextInt(7)));
    }

    private static void sort(String name, String method, int[] start) {
        int[] want = start.clone();
        Arrays.sort(want);
        changes(name, method, start, want, "", new int[]{});
    }

    /** Checks a void method that rearranges the shelf, by comparing the whole array afterwards. */
    private static void changes(String name, String method, int[] start, int[] want, String values,
                                int[] mark, Object... extra) {
        int[] given = start.clone();
        Object[] args = new Object[extra.length + 1];
        args[0] = given;
        System.arraycopy(extra, 0, args, 1, extra.length);
        String[][] rows = {text(start), text(given), text(want)};
        test(name, () -> {
            try {
                call(method, args);
            } finally {
                rows[1] = text(given);   // show what the method left behind, even after a crash
            }
            expect(Arrays.equals(want, given), "Shelf " + Arrays.toString(start)
                    + (values.isEmpty() ? "" : ", " + values) + ". Expected " + Arrays.toString(want)
                    + ", got " + Arrays.toString(given) + ".");
        }, new String[]{"start", "yours", "goal"}, rows, mark);
    }

    private static void shifts() {
        shifts("mixed up", new int[]{30, 10, 50, 20, 40});
        shifts("already sorted", new int[]{1, 2, 3, 4, 5});
        shifts("backwards", new int[]{5, 4, 3, 2, 1});
        shifts("one pair swapped", new int[]{1, 3, 2, 4});
        shifts("smallest is last", new int[]{2, 3, 4, 5, 1});
        shifts("all the same", new int[]{7, 7, 7});
        shifts("repeated values", new int[]{3, 1, 3, 1});
        shifts("one book", new int[]{9});
        shifts("empty shelf", new int[]{});
        for (int n = 1; n <= 4; n++) shifts("random shelf " + n, random(6 + RNG.nextInt(7)));
    }

    private static void shifts(String name, int[] start) {
        int count = 0;   // each pair in the wrong order costs exactly one shift
        for (int i = 0; i < start.length; i++) {
            for (int j = i + 1; j < start.length; j++) if (start[i] > start[j]) count++;
        }
        int want = count;
        int[] sorted = start.clone();
        Arrays.sort(sorted);
        int[] given = start.clone();
        String[][] rows = {text(start), text(given), text(sorted)};
        test(name, () -> {
            int got;
            try {
                got = (int) call("countShifts", given);
            } finally {
                rows[1] = text(given);
            }
            String input = "Shelf " + Arrays.toString(start) + ". ";
            expect(got == want, input + "Expected " + want + " shifts, got " + got + ".");
            expect(Arrays.equals(sorted, given), input + "The count is right, but the shelf should end as "
                    + Arrays.toString(sorted) + ", not " + Arrays.toString(given) + ".");
        }, new String[]{"start", "yours", "goal"}, rows);
    }

    private static void books() {
        books("mixed up", 320, 150, 480, 90);
        books("already sorted", 100, 200, 300);
        books("backwards", 400, 300, 200, 100);
        books("two with the same pages", 200, 100, 200, 50);
        books("tie at the front", 300, 300, 100);
        books("all the same", 120, 120, 120);
        books("one book", 75);
        books("empty cart");
        for (int n = 1; n <= 4; n++) {
            books("random cart " + n, RNG.ints(5 + RNG.nextInt(4), 1, 7).map(p -> 50 * p).toArray());
        }
    }

    private static void books(String name, int... pages) {
        String[] titles = {"Atlas", "Bees", "Comets", "Dunes", "Echoes", "Ferns", "Glaciers", "Harbors"};
        List<Book> start = new ArrayList<>();
        for (int i = 0; i < pages.length; i++) start.add(new Book(titles[i], pages[i]));
        List<Book> want = new ArrayList<>(start);
        want.sort(Comparator.comparingInt(Book::getPages));
        ArrayList<Book> given = new ArrayList<>(start);
        String[][] rows = {labels(start), labels(given), labels(want)};
        test(name, () -> {
            try {
                call("sortByPages", given);
            } finally {
                rows[1] = labels(given);
            }
            String input = "Cart " + describe(start) + ". ";
            expect(given.size() == start.size(), input + "Expected " + start.size() + " books, got "
                    + given.size() + ".");
            for (Book b : given) {
                expect(b != null && start.contains(b), input
                        + "Move the Book objects you were given. Do not create new ones or add null.");
            }
            expect(new HashSet<>(given).size() == start.size(), input + "Expected each book once, got "
                    + describe(given) + ".");
            expect(given.equals(want), input + "Expected " + describe(want) + ", got " + describe(given) + ".");
        }, new String[]{"start", "yours", "goal"}, rows);
    }

    private static String[] labels(List<Book> books) {
        return books.stream().map(b -> b == null ? "null" : b.getTitle() + " " + b.getPages()).toArray(String[]::new);
    }

    private static String describe(List<Book> books) {
        return "[" + String.join(", ", labels(books)) + "]";
    }

    private interface Test {
        void run() throws Exception;
    }

    /** Runs one case. A failure or crash is recorded, and the other cases still run. */
    private static void test(String name, Test body, String[] rowNames, String[][] rows, int... mark) {
        String problem = null;
        try {
            body.run();
        } catch (AssertionError e) {
            problem = e.getMessage();
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            String where = "";
            for (StackTraceElement s : cause.getStackTrace()) {
                if ("Levels.java".equals(s.getFileName())) {
                    where = " (Levels.java line " + s.getLineNumber() + ")";
                    break;
                }
            }
            problem = cause.getClass().getSimpleName() + where + ": " + cause.getMessage();
        } catch (Exception e) {
            problem = "Could not call your method. Keep its original header. " + e;
        }
        allPassed &= problem == null;
        StringJoiner marks = new StringJoiner(",", "[", "]");
        for (int m : mark) marks.add(String.valueOf(m));
        CASES.add("{\"name\":" + quote(name) + ",\"pass\":" + (problem == null)
                + ",\"detail\":" + quote(problem == null ? "Passed." : problem)
                + ",\"rows\":" + gridJson(new String[][]{rowNames}).replaceAll("^\\[|\\]$", "")
                + ",\"grid\":" + gridJson(rows) + ",\"marks\":" + marks + "}");
    }

    private static void expect(boolean ok, String problem) {
        if (!ok) throw new AssertionError(problem);
    }

    private static Object call(String name, Object... args) throws Exception {
        for (Method m : Class.forName("Levels").getDeclaredMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) return m.invoke(null, args);
        }
        throw new NoSuchMethodException(name);
    }

    // ---------- helpers ----------

    private static int[] random(int length) {
        return RNG.ints(length, 1, 40).toArray();
    }

    private static int minIndex(int[] a, int from) {
        int best = from;
        for (int i = from + 1; i < a.length; i++) if (a[i] < a[best]) best = i;
        return best;
    }

    private static String[] text(int[] a) {
        return Arrays.stream(a).mapToObj(String::valueOf).toArray(String[]::new);
    }

    private static String error(String message) {
        return "{\"pass\":false,\"error\":" + quote(message) + ",\"cases\":[]}";
    }

    private static String gridJson(String[][] grid) {
        List<String> rows = new ArrayList<>();
        for (String[] row : grid) {
            rows.add("[" + String.join(",", Arrays.stream(row).map(Runner::quote).toList()) + "]");
        }
        return "[" + String.join(",", rows) + "]";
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
