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
        System.out.println("Station Scan running at http://localhost:" + port);
    }

    // ---------- web server ----------

    private static void handle(HttpExchange ex) throws IOException {
        try (ex) {
            String path = ex.getRequestURI().getPath();
            if (path.equals("/run") && ex.getRequestMethod().equals("POST")) {
                String query = String.valueOf(ex.getRequestURI().getQuery());
                String json = query.matches("level=[1-7]") ? run(query.substring(6)) : error("Unknown mission.");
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

    /** Recompiles the student files, then checks them in a separate JVM so bad loops can be stopped. */
    private static String run(String level) {
        Path dir = null;
        try {
            dir = Files.createTempDirectory("station");
            JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
            if (compiler == null) return error("No compiler found. Run this with a JDK.");
            ByteArrayOutputStream errors = new ByteArrayOutputStream();
            if (compiler.run(null, null, errors, "-d", dir.toString(), "Levels.java", "Drone.java") != 0) {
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

    // ---------- mission checks (run in the child process) ----------
    // Each mission runs several shapes with random values.

    private static final Random RNG = new Random();
    private static final List<String> CASES = new ArrayList<>();
    private static boolean allPassed = true;

    /** Square, wide, tall, single row, single column, one cell, and one random shape. */
    private static int[][] sizes() {
        return new int[][]{{3, 3}, {2, 5}, {5, 2}, {1, 4}, {4, 1}, {1, 1},
                {2 + RNG.nextInt(5), 2 + RNG.nextInt(5)}};
    }

    private static String check(int level) {
        for (int[] s : sizes()) {
            int rows = s[0], cols = s[1];
            String shape = rows + "x" + cols;
            switch (level) {
                case 1 -> fill("powerUp on " + shape, "powerUp", new int[rows][cols], (r, c) -> 1);
                case 2, 3 -> signal(level == 2, shape, rows, cols);
                case 4 -> {
                    int[][] cells = random(rows, cols, 1, 20);
                    int want = 0;
                    for (int[] row : cells) for (int v : row) want += v;
                    reading("totalEnergy on " + shape, "totalEnergy", cells, want);
                }
                case 5 -> {
                    int[][] scan = random(rows, cols, 1, 3);
                    // A code that is in the last spot, then one that is nowhere.
                    for (int code : new int[]{scan[rows - 1][cols - 1], 7}) {
                        int want = 0;
                        for (int[] row : scan) for (int v : row) if (v == code) want++;
                        reading("countCode(scan, " + code + ") on " + shape, "countCode", scan, want, code);
                    }
                }
                case 6 -> fill("labelBays on " + shape, "labelBays", random(rows, cols, 90, 99),
                        (r, c) -> 10 * r + c);
                default -> drones(shape, rows, cols);
            }
        }
        return "{\"pass\":" + allPassed + ",\"error\":\"\",\"cases\":[" + String.join(",", CASES) + "]}";
    }

    private interface Rule {
        int at(int row, int col);
    }

    private interface Test {
        void run() throws Exception;
    }

    /** What the current test case shows on the page. */
    private static String[][] shown;

    /** Runs one case. A failure or crash is recorded, and the other cases still run. */
    private static void test(String name, String[][] grid, Test body) {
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
        CASES.add("{\"name\":" + quote(name) + ",\"pass\":" + (problem == null)
                + ",\"detail\":" + quote(problem == null ? "Passed" : problem)
                + ",\"grid\":" + gridJson(shown) + "}");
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

    /** A method that changes every spot of an int array. */
    private static void fill(String name, String method, int[][] grid, Rule rule) {
        test(name, text(grid), () -> {
            call(method, (Object) grid);
            shown = text(grid);
            for (int r = 0; r < grid.length; r++) {
                for (int c = 0; c < grid[0].length; c++) {
                    expect(grid[r][c] == rule.at(r, c), "Row " + r + ", column " + c + " should be "
                            + rule.at(r, c) + " but is " + grid[r][c] + ".");
                }
            }
        });
    }

    /** A method that returns an int and must not change the array. */
    private static void reading(String name, String method, int[][] grid, int want, Object... extra) {
        test(name, text(grid), () -> {
            int[][] given = Arrays.stream(grid).map(int[]::clone).toArray(int[][]::new);
            Object[] args = new Object[extra.length + 1];
            args[0] = given;
            System.arraycopy(extra, 0, args, 1, extra.length);
            int got = (int) call(method, args);
            expect(got == want, "Expected " + want + ", got " + got + ".");
            expect(Arrays.deepEquals(given, grid), "Your method changed the array. It should only read it.");
        });
    }

    private static void signal(boolean byRow, String shape, int rows, int cols) {
        String[][] letters = new String[rows][cols];
        for (String[] row : letters) Arrays.setAll(row, i -> String.valueOf((char) ('A' + RNG.nextInt(26))));
        StringBuilder want = new StringBuilder();
        for (int i = 0; i < (byRow ? rows : cols); i++) {
            for (int j = 0; j < (byRow ? cols : rows); j++) want.append(byRow ? letters[i][j] : letters[j][i]);
        }
        String method = byRow ? "readRows" : "readColumns";
        test(method + " on " + shape, letters, () -> {
            String[][] given = Arrays.stream(letters).map(String[]::clone).toArray(String[][]::new);
            String got = (String) call(method, (Object) given);
            expect(want.toString().equals(got), "Expected \"" + want + "\", got "
                    + (got == null ? "null" : "\"" + got + "\"") + ".");
            expect(Arrays.deepEquals(given, letters), "Your method changed the signal. It should only read it.");
        });
    }

    private static void drones(String shape, int rows, int cols) {
        int[][] before = random(rows, cols, 1, 99);
        before[0][0] = 49;                    // just below the limit
        before[rows - 1][cols - 1] = 50;      // exactly at the limit (wins on a 1x1)
        Drone[][] hangar = new Drone[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) hangar[r][c] = new Drone(before[r][c]);
        }
        Drone[][] original = Arrays.stream(hangar).map(Drone[]::clone).toArray(Drone[][]::new);
        test("rechargeLow on " + shape, text(before), () -> {
            call("rechargeLow", (Object) hangar);
            shown = new String[rows][cols];
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    shown[r][c] = hangar[r][c] == null ? "null" : String.valueOf(hangar[r][c].getBattery());
                }
            }
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    int want = before[r][c] < 50 ? 100 : before[r][c];
                    expect(hangar[r][c] == original[r][c], "Call methods on the drones. Do not replace them.");
                    expect(hangar[r][c].getBattery() == want, "Drone at row " + r + ", column " + c
                            + " started at " + before[r][c] + " and should end at " + want + ".");
                }
            }
        });
    }

    // ---------- helpers ----------

    private static int[][] random(int rows, int cols, int low, int high) {
        int[][] grid = new int[rows][cols];
        for (int[] row : grid) Arrays.setAll(row, i -> low + RNG.nextInt(high - low + 1));
        return grid;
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
