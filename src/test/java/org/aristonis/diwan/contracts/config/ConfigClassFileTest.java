// --- about start ---
// desc: Tests the compiled config and error-root classes and the config and pin kits for Java 17
// class-file version and no reflection or service loading, and the pin kit for no process,
// file or path API.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.internal.ClassFiles;
import org.junit.jupiter.api.Test;

class ConfigClassFileTest {

    private static final String CONFIG_DIR = "org/aristonis/diwan/contracts/config/";
    private static final String EXCEPTION_DIR = CONFIG_DIR + "exception/";
    private static final String ERROR_DIR = "org/aristonis/diwan/contracts/error/";
    private static final List<String> CLASS_NAMES = List.of(
            CONFIG_DIR + "ConfigSource",
            CONFIG_DIR + "ConfigRepository",
            CONFIG_DIR + "ConfigKeys",
            CONFIG_DIR + "ConfigConversions",
            CONFIG_DIR + "ConfigConversions$Target",
            CONFIG_DIR + "DiwanContractsConfigException",
            EXCEPTION_DIR + "DiwanContractsConfigEnumAmbiguousException",
            EXCEPTION_DIR + "DiwanContractsConfigEnumUnavailableException",
            EXCEPTION_DIR + "DiwanContractsConfigKeyMalformedException",
            EXCEPTION_DIR + "DiwanContractsConfigKeyMissingException",
            EXCEPTION_DIR + "DiwanContractsConfigKeysClashException",
            EXCEPTION_DIR + "DiwanContractsConfigNotAListException",
            EXCEPTION_DIR + "DiwanContractsConfigSetConflictException",
            EXCEPTION_DIR + "DiwanContractsConfigUnsupportedTypeException",
            EXCEPTION_DIR + "DiwanContractsConfigUnsupportedValueException",
            EXCEPTION_DIR + "DiwanContractsConfigValueInvalidException",
            CONFIG_DIR + "ConfigValues",
            CONFIG_DIR + "ConfigFile",
            ERROR_DIR + "DiwanContractsException",
            ERROR_DIR + "DiwanContractsErrorCode");
    private static final String KIT_DIR = "org/aristonis/diwan/contracts/testing/";
    private static final String KIT_ERROR_DIR = KIT_DIR + "error/";
    private static final String KIT_CONFIG_DIR = KIT_DIR + "config/";
    private static final List<String> PIN_KIT_NAMES = List.of(
            KIT_ERROR_DIR + "ErrorCodePin",
            KIT_ERROR_DIR + "PinSpec",
            KIT_ERROR_DIR + "PinSpec$Column",
            KIT_ERROR_DIR + "PinFile",
            KIT_ERROR_DIR + "PinLine",
            KIT_ERROR_DIR + "PinConstant",
            KIT_ERROR_DIR + "PinFileChecks",
            KIT_ERROR_DIR + "PinEnumChecks");
    private static final List<String> CONFIG_KIT_NAMES = List.of(
            KIT_CONFIG_DIR + "ConfigFileContract",
            KIT_CONFIG_DIR + "ConfigFileChecks",
            KIT_CONFIG_DIR + "EmptyConfigEnv");
    private static final List<String> FORBIDDEN_EXACT = List.of(
            "java/lang/ProcessBuilder", "java/lang/Runtime", "java/io/File");
    private static final List<String> FORBIDDEN_FILE_PARTS = List.of(
            "Ljava/io/File;", "java/nio/file/");

    @Test
    void foundClassListContainsEveryNamedType() throws IOException {
        // Arrange
        Map<String, byte[]> found = loadClasses();

        // Act
        List<String> names = new ArrayList<>(found.keySet());

        // Assert
        assertFalse(names.isEmpty());
        assertTrue(names.containsAll(CLASS_NAMES));
    }

    @Test
    void everyClassHasJava17MajorVersion() throws IOException {
        // Arrange
        Map<String, byte[]> found = loadClasses();

        // Act and Assert
        ClassFiles.assertJava17(found);
    }

    @Test
    void everyPinKitClassHasJava17MajorVersion() throws IOException {
        // Arrange
        Map<String, byte[]> found = loadClasses(PIN_KIT_NAMES);

        // Act and Assert
        assertEquals(PIN_KIT_NAMES.size(), found.size());
        ClassFiles.assertJava17(found);
    }

    @Test
    void everyConfigKitClassHasJava17MajorVersion() throws IOException {
        // Arrange
        Map<String, byte[]> found = loadClasses(CONFIG_KIT_NAMES);

        // Act and Assert
        assertEquals(CONFIG_KIT_NAMES.size(), found.size());
        ClassFiles.assertJava17(found);
    }

    @Test
    void noConfigKitClassReferencesReflectionOrServiceLoading() throws IOException {
        // Arrange
        Map<String, byte[]> found = loadClasses(CONFIG_KIT_NAMES);

        // Act and Assert
        assertEquals(CONFIG_KIT_NAMES.size(), found.size());
        ClassFiles.assertNoReflection(found);
    }

    @Test
    void noClassReferencesReflectionOrServiceLoading() throws IOException {
        // Arrange
        Map<String, byte[]> found = loadClasses();

        // Act and Assert
        ClassFiles.assertNoReflection(found);
    }

    @Test
    void noPinKitClassReferencesReflectionOrServiceLoading() throws IOException {
        // Arrange
        Map<String, byte[]> found = loadClasses(PIN_KIT_NAMES);

        // Act and Assert
        assertEquals(PIN_KIT_NAMES.size(), found.size());
        ClassFiles.assertNoReflection(found);
    }

    @Test
    void pinKitReferencesNoProcessRuntimeFileOrPathApi() throws IOException {
        // Arrange
        Map<String, byte[]> found = loadClasses(PIN_KIT_NAMES);

        // Act and Assert
        assertEquals(PIN_KIT_NAMES.size(), found.size());
        for (Map.Entry<String, byte[]> entry : found.entrySet()) {
            for (String text : ClassFiles.readUtf8Constants(entry.getValue())) {
                assertFalse(FORBIDDEN_EXACT.contains(text),
                        entry.getKey() + " references " + text);
                for (String part : FORBIDDEN_FILE_PARTS) {
                    assertFalse(text.contains(part), entry.getKey() + " references " + part);
                }
            }
        }
    }

    private static Map<String, byte[]> loadClasses() throws IOException {
        return loadClasses(CLASS_NAMES);
    }

    private static Map<String, byte[]> loadClasses(List<String> names) throws IOException {
        return ClassFiles.load(names);
    }
}
