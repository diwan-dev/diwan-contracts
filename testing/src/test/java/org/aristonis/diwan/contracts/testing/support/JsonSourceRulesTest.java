// --- about start ---
// desc: Text scans of the JSON contract sources and kit: interfaces only, no reflection or
// discovery, no Jackson or Gson, no record or sealed type, ordered kit data, no timing in the
// thread checks.
// outline: JsonSourceRulesTest, mainFiles, jsonMainFiles, kitFiles, jsonKitFiles
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import static org.aristonis.diwan.contracts.internal.KitSources.REFLECTION_PATTERNS;
import static org.aristonis.diwan.contracts.internal.KitSources.SUPERTYPE_HEADER;
import static org.aristonis.diwan.contracts.internal.KitSources.findHits;
import static org.aristonis.diwan.contracts.internal.KitSources.javaFilesIn;
import static org.aristonis.diwan.contracts.internal.KitSources.javaFilesUnder;
import static org.aristonis.diwan.contracts.internal.KitSources.kitGroup;
import static org.aristonis.diwan.contracts.internal.KitSources.namesOf;
import static org.aristonis.diwan.contracts.internal.SourceFiles.sourceFile;
import static org.aristonis.diwan.contracts.internal.SourceFiles.sourceRoot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Scans the support main sources and the support kit group as text, so an implementation of
 * the JSON interfaces, a reflection call, a library name, a record or sealed type, an unordered
 * collection or a timing wait in the new code fails the build. Comments are removed before each
 * scan, so documentation may use the plain words that the patterns ban as code.
 *
 * <p>Thread safety: the class keeps no state, so its tests are independent.
 */
class JsonSourceRulesTest {

    private static final String MAIN_ROOT = "src/main/java/org/aristonis/diwan/contracts";
    private static final String KIT_GROUP = "support";
    private static final String SUPPORT_PACKAGE = "support";
    private static final String JSON_PREFIX = "Json";
    private static final String JSON_EXCEPTION_PREFIX = "DiwanContractsJson";
    private static final String SUPPORT_EXCEPTION_PACKAGE = "support/exception";
    private static final String ENCODER_PREFIX = "Encoder";
    private static final String THREAD_FILE = "EncoderThreadChecks.java";
    private static final String EXCEPTION_FILE = "DiwanContractsJsonEncodingException.java";
    private static final String EXCEPTION_FOLDER_FILE = "DiwanContractsJsonTooDeepException.java";
    private static final String BAG_CONTRACT_FILE = "MessageBagContract.java";
    private static final String LOCALE_SETTER = "\\bLocale\\s*\\.\\s*setDefault\\s*\\(";

    private static final List<String> EXPECTED_JSON_MAIN =
            Arrays.asList("Jsonable.java", "JsonEncoder.java", EXCEPTION_FILE);

    private static final List<String> EXPECTED_JSON_KIT = Arrays.asList(
            "JsonableContract.java", "JsonableChecks.java", "JsonEncoderContract.java",
            "EncoderKit.java", "EncoderValueChecks.java", "EncoderThreadChecks.java",
            "EncoderLocaleChecks.java");

    @Test
    void scannedFileSetsAreNotEmptyAndHoldTheExpectedFiles() throws IOException {
        // Arrange
        for (String name : EXPECTED_JSON_MAIN) {
            sourceFile(SUPPORT_PACKAGE + "/" + name.replace(".java", ""));
        }

        // Act
        List<String> mainNames = namesOf(mainFiles());
        List<String> jsonMainNames = namesOf(jsonMainFiles());
        List<String> kitNames = namesOf(kitFiles());
        List<String> jsonKitNames = namesOf(jsonKitFiles());

        // Assert
        assertFalse(mainNames.isEmpty(), "No contracts main file was scanned");
        assertFalse(kitNames.isEmpty(), "No kit main file was scanned");
        assertTrue(jsonMainNames.containsAll(EXPECTED_JSON_MAIN),
                "JSON main files " + jsonMainNames + " miss one of " + EXPECTED_JSON_MAIN);
        assertTrue(jsonKitNames.containsAll(EXPECTED_JSON_KIT),
                "JSON kit files " + jsonKitNames + " miss one of " + EXPECTED_JSON_KIT);
        assertTrue(mainNames.contains(EXCEPTION_FOLDER_FILE),
                "Missing main file " + EXCEPTION_FOLDER_FILE);
        assertTrue(kitNames.contains(THREAD_FILE), "Missing kit file " + THREAD_FILE);
        assertTrue(kitNames.contains(BAG_CONTRACT_FILE), "Missing kit file " + BAG_CONTRACT_FILE);
    }

