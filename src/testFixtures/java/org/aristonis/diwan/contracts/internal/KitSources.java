// --- about start ---
// desc: Text scans of Java source files: reads a file, strips its comments and finds pattern hits.
// outline: KitSources, SUPERTYPE_HEADER, REFLECTION_PATTERNS, MAX_FILE_LINES, javaFilesIn,
// javaFilesUnder, namesOf, kitGroup, findHits, readSource, stripComments
// --- about end ---
package org.aristonis.diwan.contracts.internal;

import static org.junit.jupiter.api.Assertions.fail;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Reads kit and test sources as text, so a source-rule test can scan them without a compiler.
 *
 * <p>Thread safety: every method is static and keeps its state in local variables, so calls from
 * any thread are independent. A missing file or folder fails the calling test.
 */
public final class KitSources {

    /**
     * Matches a class, interface or enum header up to the supertype list, so a bound such as
     * {@code ? extends} is no hit. A caller appends the supertype name to look for. Not the public
     * type finder of {@code SourceFiles}.
     */
    public static final String SUPERTYPE_HEADER =
            "\\b(?:class|interface|enum)\\s+\\w+[^{;]*\\b(?:implements|extends)\\s+[^{;]*\\b";

    /** Patterns for a reflection call or a service discovery, which source rules ban. */
    public static final List<Pattern> REFLECTION_PATTERNS = List.of(
            Pattern.compile("\\bjava\\.lang\\.reflect\\b"),
            Pattern.compile("\\bClass\\.forName\\b"),
            Pattern.compile("\\bServiceLoader\\b"));

    /** The most lines a scanned source file may have before a size rule fails. */
    public static final int MAX_FILE_LINES = 800;

    private static final String KIT_ROOT =
            "testing/src/main/java/org/aristonis/diwan/contracts/testing/";

    private KitSources() {}

    /**
     * Resolves the source folder of one kit group, such as {@code config} or {@code support}.
     *
     * @param group the group folder name below the kit root, never null
     * @return the group folder under the repository root; never null
     */
    public static Path kitGroup(String group) {
        return SourceFiles.sourceRoot().resolve(KIT_ROOT + group);
    }

    /**
     * Lists the {@code .java} files directly inside a folder, sorted by file name.
     *
     * @param directory the folder to list
     * @return the matching files, sorted; never null
     * @throws IOException on a failed read of the folder
     */
    public static List<Path> javaFilesIn(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            fail("Source folder not found: " + directory.toAbsolutePath());
        }
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory, "*.java")) {
            for (Path file : stream) {
                files.add(file);
            }
        }
        files.sort(null);
        return files;
    }

    /**
     * Lists the {@code .java} files inside a folder and all its sub-folders, sorted by path.
     *
     * @param directory the folder to walk
     * @return the matching files, sorted; never null
     * @throws IOException on a failed read of a folder
     */
    public static List<Path> javaFilesUnder(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            fail("Source folder not found: " + directory.toAbsolutePath());
        }
        List<Path> files;
        try (Stream<Path> walk = Files.walk(directory)) {
            files = new ArrayList<>(walk.filter(Files::isRegularFile)
                    .filter(KitSources::isJavaFile)
                    .toList());
        }
        files.sort(null);
        return files;
    }

    /**
     * Lists the file names of some paths, in the same order.
     *
     * @param files the paths to name
     * @return the file name of each path; never null
     */
    public static List<String> namesOf(List<Path> files) {
        List<String> names = new ArrayList<>();
        for (Path file : files) {
            names.add(file.getFileName().toString());
        }
        return names;
    }

    /**
     * Finds the files whose comment-free text matches one of the patterns.
     *
     * @param files the files to scan, in scan order
     * @param patterns the patterns to look for in each file
     * @return one line per file and pattern hit, in scan order; never null
     * @throws IOException on a failed read of a file
     */
    public static List<String> findHits(List<Path> files, List<Pattern> patterns)
            throws IOException {
        List<String> hits = new ArrayList<>();
        for (Path file : files) {
            String text = stripComments(readSource(file));
            for (Pattern pattern : patterns) {
                if (pattern.matcher(text).find()) {
                    hits.add(file.getFileName() + " matches " + pattern.pattern());
                }
            }
        }
        return hits;
    }

    /**
     * Reads a source file as UTF-8 text, one line break per line.
     *
     * @param file the file to read
     * @return the text of the file, every line ended by a line feed; never null
     * @throws IOException on a failed read of the file
     */
    public static String readSource(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            fail("Source file not found: " + file.toAbsolutePath());
        }
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line = reader.readLine();
            while (line != null) {
                text.append(line).append('\n');
                line = reader.readLine();
            }
        }
        return text.toString();
    }

    /**
     * Removes line and block comments, keeping string and character literals as they are.
     *
     * @param source the text of a Java or Kotlin script file
     * @return the text with every comment replaced by nothing, line breaks kept; never null
     */
    public static String stripComments(String source) {
        StringBuilder out = new StringBuilder(source.length());
        int i = 0;
        int length = source.length();
        while (i < length) {
            char c = source.charAt(i);
            char next = i + 1 < length ? source.charAt(i + 1) : '\0';
            if (c == '/' && next == '/') {
                while (i < length && source.charAt(i) != '\n') {
                    i++;
                }
            } else if (c == '/' && next == '*') {
                int end = source.indexOf("*/", i + 2);
                int stop = end < 0 ? length : end + 2;
                for (int k = i; k < stop; k++) {
                    if (source.charAt(k) == '\n') {
                        out.append('\n');
                    }
                }
                i = stop;
            } else if (c == '"' || c == '\'') {
                i = copyLiteral(source, i, out);
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    private static boolean isJavaFile(Path file) {
        return file.getFileName().toString().endsWith(SourceFiles.JAVA_SUFFIX);
    }

    private static int copyLiteral(String source, int start, StringBuilder out) {
        char quote = source.charAt(start);
        out.append(quote);
        int i = start + 1;
        while (i < source.length()) {
            char c = source.charAt(i);
            out.append(c);
            i++;
            if (c == '\\' && i < source.length()) {
                out.append(source.charAt(i));
                i++;
            } else if (c == quote || c == '\n') {
                break;
            }
        }
        return i;
    }
}
