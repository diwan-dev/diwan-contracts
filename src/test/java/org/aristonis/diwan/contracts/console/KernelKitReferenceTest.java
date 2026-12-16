// --- about start ---
// desc: Tests the kernel kit against the reference kernel: it passes, every check gets a fresh
// kernel, the names are unique and well formed, and a failure names its check without a value.
// outline: KernelKitReferenceTest
// --- about end ---
package org.aristonis.diwan.contracts.console;

import static org.aristonis.diwan.contracts.validation.SourceFiles.sourceRoot;
import static org.aristonis.diwan.contracts.validation.SourceFiles.typeJavadoc;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.aristonis.diwan.contracts.config.KitCheckNames;
import org.aristonis.diwan.contracts.config.KitFailureTrace;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.KernelContract;
import org.aristonis.diwan.contracts.testing.KernelFixture;
import org.aristonis.diwan.contracts.testing.KitCommand;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class KernelKitReferenceTest {

    private static final String SECRET = "secret-value-42";
    private static final String LOCALE_GROUP = "kernel.locale.";
    private static final int FIXTURE_MEMBERS = 5;
    private static final Pattern NAME_SHAPE = Pattern.compile("kernel\\.[a-z]+\\.[A-Za-z0-9]+");
    private static final Set<String> GROUPS = new HashSet<>(Arrays.asList("lookup", "args",
            "nulls", "writer", "status", "throwable", "unknown", "privacy", "terminate",
            "bootstrap", "depth", "units", "global", "names", "locale"));
    private static final int EXPECTED_CHECK_COUNT = 56;
    private static final int EXPECTED_VERIFY_ALL_COUNT = 55;
    private static final String KERNEL_CONTRACT_SOURCE =
            "testing/src/main/java/org/aristonis/diwan/contracts/testing/KernelContract.java";
    private static final String CHANGELOG_FILE = "CHANGELOG_UNRELEASED.md";
    private static final String README_FILE = "README.md";
    private static final String SKILL_FILE = "ai/skills/diwan-contracts-usage/SKILL.md";
    private static final String CHECK_NAMES_FILE =
            "src/test/resources/org/aristonis/diwan/contracts/config/kit-check-names.txt";
    private static final String KERNEL_NAME_PREFIX = "kernel.";
    private static final Pattern DOC_CHECK_COUNT = Pattern.compile("kit runs (\\d+)\\s+checks");
    private static final Pattern DOC_VERIFY_ALL_COUNT =
            Pattern.compile("verifyAll\\(\\)` runs (\\d+) of");
    private static final String KERNEL_ENTRY_START = "New `KernelContract`";
    private static final Pattern JAVADOC_CHECK_COUNT = Pattern.compile("kit runs (\\d+) checks");
    private static final Pattern JAVADOC_VERIFY_ALL_COUNT =
            Pattern.compile("\\{@link #verifyAll\\(\\)\\} runs (\\d+) of them");
    private static final Pattern CHANGELOG_CHECK_COUNT =
            Pattern.compile("runs (\\d+) named checks");
    private static final Pattern CHANGELOG_VERIFY_ALL_COUNT =
            Pattern.compile("verifyAll\\(\\)` runs (\\d+) of them");

    private static Function<KernelFixture, ReferenceKernel> referenceWithDepth(int depth) {
        return fixture -> new ReferenceKernel(fixture, depth);
    }

    private static int localeCheckCount(List<ContractCheck> checks) {
        int count = 0;
        for (ContractCheck check : checks) {
            if (check.name().startsWith(LOCALE_GROUP)) {
                count++;
            }
        }
        return count;
    }

    private static String flatten(String text) {
        return text.replaceAll("(?m)^\\s*\\*", " ").replaceAll("\\s+", " ");
    }

    private static int numberIn(String text, Pattern pattern) {
        Matcher matcher = pattern.matcher(text);
        assertTrue(matcher.find(), "no count matching " + pattern.pattern());
        return Integer.parseInt(matcher.group(1));
    }

    @ParameterizedTest
    @ValueSource(ints = {ConsoleKernel.DEFAULT_MAX_CALL_DEPTH, 3, 1})
    void referenceKernelPassesVerifyAllAtEveryDepthLimit(int depth) {
        // Arrange
        KernelContract kit = new KernelContract(referenceWithDepth(depth));

        // Act and Assert
        assertDoesNotThrow(kit::verifyAll);
    }

    @Test
    void verifyAllSkipsTheLocaleCheckAndBuildsAKernelForEveryOtherCheck() {
        // Arrange
        AtomicInteger calls = new AtomicInteger();
        KernelContract kit = new KernelContract(fixture -> {
            calls.incrementAndGet();
            return new ReferenceKernel(fixture, ConsoleKernel.DEFAULT_MAX_CALL_DEPTH);
        });
        List<ContractCheck> checks = kit.checks();

        // Act
        kit.verifyAll();

        // Assert
        assertTrue(calls.get() >= checks.size() - localeCheckCount(checks),
                "fewer kernels than checks run: " + calls.get());
    }

    @Test
    void checksListsChecksWithoutCallingTheFactory() {
        // Arrange
        AtomicInteger calls = new AtomicInteger();
        KernelContract kit = new KernelContract(fixture -> {
            calls.incrementAndGet();
            return null;
        });

        // Act
        List<ContractCheck> checks = kit.checks();

        // Assert
        assertFalse(checks.isEmpty());
        assertEquals(0, calls.get());
        assertThrows(UnsupportedOperationException.class, () -> checks.remove(0));
    }

    @Test
    void nullFactoryThrowsNullPointerAtConstruction() {
        // Act and Assert
        assertThrows(NullPointerException.class, () -> new KernelContract(null));
    }

    @Test
    void everyCheckNameHasTheKernelGroupRuleShapeAndIsUnique() {
        // Arrange
        KernelContract kit = new KernelContract(referenceWithDepth(1));
        List<String> names = new ArrayList<>();

        // Act
        for (ContractCheck check : kit.checks()) {
            names.add(check.name());
        }

        // Assert
        assertEquals(names.size(), new HashSet<>(names).size());
        for (String name : names) {
            assertTrue(NAME_SHAPE.matcher(name).matches(), name);
            assertTrue(GROUPS.contains(name.split("\\.")[1]), name);
        }
    }

    @Test
    void factoryReturningNullFailsTheCheckWithAClearMessage() {
        // Arrange
        KernelContract kit = new KernelContract(fixture -> null);
        ContractCheck first = kit.checks().get(0);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, first::run);

        // Assert
        assertNotNull(failure.getMessage());
        assertTrue(failure.getMessage().contains(first.name()), failure.getMessage());
        assertEquals(kit.checks().size(),
                KitCheckNames.failedNames(kit.checks()).size());
    }

    @Test
    void failureMessageNamesTheCheckAndCarriesNoValueFromTheFactory() {
        // Arrange
        KernelContract kit = new KernelContract(fixture -> {
            throw new IllegalStateException(SECRET);
        });
        String firstName = kit.checks().get(0).name();

        // Act
        AssertionError failure = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        assertTrue(failure.getMessage().contains(firstName), failure.getMessage());
        KitFailureTrace.assertNoValue(failure, SECRET);
    }

    @Test
    void kernelFixtureHasExactlyFiveMembersAndNoDefaultMethod() {
        // Act
        Method[] methods = KernelFixture.class.getDeclaredMethods();

        // Assert
        assertEquals(FIXTURE_MEMBERS, methods.length);
        for (Method method : methods) {
            assertFalse(method.isDefault(), method.getName());
        }
        Set<String> names = new HashSet<>();
        for (Method method : methods) {
            names.add(method.getName());
        }
        assertEquals(new HashSet<>(Arrays.asList("commands", "aliases", "defaultCommand",
                "bootstrapStep", "endStep")), names);
    }

    @Test
    void kitCommandHasExactlyOneMember() {
        // Act
        Method[] methods = KitCommand.class.getDeclaredMethods();

        // Assert
        assertEquals(1, methods.length);
        assertEquals("run", methods[0].getName());
        assertFalse(methods[0].isDefault());
    }

    @Test
    void checksListFiftySixChecksAndVerifyAllBuildsKernelForFiftyFive() {
        // Arrange
        AtomicInteger calls = new AtomicInteger();
        KernelContract kit = new KernelContract(fixture -> {
            calls.incrementAndGet();
            return new ReferenceKernel(fixture, ConsoleKernel.DEFAULT_MAX_CALL_DEPTH);
        });

        // Act
        int listed = kit.checks().size();
        kit.verifyAll();

        // Assert
        assertEquals(EXPECTED_CHECK_COUNT, listed);
        assertTrue(calls.get() >= EXPECTED_VERIFY_ALL_COUNT,
                "fewer kernels than checks run: " + calls.get());
    }

    @Test
    void documentedCheckCountsAgreeWithChecksChangelogAndNamesFile() throws IOException {
        // Arrange
        Path root = sourceRoot();
        assumeTrue(Files.isReadable(root), "source root is not readable: " + root);
        int listed = new KernelContract(fixture -> null).checks().size();
        String javadoc = flatten(typeJavadoc(
                Files.readString(root.resolve(KERNEL_CONTRACT_SOURCE))));
        String changelog = flatten(Files.readString(root.resolve(CHANGELOG_FILE)));
        int entryStart = changelog.indexOf(KERNEL_ENTRY_START);
        assertTrue(entryStart >= 0, "no KernelContract entry in " + CHANGELOG_FILE);
        String entry = changelog.substring(entryStart);
        String readme = flatten(Files.readString(root.resolve(README_FILE)));
        String skill = flatten(Files.readString(root.resolve(SKILL_FILE)));
        int nameLines = Math.toIntExact(Files.readAllLines(root.resolve(CHECK_NAMES_FILE))
                .stream()
                .filter(line -> line.startsWith(KERNEL_NAME_PREFIX))
                .count());

        // Act
        int javadocChecks = numberIn(javadoc, JAVADOC_CHECK_COUNT);
        int javadocVerifyAll = numberIn(javadoc, JAVADOC_VERIFY_ALL_COUNT);
        int changelogChecks = numberIn(entry, CHANGELOG_CHECK_COUNT);
        int changelogVerifyAll = numberIn(entry, CHANGELOG_VERIFY_ALL_COUNT);

        int readmeChecks = numberIn(readme, DOC_CHECK_COUNT);
        int readmeVerifyAll = numberIn(readme, DOC_VERIFY_ALL_COUNT);
        int skillChecks = numberIn(skill, DOC_CHECK_COUNT);
        int skillVerifyAll = numberIn(skill, DOC_VERIFY_ALL_COUNT);

        // Assert
        assertEquals(listed, readmeChecks);
        assertEquals(listed, skillChecks);
        assertEquals(EXPECTED_VERIFY_ALL_COUNT, readmeVerifyAll);
        assertEquals(EXPECTED_VERIFY_ALL_COUNT, skillVerifyAll);
        assertEquals(listed, javadocChecks);
        assertEquals(listed, changelogChecks);
        assertEquals(listed, nameLines);
        assertEquals(EXPECTED_CHECK_COUNT, listed);
        assertEquals(EXPECTED_VERIFY_ALL_COUNT, javadocVerifyAll);
        assertEquals(EXPECTED_VERIFY_ALL_COUNT, changelogVerifyAll);
    }
}