    @Test
    void threadChecksUseNoSleepAndNoElapsedTime() throws IOException {
        // Arrange
        List<Path> files = new ArrayList<>();
        for (Path file : kitFiles()) {
            if (file.getFileName().toString().equals(THREAD_FILE)) {
                files.add(file);
            }
        }
        List<Pattern> timing = Arrays.asList(
                Pattern.compile("\\bsleep\\s*\\("),
                Pattern.compile("\\bnanoTime\\b"),
                Pattern.compile("\\bcurrentTimeMillis\\b"));

        // Act
        List<String> hits = findHits(files, timing);

        // Assert
        assertEquals(1, files.size(), "Kit file " + THREAD_FILE + " was not found once");
        assertTrue(hits.isEmpty(), "Sleep or elapsed time in " + THREAD_FILE + ": " + hits);
    }

    @Test
    void newKitDataIsOrderedOnly() throws IOException {
        // Arrange
        List<Path> files = jsonKitFiles();
        List<Pattern> unordered = Arrays.asList(
                Pattern.compile("\\bSet\\.of\\s*\\("),
                Pattern.compile("\\bMap\\.of\\s*\\("),
                Pattern.compile("\\bList\\.of\\s*\\("),
                Pattern.compile("\\bHash(?:Map|Set)\\b"));

        // Act
        List<String> hits = findHits(files, unordered);

        // Assert
        assertFalse(files.isEmpty(), "No new kit file was scanned");
        assertTrue(hits.isEmpty(), "Unordered collection in the new kit files: " + hits);
    }

    @Test
    void newPublicCodeDeclaresNoRecordAndNoSealedType() throws IOException {
        // Arrange
        List<Path> files = new ArrayList<>(jsonMainFiles());
        files.addAll(jsonKitFiles());
        List<Pattern> banned = Arrays.asList(
                Pattern.compile("\\brecord\\s+[A-Z]\\w*\\s*[(<]"),
                Pattern.compile("\\bsealed\\s+(?:class|interface)\\b"),
                Pattern.compile("\\bnon-sealed\\b"),
                Pattern.compile("\\bpermits\\s+[A-Z]"));

        // Act
        List<String> hits = findHits(files, banned);

        // Assert
        assertFalse(files.isEmpty(), "No new source file was scanned");
        assertTrue(hits.isEmpty(), "Record or sealed type in the new code: " + hits);
    }

    @Test
    void supportKitChangesNoJvmLocale() throws IOException {
        // Arrange
        List<Path> files = kitFiles();
        List<Pattern> setter = Arrays.asList(Pattern.compile(LOCALE_SETTER));

        // Act
        List<String> hits = findHits(files, setter);

        // Assert
        assertFalse(files.isEmpty(), "No kit file was scanned");
        assertTrue(hits.isEmpty(), "Locale.setDefault in the support kit group: " + hits);
    }

    @Test
    void mainAndKitUseNoReflectionAndNoDiscovery() throws IOException {
        // Arrange
        List<Path> files = new ArrayList<>(mainFiles());
        files.addAll(kitFiles());
        List<Pattern> banned = REFLECTION_PATTERNS;

        // Act
        List<String> hits = findHits(files, banned);

        // Assert
        assertFalse(files.isEmpty(), "No source file was scanned");
        assertTrue(hits.isEmpty(), "Reflection or discovery in main or kit: " + hits);
    }

