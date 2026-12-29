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
        System.out.println("Treasure Grid running at http://localhost:" + port);
    }

    // ---------- web server ----------

    private static void handle(HttpExchange ex) throws IOException {
        try (ex) {
            String path = ex.getRequestURI().getPath();
            if (path.equals("/run") && ex.getRequestMethod().equals("POST")) {
                String query = String.valueOf(ex.getRequestURI().getQuery());
                String json = query.matches("level=[1-7]")
                        ? run(query.substring(6))
                        : error("Unknown level.");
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

    /** Recompiles Levels.java, then checks it in a separate JVM so bad loops can be stopped. */
    private static String run(String level) {
        Path dir = null;
        try {
            dir = Files.createTempDirectory("grid");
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

    // ---------- level checks (run in the child process) ----------
    // Each level runs several cases, mixing fixed edge cases with random ones.

    private static final Random RNG = new Random();
    private static final List<String> CASES = new ArrayList<>();
    private static boolean allPassed = true;

    /** Sizes used by the reading levels: square, wide, tall, single row/column, one cell. */
    private static int[][] sizes() {
        return new int[][]{{3, 3}, {2, 5}, {5, 2}, {1, 4}, {4, 1}, {1, 1},
                {2 + RNG.nextInt(5), 2 + RNG.nextInt(5)}};
    }

    private interface Test {
        void run() throws Exception;
    }

    /** What one test case shows on the page. */
    private static int[][] shownGrid;
    private static List<int[]> shownMarks;

    private static String check(int level) {
        switch (level) {
            case 1 -> level1();
            case 2 -> level2();
            case 3 -> level3();
            case 4 -> level4();
            case 5 -> level5();
            case 6 -> level6();
            default -> level7();
        }
        return "{\"pass\":" + allPassed + ",\"error\":\"\",\"cases\":[" + String.join(",", CASES) + "]}";
    }

    /** Runs one case. A failure or crash is recorded, and the other cases still run. */
    private static void test(String name, int[][] grid, List<int[]> marks, Test body) {
        shownGrid = grid;
        shownMarks = marks;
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
        CASES.add("{\"name\":" + quote(name) + ",\"pass\":" + (problem == null)
                + ",\"detail\":" + quote(problem == null ? "Passed" : problem)
                + ",\"grid\":" + gridJson(shownGrid) + ",\"marks\":" + marksJson(shownMarks) + "}");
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

    private static void level1() {
        for (int[] s : sizes()) {
            test("createMap(" + s[0] + ", " + s[1] + ")", null, null, () -> {
                int[][] map = (int[][]) call("createMap", s[0], s[1]);
                shownGrid = map;
                expect(map != null, "Returned null.");
                expect(map.length == s[0], "Expected " + s[0] + " rows, got " + map.length + ".");
                for (int[] row : map) {
                    expect(row != null && row.length == s[1], "Every row needs " + s[1] + " columns.");
                    expect(Arrays.stream(row).allMatch(v -> v == 0), "A new map should hold only zeros.");
                }
            });
        }
    }

    private static void level2() {
        int[][] want = {{4, 7, 1, 6}, {0, 9, 2, 5}, {8, 3, 1, 4}};
        test("3 rows and 4 columns", null, null, () -> {
            int[][] map = (int[][]) call("starterIsland");
            shownGrid = map;
            expect(map != null, "Returned null.");
            expect(map.length == 3, "Expected 3 rows, got " + map.length + ".");
            for (int[] row : map) expect(row != null && row.length == 4, "Every row needs 4 values.");
        });
        for (int i = 0; i < want.length; i++) {
            int r = i;
            test("values in row " + r, null, rowMarks(r, 4), () -> {
                int[][] map = (int[][]) call("starterIsland");
                shownGrid = map;
                expect(map != null && map.length > r, "Row " + r + " is missing.");
                expect(Arrays.equals(map[r], want[r]),
                        "Expected " + Arrays.toString(want[r]) + ", got " + Arrays.toString(map[r]) + ".");
            });
        }
    }

    private static void level3() {
        for (int[] s : sizes()) {
            // Try a random spot, then the far corner.
            int[][] spots = {{RNG.nextInt(s[0]), RNG.nextInt(s[1])}, {s[0] - 1, s[1] - 1}};
            for (int i = 0; i < spots.length; i++) {
                int[] p = spots[i];
                if (i == 1 && Arrays.equals(p, spots[0])) continue;   // no duplicate tests
                int[][] map = random(s[0], s[1]);
                int[][] want = copy(map);
                want[p[0]][p[1]] = 9;
                test(s[0] + "x" + s[1] + " map, placeTreasure(map, " + p[0] + ", " + p[1] + ")",
                        map, List.of(p), () -> {
                    call("placeTreasure", map, p[0], p[1]);
                    expect(map[p[0]][p[1]] == 9, "map[" + p[0] + "][" + p[1] + "] is " + map[p[0]][p[1]] + ", not 9.");
                    expect(Arrays.deepEquals(map, want), "Another spot changed too. Only one should.");
                });
            }
        }
    }

    private static void level4() {
        for (int[] s : sizes()) {
            int[][] map = random(s[0], s[1]);
            int r = RNG.nextInt(s[0]), c = RNG.nextInt(s[1]);
            reading("readSpot", "readSpot(map, " + r + ", " + c + ")", map, List.of(new int[]{r, c}),
                    map[r][c], r, c);
        }
    }

    private static void level5() {
        for (int[] s : sizes()) {
            int[][] map = random(s[0], s[1]);
            reading("countSpots", "countSpots on a " + s[0] + "x" + s[1] + " map", map, null, s[0] * s[1]);
        }
    }

    private static void level6() {
        for (int[] s : sizes()) {
            int[][] map = random(s[0], s[1]);
            reading("lastSpot", "lastSpot on a " + s[0] + "x" + s[1] + " map", map,
                    List.of(new int[]{s[0] - 1, s[1] - 1}), map[s[0] - 1][s[1] - 1]);
        }
    }

    private static void level7() {
        for (int[] s : sizes()) {
            int[][] map = random(s[0], s[1]);
            int r1 = RNG.nextInt(s[0]), c1 = RNG.nextInt(s[1]);
            int r2 = s[0] - 1 - r1, c2 = s[1] - 1 - c1;
            int[][] want = copy(map);
            want[r1][c1] = map[r2][c2];
            want[r2][c2] = map[r1][c1];
            String spots = r1 + ", " + c1 + ", " + r2 + ", " + c2;
            test(s[0] + "x" + s[1] + " map, swapSpots(map, " + spots + ")",
                    map, List.of(new int[]{r1, c1}, new int[]{r2, c2}), () -> {
                call("swapSpots", map, r1, c1, r2, c2);
                expect(Arrays.deepEquals(map, want), "Expected " + Arrays.deepToString(want)
                        + " but the map is " + Arrays.deepToString(map) + ".");
            });
        }
    }

    /** A case for a method that returns an int and must not change the map. */
    private static void reading(String method, String name, int[][] map, List<int[]> marks, int want, int... extra) {
        test(name, map, marks, () -> {
            int[][] given = copy(map);
            Object[] args = new Object[extra.length + 1];
            args[0] = given;
            for (int i = 0; i < extra.length; i++) args[i + 1] = extra[i];
            int got = (int) call(method, args);
            expect(got == want, "Expected " + want + ", got " + got + ".");
            expect(Arrays.deepEquals(given, map), "Your method changed the map. It should only read it.");
        });
    }

    // ---------- helpers ----------

    /** Random values 1-8, so 9 always means treasure that the student placed. */
    private static int[][] random(int rows, int cols) {
        int[][] map = new int[rows][cols];
        for (int[] row : map) Arrays.setAll(row, i -> 1 + RNG.nextInt(8));
        return map;
    }

    private static int[][] copy(int[][] map) {
        return Arrays.stream(map).map(int[]::clone).toArray(int[][]::new);
    }

    private static List<int[]> rowMarks(int r, int cols) {
        List<int[]> list = new ArrayList<>();
        for (int c = 0; c < cols; c++) list.add(new int[]{r, c});
        return list;
    }

    private static String error(String message) {
        return "{\"pass\":false,\"error\":" + quote(message) + ",\"cases\":[]}";
    }

    private static String gridJson(int[][] grid) {
        StringBuilder g = new StringBuilder("[");
        if (grid != null) {
            // Draw at most 12 x 12 so a huge student array cannot freeze the page.
            for (int r = 0; r < Math.min(grid.length, 12); r++) {
                if (r > 0) g.append(',');
                g.append(grid[r] == null ? "[]"
                        : Arrays.toString(Arrays.copyOf(grid[r], Math.min(grid[r].length, 12))));
            }
        }
        return g.append(']').toString();
    }

    private static String marksJson(List<int[]> marks) {
        StringBuilder m = new StringBuilder("[");
        if (marks != null) {
            for (int i = 0; i < marks.size(); i++) {
                if (i > 0) m.append(',');
                m.append(Arrays.toString(marks.get(i)));
            }
        }
        return m.append(']').toString();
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
