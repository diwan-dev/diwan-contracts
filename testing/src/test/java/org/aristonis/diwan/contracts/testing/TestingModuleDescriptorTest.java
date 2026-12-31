// --- about start ---
// desc: Tests the built descriptor of the testing module: name, the six exported packages
// and requires.
// --- about end ---
package org.aristonis.diwan.contracts.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.lang.module.ModuleDescriptor;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.Set;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import org.junit.jupiter.api.Test;

class TestingModuleDescriptorTest {

    private static final String MODULE_NAME = "org.aristonis.diwan.contracts.testing";
    private static final String CONTRACTS_MODULE = "org.aristonis.diwan.contracts";
    private static final String TESTING_PACKAGE = "org.aristonis.diwan.contracts.testing";
    private static final int EXPORT_COUNT = 6;
    private static final String DESCRIPTOR_FILE = "module-info.class";

    @Test
    void descriptorNamesTheTestingModule() throws Exception {
        // Arrange
        ModuleDescriptor descriptor = readTestingDescriptor();

        // Act
        String name = descriptor.name();

        // Assert
        assertEquals(MODULE_NAME, name);
    }

    @Test
    void kitRootAndFiveGroupPackagesAreExported() throws Exception {
        // Arrange
        ModuleDescriptor descriptor = readTestingDescriptor();

        // Act
        Set<String> exported = descriptor.exports().stream()
                .map(ModuleDescriptor.Exports::source)
                .collect(Collectors.toSet());

        // Assert
        assertEquals(EXPORT_COUNT, descriptor.exports().size());
        assertEquals(
                Set.of(
                        TESTING_PACKAGE,
                        TESTING_PACKAGE + ".config",
                        TESTING_PACKAGE + ".console",
                        TESTING_PACKAGE + ".error",
                        TESTING_PACKAGE + ".support",
                        TESTING_PACKAGE + ".validation"),
                exported);
        assertFalse(exported.contains(TESTING_PACKAGE + ".internal"));
    }

    @Test
    void exportedPackagesAreUnqualified() throws Exception {
        // Arrange
        ModuleDescriptor descriptor = readTestingDescriptor();

        // Act
        boolean hasQualified = descriptor.exports().stream()
                .anyMatch(ModuleDescriptor.Exports::isQualified);

        // Assert
        assertFalse(hasQualified);
    }

    @Test
    void contractsModuleIsRequiredTransitively() throws Exception {
        // Arrange
        ModuleDescriptor descriptor = readTestingDescriptor();

        // Act
        boolean isTransitive = descriptor.requires().stream()
                .anyMatch(requires -> requires.name().equals(CONTRACTS_MODULE)
                        && requires.modifiers()
                                .contains(ModuleDescriptor.Requires.Modifier.TRANSITIVE));

        // Assert
        assertTrue(isTransitive);
    }

    @Test
    void moduleRequiresOnlyJavaBaseAndContracts() throws Exception {
        // Arrange
        ModuleDescriptor descriptor = readTestingDescriptor();

        // Act
        Set<String> required = descriptor.requires().stream()
                .map(ModuleDescriptor.Requires::name)
                .collect(Collectors.toSet());

        // Assert
        assertEquals(Set.of("java.base", CONTRACTS_MODULE), required);
    }

    private static ModuleDescriptor readTestingDescriptor()
            throws IOException, URISyntaxException {
        Path location = codeSourceLocation();
        if (Files.isDirectory(location)) {
            return readFromDirectory(location);
        }
        return readFromJar(location);
    }

    private static Path codeSourceLocation() throws URISyntaxException {
        CodeSource codeSource = ContractCheck.class.getProtectionDomain().getCodeSource();
        if (codeSource == null) {
            throw new IllegalStateException("No code source for " + ContractCheck.class.getName());
        }
        return Path.of(codeSource.getLocation().toURI());
    }

    private static ModuleDescriptor readFromDirectory(Path directory) throws IOException {
        try (InputStream in = Files.newInputStream(directory.resolve(DESCRIPTOR_FILE))) {
            return ModuleDescriptor.read(in);
        }
    }

    private static ModuleDescriptor readFromJar(Path jarPath) throws IOException {
        try (JarFile jar = new JarFile(jarPath.toFile())) {
            ZipEntry entry = jar.getEntry(DESCRIPTOR_FILE);
            if (entry == null) {
                throw new IllegalStateException(DESCRIPTOR_FILE + " missing from " + jarPath);
            }
            try (InputStream in = jar.getInputStream(entry)) {
                return ModuleDescriptor.read(in);
            }
        }
    }
}
