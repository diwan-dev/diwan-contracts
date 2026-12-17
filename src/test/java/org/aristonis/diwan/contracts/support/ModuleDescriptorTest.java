// --- about start ---
// desc: Tests the built module descriptor: name, exported packages and requires.
// --- about end ---
package org.aristonis.diwan.contracts.support;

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
import java.util.Optional;
import java.util.Set;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import org.junit.jupiter.api.Test;

class ModuleDescriptorTest {

    private static final String MODULE_NAME = "org.aristonis.diwan.contracts";
    private static final String SUPPORT_PACKAGE = "org.aristonis.diwan.contracts.support";
    private static final String ERROR_PACKAGE = "org.aristonis.diwan.contracts.error";
    private static final String CONFIG_PACKAGE = "org.aristonis.diwan.contracts.config";
    private static final String VALIDATION_PACKAGE = "org.aristonis.diwan.contracts.validation";
    private static final String SUPPORT_EXCEPTION_PACKAGE = SUPPORT_PACKAGE + ".exception";
    private static final String CONFIG_EXCEPTION_PACKAGE = CONFIG_PACKAGE + ".exception";
    private static final String VALIDATION_EXCEPTION_PACKAGE = VALIDATION_PACKAGE + ".exception";
    private static final String CONSOLE_PACKAGE = "org.aristonis.diwan.contracts.console";
    private static final String DESCRIPTOR_FILE = "module-info.class";

    @Test
    void descriptorNamesTheContractsModule() throws Exception {
        // Arrange
        ModuleDescriptor descriptor = readOwnDescriptor();

        // Act
        String name = descriptor.name();

        // Assert
        assertEquals(MODULE_NAME, name);
    }

    @Test
    void supportPackageIsExportedUnqualified() throws Exception {
        // Arrange
        ModuleDescriptor descriptor = readOwnDescriptor();

        // Act
        Optional<ModuleDescriptor.Exports> support = descriptor.exports().stream()
                .filter(exports -> exports.source().equals(SUPPORT_PACKAGE))
                .findFirst();

        // Assert
        assertTrue(support.isPresent());
        assertFalse(support.get().isQualified());
    }

    @Test
    void errorPackageIsExportedUnqualified() throws Exception {
        // Arrange
        ModuleDescriptor descriptor = readOwnDescriptor();

        // Act
        Optional<ModuleDescriptor.Exports> error = descriptor.exports().stream()
                .filter(exports -> exports.source().equals(ERROR_PACKAGE))
                .findFirst();

        // Assert
        assertTrue(error.isPresent());
        assertFalse(error.get().isQualified());
    }

    @Test
    void configPackageIsExportedUnqualified() throws Exception {
        // Arrange
        ModuleDescriptor descriptor = readOwnDescriptor();

        // Act
        Optional<ModuleDescriptor.Exports> config = descriptor.exports().stream()
                .filter(exports -> exports.source().equals(CONFIG_PACKAGE))
                .findFirst();

        // Assert
        assertTrue(config.isPresent());
        assertFalse(config.get().isQualified());
    }

    @Test
    void validationPackageIsExportedUnqualified() throws Exception {
        // Arrange
        ModuleDescriptor descriptor = readOwnDescriptor();

        // Act
        Optional<ModuleDescriptor.Exports> validation = descriptor.exports().stream()
                .filter(exports -> exports.source().equals(VALIDATION_PACKAGE))
                .findFirst();

        // Assert
        assertTrue(validation.isPresent());
        assertFalse(validation.get().isQualified());
    }

    @Test
    void consolePackageIsExportedUnqualified() throws Exception {
        // Arrange
        ModuleDescriptor descriptor = readOwnDescriptor();

        // Act
        Optional<ModuleDescriptor.Exports> console = descriptor.exports().stream()
                .filter(exports -> exports.source().equals(CONSOLE_PACKAGE))
                .findFirst();

        // Assert
        assertTrue(console.isPresent());
        assertFalse(console.get().isQualified());
    }

    @Test
    void exceptionPackagesAreExportedUnqualified() throws Exception {
        // Arrange
        ModuleDescriptor descriptor = readOwnDescriptor();

        // Act
        Set<String> unqualified = descriptor.exports().stream()
                .filter(exports -> !exports.isQualified())
                .map(ModuleDescriptor.Exports::source)
                .collect(Collectors.toSet());

        // Assert
        assertTrue(unqualified.containsAll(Set.of(SUPPORT_EXCEPTION_PACKAGE,
                CONFIG_EXCEPTION_PACKAGE, VALIDATION_EXCEPTION_PACKAGE)));
    }

    @Test
    void groupAndExceptionPackagesAreTheOnlyExportedPackages() throws Exception {
        // Arrange
        ModuleDescriptor descriptor = readOwnDescriptor();

        // Act
        Set<String> exported = descriptor.exports().stream()
                .map(ModuleDescriptor.Exports::source)
                .collect(Collectors.toSet());

        // Assert
        assertEquals(8, descriptor.exports().size());
        assertEquals(Set.of(SUPPORT_PACKAGE, ERROR_PACKAGE, CONFIG_PACKAGE, VALIDATION_PACKAGE,
                CONSOLE_PACKAGE, SUPPORT_EXCEPTION_PACKAGE, CONFIG_EXCEPTION_PACKAGE,
                VALIDATION_EXCEPTION_PACKAGE), exported);
    }

    @Test
    void moduleRequiresOnlyJavaBase() throws Exception {
        // Arrange
        ModuleDescriptor descriptor = readOwnDescriptor();

        // Act
        Set<String> required = descriptor.requires().stream()
                .map(ModuleDescriptor.Requires::name)
                .collect(Collectors.toSet());

        // Assert
        assertEquals(Set.of("java.base"), required);
    }

    private static ModuleDescriptor readOwnDescriptor() throws IOException, URISyntaxException {
        Path location = codeSourceLocation();
        if (Files.isDirectory(location)) {
            return readFromDirectory(location);
        }
        return readFromJar(location);
    }

    private static Path codeSourceLocation() throws URISyntaxException {
        CodeSource codeSource = Arrayable.class.getProtectionDomain().getCodeSource();
        if (codeSource == null) {
            throw new IllegalStateException("No code source for " + Arrayable.class.getName());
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
