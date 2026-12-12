// --- about start ---
// desc: Checks the about header at the top of every Java file and runs its own fixtures.
// outline: main, check, expect
// --- about end ---
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Checks that each Java file opens with an about header (rule A18) and that its outline names still
 * occur in the file. The {@code --expect} mode runs the checker over the fixtures in a directory.
 *
 * <p>Usage: {@code java scripts/AboutHeaders.java [--stamp <file>] <dir-or-file>...} or
 * {@code java scripts/AboutHeaders.java [--stamp <file>] --expect <dir>}
 */
public final class AboutHeaders {
    private static final String START = "// --- about start ---";
    private static final String END = "// --- about end ---";
    private static final int MAX_LINE = 100;
    // Fixture names are matched against these whole names, because a reason holds hyphens and the
    // name cannot be split at the first one. No reason may be a prefix of another.
    private static final List<String> REASONS = List.of("header-not-first", "no-header", "no-end",
            "no-desc", "long-line", "unknown-key", "planning-id", "orphan");
    private static final Set<String> KEYS = Set.of("desc", "outline");
    private static final Pattern KEY_LINE = Pattern.compile("^([A-Za-z][A-Za-z0-9_-]*):\\s*(.*)$");
    private static final Pattern PLANNING_ID =
            Pattern.compile("\\b(GI|BL|ISS|IN|SPR|D|FR|NFR|SC)-\\d+");
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*");

    /** One finding: the 1-based line, the reason name and a human detail. */
    record Problem(int line, String reason, String detail) {}

