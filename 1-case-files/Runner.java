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
        System.out.println("Case Files running at http://localhost:" + port);
    }

    // ---------- web server ----------

    private static void handle(HttpExchange ex) throws IOException {
        try (ex) {
            String path = ex.getRequestURI().getPath();
            if (path.equals("/run") && ex.getRequestMethod().equals("POST")) {
                String query = String.valueOf(ex.getRequestURI().getQuery());
                String json = query.matches("level=[1-8]") ? run(query.substring(6)) : error("Unknown case.");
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
            dir = Files.createTempDirectory("casefiles");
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

    // ---------- case checks (run in the child process) ----------

    private static final Random RNG = new Random();
    private static final List<String> CASES = new ArrayList<>();
    private static boolean allPassed = true;

    private static String check(int level) {
        switch (level) {
            case 1 -> badges();
            case 2 -> suspects();
            case 3 -> clues();
            case 4 -> keys();
            case 5 -> board();
            case 6 -> files();
            case 7 -> aliases();
            default -> words();
        }
        return "{\"pass\":" + allPassed + ",\"error\":\"\",\"cases\":[" + String.join(",", CASES) + "]}";
    }

    private static void badges() {
        badge("first spot", new int[]{41, 17, 8, 23}, 41);
        badge("middle", new int[]{41, 17, 8, 23}, 8);
        badge("last spot", new int[]{41, 17, 8, 23}, 23);
        badge("not there", new int[]{41, 17, 8, 23}, 99);
        badge("appears twice", new int[]{5, 9, 3, 9}, 9);
        badge("one badge, match", new int[]{7}, 7);
        badge("empty drawer", new int[]{}, 7);
        int[] many = RNG.ints(10, 1, 20).toArray();
        badge("random badges", many, many[RNG.nextInt(10)]);
    }

    private static void badge(String name, int[] data, int target) {
        int want = -1;
        for (int i = data.length - 1; i >= 0; i--) if (data[i] == target) want = i;
        run(name, "findBadge", data, target, want, want < 0 ? null : new int[]{0, want});
    }

    private static void suspects() {
        String[] list = {"Vera", "Milo", "June", "Otto"};
        suspect("first name", list, "Vera");
        suspect("last name", list, "Otto");
        suspect("not on the list", list, "Iris");
        suspect("capitals matter", list, "june");
        suspect("only part of a name", list, "Mil");
        suspect("listed twice", new String[]{"Ada", "Rex", "Rex"}, "Rex");
        suspect("empty list", new String[]{}, "Ada");
    }

    private static void suspect(String name, String[] data, String target) {
        int want = Arrays.asList(data).indexOf(target);
        run(name + ": \"" + target + "\"", "findSuspect", data, target, want,
                want < 0 ? null : new int[]{0, want});
    }

    private static void clues() {
        List<String> list = List.of("rope", "key", "glove", "note", "ash");
        clue("found first", list, "rope");
        clue("found in the middle", list, "glove");
        clue("found last", list, "ash");
        clue("never found", list, "map");
        clue("listed twice", List.of("key", "ash", "key"), "key");
        clue("no clues", List.of(), "key");
    }

    private static void clue(String name, List<String> data, String target) {
        int at = data.indexOf(target);
        run(name + ": \"" + target + "\"", "cluesChecked", new ArrayList<>(data), target,
                at < 0 ? data.size() : at + 1, at < 0 ? null : new int[]{0, at});
    }

    private static void keys() {
        int[][] wall = {{11, 12, 13, 14}, {15, 16, 17, 18}, {19, 20, 21, 22}};
        key("first locker", wall, 11);
        key("last locker", wall, 22);
        key("middle", wall, 17);
        key("not there", wall, 50);
        key("two matches, row order", new int[][]{{1, 2, 7}, {7, 3, 4}}, 7);
        key("one locker", new int[][]{{6}}, 6);
        key("tall wall", new int[][]{{1, 2}, {3, 4}, {5, 6}, {7, 8}, {9, 10}}, 10);
        int[][] random = new int[4][5];
        for (int[] row : random) Arrays.setAll(row, i -> 1 + RNG.nextInt(15));
        key("random wall", random, random[RNG.nextInt(4)][RNG.nextInt(5)]);
    }

    private static void key(String name, int[][] data, int target) {
        int[] want = {-1, -1};
        for (int r = data.length - 1; r >= 0; r--) {
            for (int c = data[r].length - 1; c >= 0; c--) if (data[r][c] == target) want = new int[]{r, c};
        }
        run(name, "findKey", data, target, want, want[0] < 0 ? null : want);
    }

    private static void board() {
        String[][] pins = {{"dock", "bank", "park"}, {"cafe", "pier", "club"}};
        word("first pin", pins, "dock");
        word("last pin", pins, "club");
        word("second row", pins, "cafe");
        word("not pinned", pins, "zoo");
        word("capitals matter", pins, "Bank");
        word("one pin", new String[][]{{"inn"}}, "inn");
        word("tall board", new String[][]{{"a"}, {"b"}, {"c"}}, "c");
    }

    private static void word(String name, String[][] data, String target) {
        int[] at = null;
        for (int r = 0; r < data.length; r++) {
            for (int c = 0; c < data[r].length; c++) if (data[r][c].equals(target)) at = new int[]{r, c};
        }
        run(name + ": \"" + target + "\"", "onTheBoard", data, target, at != null, at);
    }

    private static void files() {
        int[] data = {4, 9, 15, 22, 31, 47, 60};
        for (int id : data) file("file " + id, data, id);
        file("below every file", data, 1);
        file("above every file", data, 99);
        file("between two files", data, 23);
        file("one file, missing", new int[]{5}, 8);
        file("two files, second", new int[]{5, 8}, 8);
        file("empty cabinet", new int[]{}, 8);
        int[] big = new int[1000];
        Arrays.setAll(big, i -> 3 * i);
        file("1000 files", big, 2997);
    }

    private static void file(String name, int[] data, int id) {
        int want = Math.max(-1, Arrays.binarySearch(data, id));
        run(name, "findFile", data, id, want, want < 0 ? null : new int[]{0, want});
    }

    private static void aliases() {
        String[] data = {"Ace", "Bishop", "Cobra", "Duke", "Fox", "Viper"};
        for (String n : data) alias("on file", data, n);
        alias("before everyone", data, "Abel");
        alias("after everyone", data, "Wolf");
        alias("in between", data, "Echo");
        alias("empty file", new String[]{}, "Ace");
    }

    private static void alias(String name, String[] data, String target) {
        int want = Math.max(-1, Arrays.binarySearch(data, target));
        run(name + ": \"" + target + "\"", "findAlias", data, target, want,
                want < 0 ? null : new int[]{0, want});
    }

    private static void words() {
        List<String> data = List.of("ant", "bat", "cat", "dog", "eel", "fox", "gnu");
        counted("middle word", data, "dog");
        counted("quarter word", data, "bat");
        counted("first word", data, "ant");
        counted("last word", data, "gnu");
        counted("missing word", data, "cow");
        counted("past the end", data, "yak");
        counted("even length", data.subList(0, 6), "fox");
        counted("empty dictionary", List.of(), "ant");
        List<String> big = new ArrayList<>();
        for (int i = 1000; i < 2024; i++) big.add("w" + i);
        counted("1024 words", big, "w" + (1000 + RNG.nextInt(1024)));
    }

    private static void counted(String name, List<String> data, String target) {
        int low = 0, high = data.size() - 1, want = 0, at = -1;
        while (low <= high && at < 0) {
            int mid = (low + high) / 2;
            want++;
            int compare = data.get(mid).compareTo(target);
            if (compare == 0) at = mid;
            else if (compare < 0) low = mid + 1;
            else high = mid - 1;
        }
        run(name + ": \"" + target + "\"", "wordsChecked", new ArrayList<>(data), target, want,
                at < 0 ? null : new int[]{0, at});
    }

    /** Calls a search on a copy of the data. One failure or crash does not stop the other tests. */
    private static void run(String name, String method, Object data, Object target, Object want, int[] mark) {
        String problem = null;
        try {
            Object given = fresh(data);
            Object got = call(method, given, fresh(target));
            if (!Objects.deepEquals(want, got)) {
                problem = "Expected " + show(want) + ", got " + show(got) + ".";
            } else if (!Arrays.deepEquals(new Object[]{data}, new Object[]{given})) {
                problem = "Your method changed the data. A search should only read it.";
            }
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
        String[][] grid = table(data);
        // Long lists are cut off on screen; the test still uses all of them.
        boolean cut = grid.length > 0 && grid[0].length > 12;
        if (cut) grid = new String[][]{Arrays.copyOf(grid[0], 12)};
        String detail = (problem == null ? "Passed." : problem) + " Searched for " + show(target) + "."
                + (cut ? " Only the first 12 items are shown." : "");
        CASES.add("{\"name\":" + quote(name) + ",\"pass\":" + (problem == null) + ",\"detail\":" + quote(detail)
                + ",\"grid\":" + gridJson(grid) + ",\"marks\":[" + (mark == null ? "" : Arrays.toString(mark)) + "]}");
    }

    private static Object call(String name, Object... args) throws Exception {
        for (Method m : Class.forName("Levels").getDeclaredMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) return m.invoke(null, args);
        }
        throw new NoSuchMethodException(name);
    }

    /** Copies data. Strings get new objects, so comparing them with == fails as it should. */
    private static Object fresh(Object o) {
        if (o instanceof String s) return new String(s);
        if (o instanceof int[] a) return a.clone();
        if (o instanceof int[][] g) return Arrays.stream(g).map(int[]::clone).toArray(int[][]::new);
        if (o instanceof String[] a) return Arrays.stream(a).map(String::new).toArray(String[]::new);
        if (o instanceof String[][] g) return Arrays.stream(g).map(r -> (String[]) fresh(r)).toArray(String[][]::new);
        if (o instanceof List<?> list) return new ArrayList<>(list.stream().map(Runner::fresh).toList());
        return o;
    }

    private static String show(Object o) {
        if (o instanceof int[] a) return Arrays.toString(a);
        if (o instanceof String s) return "\"" + s + "\"";
        return String.valueOf(o);
    }

    /** Turns any of the data types into rows of text for the page. */
    private static String[][] table(Object o) {
        if (o instanceof String[][] g) return g;
        if (o instanceof int[][] g) return Arrays.stream(g).map(r -> table(r)[0]).toArray(String[][]::new);
        if (o instanceof int[] a) return new String[][]{Arrays.stream(a).mapToObj(String::valueOf).toArray(String[]::new)};
        if (o instanceof String[] a) return new String[][]{a};
        return new String[][]{((List<?>) o).toArray(String[]::new)};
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
