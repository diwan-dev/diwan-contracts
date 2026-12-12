// --- about start ---
// desc: Checks that no shipped code changed since the last release tag and runs its own fixtures.
// outline: main, run, compare, expect, selfTestGit
// --- about end ---
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Compares the shipped-codes file with its content at the newest release tag: every shipped line
 * must still be there, unchanged, in the same position. New lines may only be appended. The
 * {@code --expect} mode runs the comparison over fixtures and over a temporary git repository.
 *
 * <p>Usage: {@code java scripts/ShippedCodes.java [--tag <tag>] [--require-tag] <working-file>}
 * or {@code java scripts/ShippedCodes.java [--stamp <file>] --expect <dir>}.
 * Exit 0: compared and fine, or nothing to compare (no release tag, or no file at the tag, unless
 * {@code --require-tag}). Exit 1: a shipped line changed, git failed, or a fixture mismatched.
 * Exit 2: wrong usage.
 */
public final class ShippedCodes {
    private static final String TAG_MARK = "--- tag ---";
    private static final String NO_TAG_MARK = "--- no tag ---";
    private static final String WORKING_MARK = "--- working ---";
    private static final String COMMENT_PREFIX = "#";
    private static final String TAG_GLOB = "v[0-9]*";
    private static final String FIXTURE_TAG = "the release tag";
    private static final String PIN_NAME = "shipped-codes.txt";
    private static final long GIT_TIMEOUT_SECONDS = 60;
    private static final PrintStream QUIET = new PrintStream(OutputStream.nullOutputStream());

    /** The result of one git call: the exit code, its output and its error text. */
    record Git(int exit, String out, String err) {}

    /** What the tag side of a comparison holds: a tag, a tag without the file, or no tag at all. */
    record TagSide(boolean hasTag, List<String> lines) {}

