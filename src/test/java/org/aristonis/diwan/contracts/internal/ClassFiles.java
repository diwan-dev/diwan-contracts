// --- about start ---
// desc: Test helper that loads compiled classes from the classpath and checks their bytes for
// the Java 17 class-file version and for forbidden reflection or service-loading references.
// outline: ClassFiles, load, loadPackage, assertJava17, assertNoReflection, readUtf8Constants
// --- about end ---
package org.aristonis.diwan.contracts.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Loads compiled classes by name or by package folder and scans their bytes.
 *
 * <p>The scans read the constant pool of each class, so they see every name a class refers to
 * without loading the class.
 *
 * <p>Thread safety: stateless; every method may be called from any thread.
 */
public final class ClassFiles {

    private static final int MAGIC = 0xCAFEBABE;
    private static final int JAVA_17_MAJOR = 61;
    private static final String CLASS_SUFFIX = ".class";
    private static final List<String> FORBIDDEN_PARTS = List.of(
            "java/lang/" + "reflect", "for" + "Name", "java/util/Service" + "Loader");

    private static final int TAG_UTF8 = 1;
    private static final int TAG_LONG = 5;
    private static final int TAG_DOUBLE = 6;

    private ClassFiles() {}

    /**
     * Loads the bytes of the named classes from the classpath, skipping a name with no class.
     *
     * @param internalNames the internal class names, such as {@code org/example/Type}
     * @return the class bytes by internal name in the order given; never null
     * @throws IOException when a class resource cannot be read
     */
    public static Map<String, byte[]> load(List<String> internalNames) throws IOException {
        Map<String, byte[]> found = new LinkedHashMap<>();
        ClassLoader loader = ClassFiles.class.getClassLoader();
        for (String name : internalNames) {
            try (InputStream in = loader.getResourceAsStream(name + CLASS_SUFFIX)) {
                if (in != null) {
                    found.put(name, in.readAllBytes());
                }
            }
        }
        return found;
    }

    /**
     * Loads every class found under a package folder of the classpath, nested folders included.
     *
     * @param folder the package folder, such as {@code org/example/}
     * @return the class bytes by internal name, sorted by name; never null
     * @throws IOException when the folder or a class file cannot be read
     */
    public static Map<String, byte[]> loadPackage(String folder) throws IOException {
        String base = folder.endsWith("/") ? folder : folder + "/";
        URL url = ClassFiles.class.getClassLoader().getResource(base);
        if (url == null) {
            throw new IOException("No classpath folder " + base);
        }
        Path root;
        try {
            root = Paths.get(url.toURI());
        } catch (URISyntaxException e) {
            throw new IOException("Bad classpath folder " + base, e);
        }
        List<Path> files;
        try (Stream<Path> walk = Files.walk(root)) {
            files = walk.filter(path -> path.toString().endsWith(CLASS_SUFFIX))
                    .sorted()
                    .collect(Collectors.toList());
        }
        Map<String, byte[]> found = new LinkedHashMap<>();
        for (Path file : files) {
            String relative = root.relativize(file).toString().replace('\\', '/');
            String name = base + relative.substring(0, relative.length() - CLASS_SUFFIX.length());
            found.put(name, Files.readAllBytes(file));
        }
        return found;
    }

    /**
     * Fails the test unless every class has the class-file magic number and major version 61.
     *
     * @param found the class bytes by internal name
     * @throws IOException when class bytes cannot be read
     */
    public static void assertJava17(Map<String, byte[]> found) throws IOException {
        for (Map.Entry<String, byte[]> entry : found.entrySet()) {
            try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(entry.getValue()))) {
                assertEquals(MAGIC, in.readInt(), entry.getKey());
                in.readUnsignedShort();
                assertEquals(JAVA_17_MAJOR, in.readUnsignedShort(), entry.getKey());
            }
        }
    }

    /**
     * Fails the test when any class refers to reflection or service loading.
     *
     * @param found the class bytes by internal name
     * @throws IOException when class bytes cannot be read
     */
    public static void assertNoReflection(Map<String, byte[]> found) throws IOException {
        for (Map.Entry<String, byte[]> entry : found.entrySet()) {
            for (String text : readUtf8Constants(entry.getValue())) {
                for (String part : FORBIDDEN_PARTS) {
                    assertFalse(text.contains(part), entry.getKey() + " references " + part);
                }
            }
        }
    }

    /**
     * Reads every UTF-8 text constant of a class file.
     *
     * @param bytes the class-file bytes
     * @return the UTF-8 constants in pool order; never null
     * @throws IOException when the bytes are not a readable class file
     */
    public static List<String> readUtf8Constants(byte[] bytes) throws IOException {
        List<String> texts = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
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