    public static void main(String[] args) throws IOException {
        Path stamp = null;
        Path expectDir = null;
        List<String> paths = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--stamp") && i + 1 < args.length) {
                stamp = Path.of(args[++i]);
            } else if (args[i].equals("--expect") && i + 1 < args.length) {
                expectDir = Path.of(args[++i]);
            } else if (args[i].startsWith("--")) {
                usage();
            } else {
                paths.add(args[i]);
            }
        }
        if (expectDir == null ? paths.isEmpty() : !paths.isEmpty()) {
            usage();
        }
        boolean isOk = expectDir == null ? checkAll(paths) : expect(expectDir);
        if (!isOk) {
            System.exit(1);
        }
        if (stamp != null) {
            if (stamp.toAbsolutePath().getParent() != null) {
                Files.createDirectories(stamp.toAbsolutePath().getParent());
            }
            Files.writeString(stamp, "ok\n");
        }
    }

    private static void usage() {
        System.err.println(
                "usage: AboutHeaders.java [--stamp <file>] (<dir-or-file>... | --expect <dir>)");
        System.exit(2);
    }

    private static List<Path> files(Path root, String suffix) throws IOException {
        if (Files.isRegularFile(root)) {
            return List.of(root);
        }
        try (Stream<Path> walk = Files.walk(root)) {
            return walk.filter(p -> p.toString().endsWith(suffix) && Files.isRegularFile(p))
                    .sorted().toList();
        }
    }

    private static boolean checkAll(List<String> paths) throws IOException {
        boolean isOk = true;
        for (String arg : paths) {
            for (Path file : files(Path.of(arg), ".java")) {
                for (Problem p : check(Files.readString(file, StandardCharsets.UTF_8))) {
                    System.out.println(
                            file + ":" + p.line() + ": " + p.reason() + ": " + p.detail());
                    isOk = false;
                }
            }
        }
        return isOk;
    }

    private static boolean expect(Path dir) throws IOException {
        List<Path> fixtures = files(dir, ".txt");
        int mismatches = fixtures.isEmpty() ? 1 : 0;
        for (Path file : fixtures) {
            String name = file.getFileName().toString();
            List<Problem> found = check(Files.readString(file, StandardCharsets.UTF_8));
            String want = name.startsWith("pass-") ? null : wantedReason(name);
            String got = found.isEmpty() ? null : found.get(0).reason();
            if (Objects.equals(want, got)) {
                continue;
            }
            mismatches++;
            System.out.println(name + ": expected " + (want == null ? "no problem" : want)
                    + ", got " + (got == null ? "no problem" : got));
        }
        System.out.println(fixtures.size() + " fixtures, " + mismatches + " mismatches");
        return mismatches == 0;
    }

    private static String wantedReason(String name) {
        String rest = name.startsWith("fail-") ? name.substring(5) : name;
        for (String reason : REASONS) {
            if (rest.startsWith(reason)) {
                return reason;
            }
        }
        return "?";
    }

    static List<Problem> check(String source) {
        List<String> lines = new ArrayList<>();
        // An editor-added BOM must not hide the first line from the header check.
        String text = source.startsWith("\uFEFF") ? source.substring(1) : source;
        for (String raw : text.split("\n", -1)) {
            lines.add(raw.endsWith("\r") ? raw.substring(0, raw.length() - 1) : raw);
        }
        int start = lines.indexOf(START);
        if (start < 0) {
            return List.of(new Problem(1, "no-header", "missing " + START));
        }
        List<Problem> out = new ArrayList<>();
        if (start != 0) {
            out.add(new Problem(start + 1, "header-not-first", "header must be line 1"));
            return out;
        }
        int end = lines.subList(1, lines.size()).indexOf(END) + 1;
        if (end < 1) {
            out.add(new Problem(1, "no-end", "missing " + END));
            return out;
        }
        int second = lines.subList(end + 1, lines.size()).indexOf(START);
        if (second >= 0) {
            out.add(new Problem(end + second + 2, "header-not-first", "second header"));
        }
        for (int i = 0; i <= end; i++) {
            if (lines.get(i).length() >= MAX_LINE) {
                int width = lines.get(i).length();
                out.add(new Problem(i + 1, "long-line", "line is " + width + " columns"));
            }
        }
        checkHeader(lines, end, out);
        out.sort((a, b) -> Integer.compare(a.line(), b.line()));
        return out;
    }

    private static void checkHeader(List<String> lines, int end, List<Problem> out) {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, Integer> keyLines = new LinkedHashMap<>();
        String current = null;
        for (int i = 1; i < end; i++) {
            String line = lines.get(i);
            Matcher id = PLANNING_ID.matcher(line);
            if (id.find()) {
                out.add(new Problem(i + 1, "planning-id", id.group()));
            }
            if (!line.startsWith("//")) {
                out.add(new Problem(i + 1, "unknown-key", "header line must start with //"));
                continue;
            }
            String text = line.substring(2).trim();
            Matcher key = KEY_LINE.matcher(text);
            if (key.matches()) {
                current = key.group(1);
                if (!KEYS.contains(current)) {
                    out.add(new Problem(i + 1, "unknown-key", current));
                }
                if (keyLines.containsKey(current)) {
                    out.add(new Problem(i + 1, "unknown-key", "duplicate key: " + current));
                }
                values.merge(current, key.group(2).trim(), (a, b) -> a + " " + b);
                keyLines.putIfAbsent(current, i + 1);
            } else if (current != null && !text.isEmpty()) {
                values.merge(current, text, (a, b) -> (a.isEmpty() ? "" : a + " ") + b);
            }
        }
        if (values.getOrDefault("desc", "").isEmpty()) {
            out.add(new Problem(keyLines.getOrDefault("desc", 2), "no-desc",
                    "desc is missing or empty"));
        }
        String outline = values.get("outline");
        if (outline != null) {
            String body = String.join("\n", lines.subList(end + 1, lines.size()));
            checkOutline(outline, keyLines.get("outline"), body, out);
        }
    }

    // A name that is no longer in the code means the outline went stale.
    private static void checkOutline(String outline, int line, String body, List<Problem> out) {
        for (String entry : outline.split(",")) {
            Matcher token = TOKEN.matcher(strip(entry));
            while (token.find()) {
                Pattern word = Pattern.compile("(?<![A-Za-z0-9_$])" + Pattern.quote(token.group())
                        + "(?![A-Za-z0-9_$])");
                if (!word.matcher(body).find()) {
                    out.add(new Problem(line, "orphan",
                            token.group() + " does not occur in the file"));
                }
            }
        }
    }

    private static String strip(String entry) {
        String prev;
        String s = entry;
        do {
            prev = s;
            s = s.replaceAll("\\([^()]*\\)", " ").replaceAll("<[^<>]*>", " ");
        } while (!s.equals(prev));
        return s;
    }
}
