// --- about start ---
// desc: Pins the shape of ConfigRepository: its supertypes, abstract members and kept defaults.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.aristonis.diwan.contracts.support.Arrayable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ConfigRepositoryShapeTest {

    private static final int DECLARED_METHOD_COUNT = 7;

    private static Method declared(String name, Class<?>... parameterTypes) throws NoSuchMethodException {
        return ConfigRepository.class.getDeclaredMethod(name, parameterTypes);
    }

    private static Method inherited(String name, Class<?>... parameterTypes) throws NoSuchMethodException {
        return ConfigRepository.class.getMethod(name, parameterTypes);
    }

    static List<Method> abstractMembers() throws NoSuchMethodException {
        return List.of(
                declared("has", String.class),
                declared("set", String.class, Object.class),
                declared("setAll", Map.class),
                declared("prepend", String.class, Object.class),
                declared("push", String.class, Object.class),
                declared("getStringList", String.class),
                declared("toMap"));
    }

    static List<Method> keptDefaults() throws NoSuchMethodException {
        return List.of(
                inherited("require", String.class),
                inherited("get", String.class, Class.class),
                inherited("getString", String.class),
                inherited("getInt", String.class),
                inherited("getLong", String.class),
                inherited("getDouble", String.class),
                inherited("getBoolean", String.class),
                inherited("getEnum", String.class, Class.class),
                inherited("getDuration", String.class));
    }

    @Test
    void repositoryIsAConfigSourceAndAnArrayable() {
        // Arrange
        Class<?> type = ConfigRepository.class;

        // Act
        boolean isSource = ConfigSource.class.isAssignableFrom(type);
        boolean isArrayable = Arrayable.class.isAssignableFrom(type);

        // Assert
        assertTrue(type.isInterface());
        assertTrue(isSource);
        assertTrue(isArrayable);
    }

    @Test
    void plainSourceIsNotAnArrayable() {
        // Arrange
        Class<?> source = ConfigSource.class;

        // Act
        boolean isArrayable = Arrayable.class.isAssignableFrom(source);

        // Assert
        assertFalse(isArrayable);
    }

    @ParameterizedTest
    @MethodSource("abstractMembers")
    void memberAnImplementerWritesIsAbstract(Method member) {
        // Arrange
        int modifiers = member.getModifiers();

        // Act
        boolean isAbstract = Modifier.isAbstract(modifiers);

        // Assert
        assertTrue(isAbstract, member.getName());
        assertFalse(member.isDefault(), member.getName());
    }

    @ParameterizedTest
    @MethodSource("keptDefaults")
    void readDerivedFromTextStaysADefaultOfTheSource(Method member) {
        // Arrange
        Class<?> owner = member.getDeclaringClass();

        // Act
        boolean isDefault = member.isDefault();

        // Assert
        assertTrue(isDefault, member.getName());
        assertEquals(ConfigSource.class, owner, member.getName());
    }

    @Test
    void writesAndSnapshotReadsReturnTheDocumentedTypes() throws NoSuchMethodException {
        // Arrange
        Method has = declared("has", String.class);
        Method set = declared("set", String.class, Object.class);
        Method setAll = declared("setAll", Map.class);
        Method getStringList = declared("getStringList", String.class);
        Method toMap = declared("toMap");

        // Act
        Class<?> hasType = has.getReturnType();
        Class<?> setType = set.getReturnType();
        Class<?> setAllType = setAll.getReturnType();

        // Assert
        assertEquals(boolean.class, hasType);
        assertEquals(void.class, setType);
        assertEquals(void.class, setAllType);
        assertEquals(List.class, getStringList.getReturnType());
        assertEquals(Map.class, toMap.getReturnType());
    }

    @Test
    void repositoryDeclaresOnlyTheSevenMembers() {
        // Arrange
        Class<?> type = ConfigRepository.class;

        // Act
        Method[] methods = type.getDeclaredMethods();

        // Assert
        assertEquals(DECLARED_METHOD_COUNT, methods.length);
    }

    @Test
    void repositoryDeclaresNoField() {
        // Arrange
        Class<?> type = ConfigRepository.class;

        // Act
        Set<String> fields = new HashSet<>();
        for (Field field : type.getDeclaredFields()) {
            fields.add(field.getName());
        }

        // Assert
        assertTrue(fields.isEmpty(), fields.toString());
    }
}