    @Test
    void mainNamesNoJsonLibrary() throws IOException {
        // Arrange
        List<Path> files = mainFiles();
        List<Pattern> libraries = Arrays.asList(
                Pattern.compile("(?i)jackson"),
                Pattern.compile("(?i)\\bgson\\b"),
                Pattern.compile("\\bcom\\.google\\.gson\\b"));

        // Act
        List<String> hits = findHits(files, libraries);

        // Assert
        assertFalse(files.isEmpty(), "No contracts main file was scanned");
        assertTrue(hits.isEmpty(), "JSON library named in contracts main code: " + hits);
    }

    @Test
    void mainImplementsNeitherJsonInterfaceAndKitImplementsNoJsonEncoder() throws IOException {
        // Arrange
        List<Path> mainChecked = new ArrayList<>();
        for (Path file : mainFiles()) {
            if (!file.getFileName().toString().equals(EXCEPTION_FILE)) {
                mainChecked.add(file);
            }
        }
        List<Path> kit = kitFiles();
        List<Pattern> mainRules = Arrays.asList(
                Pattern.compile(SUPERTYPE_HEADER + "(?:Jsonable|JsonEncoder)\\b"),
                Pattern.compile("\\bnew\\s+(?:Jsonable|JsonEncoder)\\s*(?:<[^>]*>)?\\s*\\("));
        List<Pattern> kitRules = Arrays.asList(
                Pattern.compile(SUPERTYPE_HEADER + "JsonEncoder\\b"),
                Pattern.compile("\\bnew\\s+JsonEncoder\\s*(?:<[^>]*>)?\\s*\\("));

        // Act
        List<String> mainHits = findHits(mainChecked, mainRules);
        List<String> kitHits = findHits(kit, kitRules);

        // Assert
        assertFalse(mainChecked.isEmpty(), "No contracts main file was scanned");
        assertTrue(mainHits.isEmpty(), "Implementation of a JSON interface in main: " + mainHits);
        assertTrue(kitHits.isEmpty(), "JsonEncoder implementation in the kit: " + kitHits);
    }

    /** Lists every support main file, the package and its exception package; fails on none. */
    private static List<Path> mainFiles() throws IOException {
        List<Path> files = new ArrayList<>();
        files.addAll(javaFilesIn(mainFolder(SUPPORT_PACKAGE)));
        files.addAll(javaFilesIn(mainFolder(SUPPORT_EXCEPTION_PACKAGE)));
        assertFalse(files.isEmpty(),
                "No contracts main file found in " + mainFolder(SUPPORT_PACKAGE));
        return files;
    }

    /** Lists the JSON files of the support package and its exception package. */
    private static List<Path> jsonMainFiles() throws IOException {
        List<Path> files = new ArrayList<>();
        for (Path file : mainFiles()) {
            String name = file.getFileName().toString();
            if (name.startsWith(JSON_PREFIX) || name.startsWith(JSON_EXCEPTION_PREFIX)) {
                files.add(file);
            }
        }
        return files;
    }

    /** Lists every file of the support kit group, sub-folders included; fails on none. */
    private static List<Path> kitFiles() throws IOException {
        List<Path> files = javaFilesUnder(kitGroup(KIT_GROUP));
        assertFalse(files.isEmpty(), "No kit file found in " + kitGroup(KIT_GROUP));
        return files;
    }

    /** Lists the kit files of the JSON work, named Encoder or Json. */
    private static List<Path> jsonKitFiles() throws IOException {
        List<Path> files = new ArrayList<>();
        for (Path file : kitFiles()) {
            String name = file.getFileName().toString();
            if (name.startsWith(ENCODER_PREFIX) || name.startsWith(JSON_PREFIX)) {
                files.add(file);
            }
        }
        return files;
    }

    private static Path mainFolder(String packageFolder) {
        return sourceRoot().resolve(MAIN_ROOT).resolve(packageFolder);
    }
}
