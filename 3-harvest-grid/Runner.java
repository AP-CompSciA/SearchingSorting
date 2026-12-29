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
        System.out.println("Harvest Grid running at http://localhost:" + port);
    }

    // ---------- web server ----------

    private static void handle(HttpExchange ex) throws IOException {
        try (ex) {
            String path = ex.getRequestURI().getPath();
            if (path.equals("/run") && ex.getRequestMethod().equals("POST")) {
                String query = String.valueOf(ex.getRequestURI().getQuery());
                String json = query.matches("level=[1-9]") ? run(query.substring(6)) : error("Unknown job.");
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
            dir = Files.createTempDirectory("harvest");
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

    // ---------- job checks (run in the child process) ----------
    // Each job mixes hand-picked edge cases with random fields.

    private static final Random RNG = new Random();
    private static final List<String> CASES = new ArrayList<>();
    private static boolean allPassed = true;

    private static String check(int job) {
        switch (job) {
            case 1 -> totals();
            case 2 -> averages();
            case 3 -> maximums();
            case 4 -> plots();
            case 5 -> ripeness();
            case 6 -> pairs();
            case 7 -> duplicates();
            default -> rows(job == 8);
        }
        return "{\"pass\":" + allPassed + ",\"error\":\"\",\"cases\":[" + String.join(",", CASES) + "]}";
    }

    private static void totals() {
        for (int[] s : new int[][]{{3, 3}, {2, 5}, {5, 2}, {1, 4}, {4, 1}, {1, 1}, {4, 6}}) {
            int[][] f = random(s[0], s[1], 1, 20);
            int col = RNG.nextInt(s[1]);
            int want = 0;
            for (int[] row : f) want += row[col];
            List<int[]> marks = new ArrayList<>();
            for (int r = 0; r < s[0]; r++) marks.add(new int[]{r, col});
            returns("column " + col + " of " + s[0] + "x" + s[1], f, marks, "columnTotal", want, col);
        }
    }

    private static void averages() {
        average("decimal answer", new int[][]{{1, 2}, {2, 2}});
        average("one spot", new int[][]{{7}});
        average("all zeros", new int[3][4]);
        average("one row", new int[][]{{3, 4, 4}});
        average("one column", new int[][]{{9}, {0}});
        average("random wide field", random(3, 7, 0, 50));
        average("random tall field", random(6, 2, 0, 50));
    }

    private static void average(String name, int[][] f) {
        double sum = 0;
        for (int[] row : f) for (int v : row) sum += v;
        returns(name, f, null, "averageYield", sum / (f.length * f[0].length));
    }

    private static void maximums() {
        maximum("all below zero", new int[][]{{-9, -4}, {-7, -12}});
        maximum("warmest is first", new int[][]{{30, 2, 3}, {4, 5, 6}});
        maximum("warmest is last", new int[][]{{1, 2}, {3, 4}, {5, 40}});
        maximum("one spot, negative", new int[][]{{-3}});
        maximum("every spot equal", new int[][]{{8, 8}, {8, 8}});
        maximum("random cold field", random(4, 5, -40, -1));
        maximum("random field", random(5, 3, -20, 90));
    }

    private static void maximum(String name, int[][] f) {
        int want = Arrays.stream(f).flatMapToInt(Arrays::stream).max().getAsInt();
        returns(name, f, null, "warmest", want);
    }

    private static void plots() {
        int[][] same = {{2, 2, 2, 2}, {2, 2, 2, 2}, {2, 2, 2, 2}};
        plot("middle of a field", same, 2, 1, 1, 1, 2);
        plot("whole field", same, 2, 0, 2, 0, 3);
        plot("one spot", same, 2, 2, 2, 3, 3);
        plot("one row", same, 2, 1, 1, 0, 3);
        plot("one column", same, 2, 0, 2, 2, 2);
        plot("crop not there", same, 7, 0, 1, 0, 1);
        for (int i = 1; i <= 3; i++) {
            int[][] f = random(5, 6, 1, 3);
            int r1 = RNG.nextInt(5), r2 = r1 + RNG.nextInt(5 - r1);
            int c1 = RNG.nextInt(6), c2 = c1 + RNG.nextInt(6 - c1);
            plot("random plot " + i, f, 1 + RNG.nextInt(3), r1, r2, c1, c2);
        }
    }

    private static void plot(String name, int[][] f, int crop, int r1, int r2, int c1, int c2) {
        int want = 0;
        List<int[]> marks = new ArrayList<>();
        for (int r = r1; r <= r2; r++) {
            for (int c = c1; c <= c2; c++) {
                marks.add(new int[]{r, c});
                if (f[r][c] == crop) want++;
            }
        }
        returns(name + ": (" + crop + ", " + r1 + ", " + r2 + ", " + c1 + ", " + c2 + ")",
                f, marks, "countInPlot", want, crop, r1, r2, c1, c2);
    }

    private static void ripeness() {
        returns("all exactly 5", new int[][]{{5, 5}, {5, 5}}, null, "allRipe", true);
        returns("one spot, ripe", new int[][]{{8}}, null, "allRipe", true);
        returns("one spot, short", new int[][]{{4}}, null, "allRipe", false);
        returns("random ripe field", random(4, 5, 5, 9), null, "allRipe", true);
        int[][][] shortAt = {random(3, 4, 5, 9), random(3, 4, 5, 9), random(4, 3, 5, 9)};
        shortAt[0][0][0] = 4;
        shortAt[1][2][3] = 4;
        shortAt[2][1][1] = 0;
        String[] names = {"first plant short", "last plant short", "middle plant short"};
        for (int i = 0; i < 3; i++) returns(names[i], shortAt[i], null, "allRipe", false);
    }

    private static void pairs() {
        returns("pair at the start", new int[][]{{6, 6, 1}, {2, 3, 4}}, null, "hasNeighborPair", true);
        returns("pair at the very end", new int[][]{{1, 2, 3}, {4, 5, 5}}, null, "hasNeighborPair", true);
        returns("matches only up and down", new int[][]{{1, 2}, {1, 2}}, null, "hasNeighborPair", false);
        returns("matches across a row break", new int[][]{{1, 2}, {2, 3}}, null, "hasNeighborPair", false);
        returns("equal but not touching", new int[][]{{7, 1, 7}}, null, "hasNeighborPair", false);
        returns("one spot", new int[][]{{4}}, null, "hasNeighborPair", false);
        returns("one column", new int[][]{{4}, {4}}, null, "hasNeighborPair", false);
    }

    private static void duplicates() {
        returns("random field, all different", unique(4, 5), null, "hasDuplicate", false);
        returns("one spot", new int[][]{{3}}, null, "hasDuplicate", false);
        returns("zero appears once", new int[][]{{0, 1}, {2, 3}}, null, "hasDuplicate", false);
        returns("side by side", new int[][]{{1, 1, 2}}, null, "hasDuplicate", true);
        returns("up and down", new int[][]{{5, 1}, {5, 2}}, null, "hasDuplicate", true);
        int[][] far = unique(4, 4);
        far[3][3] = far[0][0];
        returns("opposite corners", far, null, "hasDuplicate", true);
        int[][] end = unique(3, 5);
        end[2][4] = end[2][3];
        returns("last two spots", end, null, "hasDuplicate", true);
    }

    private static void rows(boolean reverse) {
        String method = reverse ? "reverseRow" : "rotateRowRight";
        for (int[] s : new int[][]{{3, 4}, {3, 5}, {2, 2}, {4, 1}, {1, 6}, {5, 3}}) {
            int[][] f = unique(s[0], s[1]);
            int row = RNG.nextInt(s[0]), n = s[1];
            int[][] want = copy(f);
            for (int c = 0; c < n; c++) want[row][reverse ? n - 1 - c : (c + 1) % n] = f[row][c];
            List<int[]> marks = new ArrayList<>();
            for (int c = 0; c < n; c++) marks.add(new int[]{row, c});
            test("row " + row + " of " + s[0] + "x" + n, text(f), marks, () -> {
                int[][] given = copy(f);
                call(method, given, row);
                shown = text(given);
                expect(Arrays.deepEquals(given, want), "Row " + row + " started as " + Arrays.toString(f[row])
                        + ". Expected " + Arrays.toString(want[row]) + ", got " + Arrays.toString(given[row])
                        + (Arrays.equals(given[row], want[row]) ? ". Another row changed too." : "."));
            });
        }
    }

    private interface Test {
        void run() throws Exception;
    }

    /** What the current test case shows on the page. */
    private static String[][] shown;

    /** Runs one case. A failure or crash is recorded, and the other cases still run. */
    private static void test(String name, String[][] grid, List<int[]> marks, Test body) {
        shown = grid;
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
        List<String> m = new ArrayList<>();
        if (marks != null) for (int[] p : marks) m.add(Arrays.toString(p));
        CASES.add("{\"name\":" + quote(name) + ",\"pass\":" + (problem == null)
                + ",\"detail\":" + quote(problem == null ? "Passed" : problem)
                + ",\"grid\":" + gridJson(shown) + ",\"marks\":[" + String.join(",", m) + "]}");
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

    /** A case for a method that returns a value and must not change the field. */
    private static void returns(String name, int[][] field, List<int[]> marks, String method,
                                Object want, Object... extra) {
        test(name, text(field), marks, () -> {
            int[][] given = copy(field);
            Object[] args = new Object[extra.length + 1];
            args[0] = given;
            System.arraycopy(extra, 0, args, 1, extra.length);
            Object got = call(method, args);
            boolean same = want instanceof Double d
                    ? got instanceof Double g && Math.abs(d - g) < 1e-9
                    : want.equals(got);
            expect(same, "Expected " + want + ", got " + got + ".");
            expect(Arrays.deepEquals(given, field), "Your method changed the field. It should only read it.");
        });
    }

    // ---------- helpers ----------

    private static int[][] random(int rows, int cols, int low, int high) {
        int[][] grid = new int[rows][cols];
        for (int[] row : grid) Arrays.setAll(row, i -> low + RNG.nextInt(high - low + 1));
        return grid;
    }

    /** Random field where no value repeats. */
    private static int[][] unique(int rows, int cols) {
        List<Integer> values = new ArrayList<>();
        for (int i = 10; i < 100; i++) values.add(i);
        Collections.shuffle(values, RNG);
        int[][] grid = new int[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) grid[r][c] = values.get(r * cols + c);
        }
        return grid;
    }

    private static int[][] copy(int[][] grid) {
        return Arrays.stream(grid).map(int[]::clone).toArray(int[][]::new);
    }

    private static String[][] text(int[][] grid) {
        return Arrays.stream(grid)
                .map(row -> Arrays.stream(row).mapToObj(String::valueOf).toArray(String[]::new))
                .toArray(String[][]::new);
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
