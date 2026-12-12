// --- about start ---
// desc: Tests the compiled config and error-root classes and the pin kit for Java 17 class-file
// version and no reflection or service loading, and the pin kit for no process, file or path API.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ConfigClassFileTest {

    private static final int MAGIC = 0xCAFEBABE;
    private static final int JAVA_17_MAJOR = 61;
    private static final String CONFIG_DIR = "org/aristonis/diwan/contracts/config/";
    private static final String ERROR_DIR = "org/aristonis/diwan/contracts/error/";
    private static final List<String> CLASS_NAMES = List.of(
            CONFIG_DIR + "ConfigSource",
            CONFIG_DIR + "ConfigRepository",
            CONFIG_DIR + "ConfigKeys",
            CONFIG_DIR + "ConfigConversions",
            CONFIG_DIR + "ConfigConversions$Target",
            CONFIG_DIR + "ConfigException",
            CONFIG_DIR + "ConfigValues",
            ERROR_DIR + "DiwanContractsException",
            ERROR_DIR + "DiwanContractsErrorCode");
    private static final String KIT_DIR = "org/aristonis/diwan/contracts/testing/";
    private static final List<String> PIN_KIT_NAMES = List.of(
            KIT_DIR + "ErrorCodePin",
            KIT_DIR + "PinSpec",
            KIT_DIR + "PinSpec$Column",
            KIT_DIR + "PinFile",
            KIT_DIR + "PinLine",
            KIT_DIR + "PinConstant",
            KIT_DIR + "PinFileChecks",
            KIT_DIR + "PinEnumChecks");
    private static final List<String> FORBIDDEN_PARTS = List.of(
            "java/lang/" + "reflect", "for" + "Name", "java/util/Service" + "Loader");

    private static final List<String> FORBIDDEN_EXACT = List.of(
            "java/lang/ProcessBuilder", "java/lang/Runtime", "java/io/File");
    private static final List<String> FORBIDDEN_FILE_PARTS = List.of(
            "Ljava/io/File;", "java/nio/file/");

    private static final int TAG_UTF8 = 1;
    private static final int TAG_LONG = 5;
    private static final int TAG_DOUBLE = 6;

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
        assertJava17(found);
    }

    @Test
    void everyPinKitClassHasJava17MajorVersion() throws IOException {
        // Arrange
        Map<String, byte[]> found = loadClasses(PIN_KIT_NAMES);

        // Act and Assert
        assertEquals(PIN_KIT_NAMES.size(), found.size());
        assertJava17(found);
    }

    private static void assertJava17(Map<String, byte[]> found) throws IOException {
        for (Map.Entry<String, byte[]> entry : found.entrySet()) {
            try (DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(entry.getValue()))) {
                assertEquals(MAGIC, in.readInt(), entry.getKey());
                in.readUnsignedShort();
                assertEquals(JAVA_17_MAJOR, in.readUnsignedShort(), entry.getKey());
            }
        }
    }

    @Test
    void noClassReferencesReflectionOrServiceLoading() throws IOException {
        // Arrange
        Map<String, byte[]> found = loadClasses();

        // Act and Assert
        assertNoReflection(found);
    }

    @Test
    void noPinKitClassReferencesReflectionOrServiceLoading() throws IOException {
        // Arrange
        Map<String, byte[]> found = loadClasses(PIN_KIT_NAMES);

        // Act and Assert
        assertEquals(PIN_KIT_NAMES.size(), found.size());
        assertNoReflection(found);
    }

    @Test
    void pinKitReferencesNoProcessRuntimeFileOrPathApi() throws IOException {
        // Arrange
        Map<String, byte[]> found = loadClasses(PIN_KIT_NAMES);

        // Act and Assert
        assertEquals(PIN_KIT_NAMES.size(), found.size());
        for (Map.Entry<String, byte[]> entry : found.entrySet()) {
            for (String text : readUtf8Constants(entry.getValue())) {
                assertFalse(FORBIDDEN_EXACT.contains(text), entry.getKey() + " references " + text);
                for (String part : FORBIDDEN_FILE_PARTS) {
                    assertFalse(text.contains(part), entry.getKey() + " references " + part);
                }
            }
        }
    }

    private static void assertNoReflection(Map<String, byte[]> found) throws IOException {
        for (Map.Entry<String, byte[]> entry : found.entrySet()) {
            for (String text : readUtf8Constants(entry.getValue())) {
                for (String part : FORBIDDEN_PARTS) {
                    assertFalse(text.contains(part), entry.getKey() + " references " + part);
                }
            }
        }
    }

    private static Map<String, byte[]> loadClasses() throws IOException {
        return loadClasses(CLASS_NAMES);
    }

    private static Map<String, byte[]> loadClasses(List<String> names) throws IOException {
        Map<String, byte[]> found = new LinkedHashMap<>();
        ClassLoader loader = ConfigClassFileTest.class.getClassLoader();
        for (String name : names) {
            try (InputStream in = loader.getResourceAsStream(name + ".class")) {
                if (in != null) {
                    found.put(name, in.readAllBytes());
                }
            }
        }
        return found;
    }

    private static List<String> readUtf8Constants(byte[] bytes) throws IOException {
        List<String> texts = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(bytes))) {
            in.readInt();
            in.readUnsignedShort();
            in.readUnsignedShort();
            int count = in.readUnsignedShort();
            for (int index = 1; index < count; index++) {
                int tag = in.readUnsignedByte();
                if (tag == TAG_UTF8) {
                    texts.add(in.readUTF());
                } else {
                    in.skipNBytes(payloadSize(tag));
                    if (tag == TAG_LONG || tag == TAG_DOUBLE) {
                        index++;
                    }
                }
            }
        }
        return texts;
    }

    private static int payloadSize(int tag) {
        switch (tag) {
            case 7: case 8: case 16: case 19: case 20:
                return 2;
            case 15:
                return 3;
            case 3: case 4: case 9: case 10: case 11: case 12: case 17: case 18:
                return 4;
            case TAG_LONG: case TAG_DOUBLE:
                return 8;
            default:
                throw new IllegalStateException("Unknown constant pool tag " + tag);
        }
    }
}