    public static void main(String[] args) throws IOException, InterruptedException {
        String tag = null;
        Path stamp = null;
        Path expectDir = null;
        boolean isRequired = false;
        List<String> paths = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--tag") && i + 1 < args.length) {
                tag = args[++i];
            } else if (args[i].equals("--stamp") && i + 1 < args.length) {
                stamp = Path.of(args[++i]);
            } else if (args[i].equals("--expect") && i + 1 < args.length) {
                expectDir = Path.of(args[++i]);
            } else if (args[i].equals("--require-tag")) {
                isRequired = true;
            } else if (args[i].startsWith("--")) {
                usage();
            } else {
                paths.add(args[i]);
            }
        }
        if (expectDir == null ? paths.size() != 1 : !paths.isEmpty()) {
            usage();
        }
        boolean isOk = expectDir == null
                ? run(Path.of(""), paths.get(0), tag, isRequired, System.out) == 0
                : expect(expectDir);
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
        System.err.println("usage: ShippedCodes.java [--tag <tag>] [--require-tag] <working-file>"
                + " | [--stamp <file>] --expect <dir>");
        System.exit(2);
    }

    /** Runs the real check in {@code dir} through git and returns the exit code (0 or 1). */
    static int run(Path dir, String workingFile, String tagOption, boolean isRequired,
            PrintStream out) throws IOException, InterruptedException {
        Path root = dir.toAbsolutePath();
        Path working = root.resolve(workingFile).normalize();
        String relative = root.relativize(working).toString().replace('\\', '/');
        if (!Files.isRegularFile(working)) {
            out.println("working file not found: " + workingFile);
            return 1;
        }
        Git inRepo = git(root, "rev-parse", "--git-dir");
        if (inRepo.exit() != 0) {
            out.println("git failed: not a repository or git is not usable: " +
                    firstLine(inRepo.err()));
            return 1;
        }
        String tag = tagOption;
        if (tag == null) {
            Git listedTags = git(root, "tag", "--list", TAG_GLOB, "--merged", "HEAD",
                    "--sort=-v:refname");
            if (listedTags.exit() != 0) {
                out.println("git failed: " + firstLine(listedTags.err()));
                return 1;
            }
            String newest = firstLine(listedTags.out());
            tag = newest.isEmpty() ? null : newest;
        }
        TagSide side = new TagSide(tag != null, List.of());
        if (tag != null) {
            Git listed = git(root, "ls-tree", "--name-only", tag, "--", relative);
            if (listed.exit() != 0) {
                out.println("git failed: " + firstLine(listed.err()));
                return 1;
            }
            if (!listed.out().trim().isEmpty()) {
                Git shown = git(root, "show", tag + ":./" + relative);
                if (shown.exit() != 0) {
                    out.println("git failed: " + firstLine(shown.err()));
                    return 1;
                }
                side = new TagSide(true, lines(shown.out()));
            } else {
                side = new TagSide(true, null);
            }
        }
        List<String> now = lines(Files.readString(working, StandardCharsets.UTF_8));
        return report(side, tag, now, isRequired, out);
    }

    private static int report(TagSide side, String tag, List<String> now, boolean isRequired,
            PrintStream out) {
        if (!side.hasTag() || side.lines() == null) {
            String message = !side.hasTag() ? "no release tag"
                    : "no shipped-codes file at " + tag;
            out.println(message + ": nothing compared");
            return isRequired ? 1 : 0;
        }
        Optional<String> problem = compare(side.lines(), now);
        problem.ifPresent(out::println);
        return problem.isPresent() ? 1 : 0;
    }

    /** Returns the first difference between the shipped lines and the working lines, if any. */
    static Optional<String> compare(List<String> shipped, List<String> now) {
        for (int i = 0; i < shipped.size(); i++) {
            String was = shipped.get(i);
            if (i >= now.size()) {
                return Optional.of("line " + (i + 1) + ": shipped '" + was + "' is missing");
            }
            String is = now.get(i);
            boolean isOldFormat = was.indexOf(' ') < 0 && is.startsWith(was + " ");
            if (!was.equals(is) && !isOldFormat) {
                return Optional.of("line " + (i + 1) + ": shipped '" + was + "' now '" + is + "'");
            }
        }
        return Optional.empty();
    }

    private static List<String> lines(String text) {
        List<String> out = new ArrayList<>();
        for (String raw : text.split("\n", -1)) {
            String line = raw.trim();
            if (isContentLine(line)) {
                out.add(line);
            }
        }
        return out;
    }

    private static boolean isContentLine(String trimmed) {
        return !trimmed.isEmpty() && !trimmed.startsWith(COMMENT_PREFIX);
    }

    private static String firstLine(String text) {
        String trimmed = text.trim();
        int end = trimmed.indexOf('\n');
        return end < 0 ? trimmed : trimmed.substring(0, end);
    }

    private static Git git(Path dir, String... args) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(List.of("git", "-c", "commit.gpgsign=false",
                "-c", "tag.gpgsign=false"));
        command.addAll(List.of(args));
        ProcessBuilder builder = new ProcessBuilder(command).directory(dir.toFile());
        // A temporary directory must never resolve to a repository above it.
        if (dir.startsWith(Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath())) {
            builder.environment().put("GIT_CEILING_DIRECTORIES", dir.getParent().toString());
        }
        Path outFile = Files.createTempFile("shipped-out", ".txt");
        Path errFile = Files.createTempFile("shipped-err", ".txt");
        try {
            builder.redirectOutput(outFile.toFile()).redirectError(errFile.toFile());
            Process process = builder.start();
            if (!process.waitFor(GIT_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return new Git(1, "", "git timed out after " + GIT_TIMEOUT_SECONDS + " s");
            }
            int exit = process.exitValue();
            return new Git(exit, Files.readString(outFile, StandardCharsets.UTF_8),
                    Files.readString(errFile, StandardCharsets.UTF_8));
        } finally {
            Files.deleteIfExists(outFile);
            Files.deleteIfExists(errFile);
        }
    }

    private static boolean expect(Path dir) throws IOException, InterruptedException {
        List<Path> fixtures;
        try (Stream<Path> walk = Files.walk(dir)) {
            fixtures = walk.filter(p -> p.toString().endsWith(".txt") && Files.isRegularFile(p))
                    .sorted().toList();
        }
        int mismatches = fixtures.isEmpty() ? 1 : 0;
        for (Path file : fixtures) {
            String name = file.getFileName().toString();
            boolean isPassing = name.startsWith("pass-");
            boolean isRequired = name.startsWith("require-");
            int exit = fixtureExit(Files.readString(file, StandardCharsets.UTF_8), isRequired);
            if ((exit == 0) != isPassing) {
                mismatches++;
                System.out.println(name + ": expected " + (isPassing ? "pass" : "failure")
                        + ", got exit " + exit);
            }
        }
        List<String> gitFindings = selfTestGit();
        gitFindings.forEach(System.out::println);
        mismatches += gitFindings.size();
        System.out.println(fixtures.size() + " fixtures, " + mismatches + " mismatches");
        return mismatches == 0;
    }

    private static int fixtureExit(String text, boolean isRequired) {
        List<String> tagLines = null;
        boolean hasTag = true;
        List<String> workLines = new ArrayList<>();
        List<String> block = null;
        for (String raw : text.split("\n", -1)) {
            String line = raw.trim();
            if (line.equals(TAG_MARK)) {
                tagLines = new ArrayList<>();
                block = tagLines;
            } else if (line.equals(NO_TAG_MARK)) {
                hasTag = false;
                block = null;
            } else if (line.equals(WORKING_MARK)) {
                block = workLines;
            } else if (block != null && isContentLine(line)) {
                block.add(line);
            }
        }
        return report(new TagSide(hasTag, tagLines), FIXTURE_TAG, workLines, isRequired, QUIET);
    }

    // Builds a throw-away repository so the real git calls are checked, not only the comparison.
    private static List<String> selfTestGit() throws IOException, InterruptedException {
        List<String> findings = new ArrayList<>();
        Path base = Files.createTempDirectory("shipped-codes-test");
        try {
            Path repo = Files.createDirectory(base.resolve("repo"));
            Path pin = repo.resolve(PIN_NAME);
            Files.writeString(pin, "# header\nA.ONE INTERNAL -\nA.TWO USAGE key\n");
            commit(repo);
            git(repo, "tag", "v0.0.1");

            Files.writeString(pin,
                    "# header\nA.ONE INTERNAL -\nA.TWO USAGE key\nA.THREE USAGE -\n");
            gitCase(findings, "git appended line", 0, run(repo, PIN_NAME, null, false, QUIET));
            gitCase(findings, "git appended line, tag required", 0,
                    run(repo, PIN_NAME, null, true, QUIET));
            Files.writeString(pin, "# header\nA.ONE INTERNAL -\nA.TWO CONFIG key\n");
            gitCase(findings, "git changed line", 1, run(repo, PIN_NAME, null, false, QUIET));

            Path bare = Files.createDirectory(base.resolve("untagged"));
            Files.writeString(bare.resolve(PIN_NAME), "A.ONE INTERNAL -\n");
            commit(bare);
            gitCase(findings, "git no tag", 0, run(bare, PIN_NAME, null, false, QUIET));
            gitCase(findings, "git no tag, tag required", 1,
                    run(bare, PIN_NAME, null, true, QUIET));

            Path plain = Files.createDirectory(base.resolve("plain"));
            Files.writeString(plain.resolve(PIN_NAME), "A.ONE INTERNAL -\n");
            gitCase(findings, "git not a repository", 1, run(plain, PIN_NAME, null, false, QUIET));
            gitCase(findings, "git not a repository, tag required", 1,
                    run(plain, PIN_NAME, null, true, QUIET));
        } finally {
            deleteTree(base);
        }
        return findings;
    }

    private static void commit(Path repo) throws IOException, InterruptedException {
        git(repo, "init", "-q");
        git(repo, "add", PIN_NAME);
        git(repo, "-c", "user.name=t", "-c", "user.email=t@example.invalid", "commit", "-q",
                "-m", "pin");
    }

    private static void gitCase(List<String> findings, String name, int want, int got) {
        if (want != got) {
            findings.add(name + ": expected exit " + want + ", got " + got);
        }
    }

    private static void deleteTree(Path root) throws IOException {
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(p);
            }
        }
    }
}
