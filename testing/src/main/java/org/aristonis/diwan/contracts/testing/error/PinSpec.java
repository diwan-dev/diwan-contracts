// --- about start ---
// desc: The validated input of one error-code pin kit: pin supplier, name, enum classes, columns.
// outline: PinSpec, of, withColumn, pin, resourceName, enumClasses, columns, Column
// --- about end ---
package org.aristonis.diwan.contracts.testing.error;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.ErrorCode;

/**
 * The validated input of one pin kit: the supplier of the pin stream, the name of the pin file,
 * the enum classes and the extra columns.
 *
 * <p>A value is immutable. Every list is copied on entry and handed out unmodifiable, and
 * {@link #withColumn(String, Function)} returns a new value instead of changing this one. The
 * supplier is stored and never called here, so building a value does no IO. Messages of a rejected
 * argument name the class or the argument and never a value or a path.
 */
final class PinSpec {

    private final Supplier<? extends InputStream> pin;
    private final String resourceName;
    private final List<Class<? extends ErrorCode>> enumClasses;
    private final List<Column> columns;

    private PinSpec(
            Supplier<? extends InputStream> pin,
            String resourceName,
            List<Class<? extends ErrorCode>> enumClasses,
            List<Column> columns) {
        this.pin = pin;
        this.resourceName = resourceName;
        this.enumClasses = enumClasses;
        this.columns = columns;
    }

    /**
     * Validates the arguments of the kit and builds the input.
     *
     * @param pin the supplier of the pin file stream; not null
     * @param resourceName the name of the pin file, used only in messages; not null or blank
     * @param enumClasses the enum classes that implement {@code ErrorCode}; not null, at least
     *     one, with no null element and each an enum
     * @return the validated input, with no extra column; never null
     * @throws NullPointerException if {@code pin}, {@code resourceName}, the array or an
     *     element is {@code null}
     * @throws IllegalArgumentException if the name is blank, no class is given or a class is
     *     not an enum
     */
    static PinSpec of(
            Supplier<? extends InputStream> pin,
            String resourceName,
            Class<? extends ErrorCode>[] enumClasses) {
        Objects.requireNonNull(pin, "pin");
        Objects.requireNonNull(resourceName, "resourceName");
        Objects.requireNonNull(enumClasses, "enumClasses");
        requireNotBlank(resourceName, "resourceName");
        if (enumClasses.length == 0) {
            throw new IllegalArgumentException("enumClasses must name at least one enum class");
        }
        // A plain loop: Arrays.asList on the generic array would warn about heap pollution.
        List<Class<? extends ErrorCode>> copy = new ArrayList<>();
        for (Class<? extends ErrorCode> enumClass : enumClasses) {
            Objects.requireNonNull(enumClass, "enumClasses element");
            if (!enumClass.isEnum()) {
                throw new IllegalArgumentException(
                        "not an enum class: " + enumClass.getName());
            }
            copy.add(enumClass);
        }
        return new PinSpec(
                pin,
                resourceName,
                Collections.unmodifiableList(copy),
                Collections.<Column>emptyList());
    }

    /**
     * Returns a new input that also checks one extra pin column.
     *
     * @param name the column name, shown in failure details; not null or blank
     * @param function the function from a constant to the column text; not null
     * @return a new input with the column added after the existing ones; never null
     * @throws NullPointerException if {@code name} or {@code function} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    PinSpec withColumn(String name, Function<? super ErrorCode, String> function) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(function, "function");
        requireNotBlank(name, "name");
        List<Column> next = new ArrayList<>(columns);
        next.add(new Column(name, function));
        return new PinSpec(pin, resourceName, enumClasses, Collections.unmodifiableList(next));
    }

    private static void requireNotBlank(String text, String argument) {
        if (text.trim().isEmpty()) {
            throw new IllegalArgumentException(argument + " must not be blank");
        }
    }

    /**
     * Returns the supplier of the pin file stream.
     *
     * @return the supplier; never null
     */
    Supplier<? extends InputStream> pin() {
        return pin;
    }

    /**
     * Returns the name of the pin file.
     *
     * @return the name, used only in messages; never null or blank
     */
    String resourceName() {
        return resourceName;
    }

    /**
     * Returns the enum classes in the order they were given.
     *
     * @return the enum classes; never null, never empty, unmodifiable
     */
    List<Class<? extends ErrorCode>> enumClasses() {
        return enumClasses;
    }

    /**
     * Returns the extra columns in call order.
     *
     * @return the columns; never null, unmodifiable, empty when none was added
     */
    List<Column> columns() {
        return columns;
    }

    /** One extra pin column: its name and the function that gives its text for a constant. */
    static final class Column {

        private final String name;
        private final Function<? super ErrorCode, String> function;

        private Column(String name, Function<? super ErrorCode, String> function) {
            this.name = name;
            this.function = function;
        }

        /**
         * Returns the column name.
         *
         * @return the name shown in failure details; never null or blank
         */
        String name() {
            return name;
        }

        /**
         * Returns the function that gives the column text.
         *
         * @return the function from a constant to its column text; never null
         */
        Function<? super ErrorCode, String> function() {
            return function;
        }
    }
}
