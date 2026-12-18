// --- about start ---
// desc: Checks the error-code enums of one package against that package's pin file, rule by rule.
// outline: ErrorCodePin, withColumn, checks, verifyAll
// --- about end ---
package org.aristonis.diwan.contracts.testing.error;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;

/**
 * Checks the error-code enums of one package against that package's pin file, rule by rule.
 *
 * <p>The pin file lists every code the package has shipped, one line each: {@code <code> <KIND>
 * <keys>}, then one more field for each extra column added with {@link #withColumn}. Fields are
 * separated by a single space, and {@code -} stands for a code with no context keys. The file is
 * UTF-8 with LF or CRLF line ends. A line that starts with {@code #} and an empty line are
 * skipped. Nothing is trimmed, and only printable ASCII is allowed.
 *
 * <p>{@code pin.file.noDuplicateCodes} also fails when two enum constants return one code, and
 * {@code pin.enum.noUnpinnedCode} also fails for a constant whose code cannot be written on a pin
 * line.
 *
 * <p>The kit has eight checks, or nine with an extra column, in this order:
 * {@code pin.file.present}, {@code pin.file.notEmpty}, {@code pin.file.wellFormed},
 * {@code pin.file.noDuplicateCodes}, {@code pin.enum.noUnpinnedCode},
 * {@code pin.enum.noRemovedCode}, {@code pin.enum.kind}, {@code pin.enum.contextKeys} and, only
 * on a kit made with {@link #withColumn}, {@code pin.enum.extraColumns}. The names never change
 * once shipped.
 *
 * <p>The context keys of a constant are compared by position with the keys of its pin line, and
 * the kit never sorts them. So {@code contextKeys()} must iterate in declaration order: back it
 * with a {@code LinkedHashSet} or a list, and never build it with {@code Set.of}, whose order is
 * not stable.
 *
 * <p>The kit reads a constant through {@code code()}, {@code kind()} and {@code contextKeys()}
 * only, never through {@code name()} or {@code ordinal()}, so an enum written in Kotlin works the
 * same way.
 *
 * <p>The caller's {@link Supplier} opens the pin file, and the kit calls it inside each check, so
 * it must return a new stream on every call; a stream that is reused or already read fails the
 * later checks. The resource name is used only in messages. For example:
 *
 * <pre>{@code
 * new ErrorCodePin(
 *         () -> MyTest.class.getResourceAsStream("shipped-codes.txt"),
 *         "shipped-codes.txt",
 *         MyErrorCode.class)
 * }</pre>
 *
 * <p>Because the caller opens the stream, the module path never blocks the kit from reading a
 * resource of the caller's module.
 *
 * <p>The kit stops silent drift, not a planned change. A planned change edits the enum and its pin
 * line in one commit and adds a BREAKING line to the unreleased change log. A new code goes at the
 * end of the pin file; the kit does not check that, because it never reads where a code stands in
 * the file. A removed code is never reused.
 *
 * <p>A failure is an {@link AssertionError} with the message {@code rule <name>: <detail>}. The
 * detail holds line numbers, codes, kind names, column names and the resource name, and never a
 * context key, a column value, a path or the text of an exception. One exception to that: an
 * {@link AssertionError} thrown by the caller's own supplier, enum or column function keeps its
 * message, because that text is the caller's own test text.
 *
 * <p>Client use, one of:
 * <ul>
 *   <li>JUnit: one test method that calls {@code verifyAll()}, or a {@code @TestFactory} that
 *       makes one dynamic test per element of {@link #checks()}, each calling
 *       {@link ContractCheck#run()} and named by {@link ContractCheck#name()}.
 *   <li>Kotlin: {@code ErrorCodePin({ javaClass.getResourceAsStream("shipped-codes.txt") },
 *       "shipped-codes.txt", MyErrorCode::class.java).verifyAll()}.
 * </ul>
 *
 * <p>A kit is immutable. Building it does no IO, the checks hold no state, and it is safe on any
 * thread. It never calls git: the comparison with a release is the job of a script in the
 * repository.
 *
 * <p>The kit is published as the testing artifact {@code
 * org.aristonis:diwan-contracts-testing:<version>}, in the same version as the contracts jar. Add
 * it in test scope.
 */
public final class ErrorCodePin {

    private static final String LABEL = "pin";

    private final PinSpec spec;

    /**
     * Creates the kit for the enums of one package and one pin file.
     *
     * <p>The enum array is copied on entry with a plain loop. The supplier is not called and no IO
     * happens here. Constants are taken in declaration order, and enums in the order they are
     * passed.
     *
     * @param pin the supplier of the pin file stream, called inside each check
     * @param resourceName the name of the pin file, used only in messages
     * @param enumClasses the enum classes that implement {@code ErrorCode}, at least one
     * @throws NullPointerException if {@code pin}, {@code resourceName}, the array or an
     *     element is {@code null}
     * @throws IllegalArgumentException if the resource name is blank, no enum class is given or a
     *     class is not an enum; the message names the class
     */
    @SafeVarargs
    @SuppressWarnings("varargs") // the array is copied by PinSpec.of and never exposed
    public ErrorCodePin(
            Supplier<? extends InputStream> pin,
            String resourceName,
            Class<? extends ErrorCode>... enumClasses) {
        this(PinSpec.of(pin, resourceName, enumClasses));
    }

    private ErrorCodePin(PinSpec spec) {
        this.spec = spec;
    }

    /**
     * Returns a new kit that also checks one extra pin column.
     *
     * <p>This kit is unchanged. Columns follow in call order, after the keys. The function must
     * return a non-empty text that has no space, tab or non-ASCII character, and never
     * {@code null}. The function is applied to every constant of every enum passed to the kit, so
     * with enums of different kinds it must tell them apart, for example with {@code instanceof},
     * or the kit should be made for one enum only. There is no marker for an absent value: write
     * {@code -} as the text, both in the function and on the pin line.
     *
     * @param name the column name, shown in failure details
     * @param value the function from a constant to the column text
     * @return a new kit with the extra column; never null
     * @throws NullPointerException if {@code name} or {@code value} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public ErrorCodePin withColumn(String name, Function<? super ErrorCode, String> value) {
        return new ErrorCodePin(spec.withColumn(name, value));
    }

    /**
     * Returns one check per rule, so a test framework can report each rule on its own.
     *
     * <p>The list holds eight checks, or nine after {@link #withColumn}, in a fixed order; the
     * class description gives the names. Every call builds the list again. The call does no IO, so
     * it returns even when the pin file is missing.
     *
     * @return the checks in a fixed order; never null, and unmodifiable
     */
    public List<ContractCheck> checks() {
        List<ContractCheck> all = new ArrayList<>();
        all.addAll(PinFileChecks.of(spec));
        all.addAll(PinEnumChecks.of(spec));
        return Collections.unmodifiableList(all);
    }

    /**
     * Runs every check and reports all the broken rules together.
     *
     * <p>The method does not stop at the first failure. The message is {@code N of M pin rules
     * failed:} followed by one line per failed rule, and each failure is also attached as a
     * suppressed error. The method returns normally when every check passes.
     *
     * @throws AssertionError if at least one rule is broken
     */
    public void verifyAll() {
        ContractCheck.verifyAll(checks(), LABEL);
    }
}
