// --- about start ---
// desc: One enum constant of a pin kit with its position, enum class name and code snapshot.
// outline: PinConstant, listOf, position, code, isWritableCode, kind, contextKeysSnapshot
// --- about end ---
package org.aristonis.diwan.contracts.testing.error;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;

/**
 * One constant of an enum under test, as the pin checks see it.
 *
 * <p>The constant is read only through {@code code()}, {@code kind()} and {@code contextKeys()},
 * never through the enum's own name or ordinal, so a constant whose methods are overridden is
 * judged by what it reports. The code is read once when the list is built. Each other foreign call
 * is made by the check that needs it, once per constant. A value is immutable and holds no code
 * text in any message of its own.
 */
final class PinConstant {

    private final int position;
    private final String enumClassName;
    private final ErrorCode constant;
    private final String code;

    private PinConstant(int position, String enumClassName, ErrorCode constant, String code) {
        this.position = position;
        this.enumClassName = enumClassName;
        this.constant = constant;
        this.code = code;
    }

    /**
     * Lists the constants of every enum class of the spec.
     *
     * <p>The enum classes are walked in the order passed and the constants in declaration order.
     * An enum class that reports no constants contributes none. Each constant's {@code code()} is
     * called once, here.
     *
     * @param spec the validated kit input; not null
     * @return the constants in order, numbered from 1 across all enums; unmodifiable, never null
     */
    static List<PinConstant> listOf(PinSpec spec) {
        List<PinConstant> constants = new ArrayList<>();
        for (Class<? extends ErrorCode> enumClass : spec.enumClasses()) {
            ErrorCode[] found = enumClass.getEnumConstants();
            if (found == null) {
                continue;
            }
            for (ErrorCode each : found) {
                constants.add(
                        new PinConstant(
                                constants.size() + 1, enumClass.getName(), each, each.code()));
            }
        }
        return Collections.unmodifiableList(constants);
    }

    /**
     * Returns the position of the constant.
     *
     * @return the 1-based position across all enums, in the order passed
     */
    int position() {
        return position;
    }

    /**
     * Returns the name of the enum class.
     *
     * @return the binary name of the class that declares the constant; never null
     */
    String enumClassName() {
        return enumClassName;
    }

    /**
     * Returns the constant itself.
     *
     * @return the constant; never null
     */
    ErrorCode constant() {
        return constant;
    }

    /**
     * Returns the code read when the list was built.
     *
     * @return the code as the constant reported it; null when the constant reported none
     */
    String code() {
        return code;
    }

    /**
     * Tells whether the code can be written as the first token of a pin line.
     *
     * <p>A code is writable when it is not null, not empty, holds only printable ASCII without a
     * space, and does not start with {@code #}.
     *
     * @return true when the code can be written on a pin line
     */
    boolean isWritableCode() {
        return PinLine.isWritableToken(code) && code.charAt(0) != PinLine.COMMENT_MARK;
    }

    /**
     * Reads the kind of the constant.
     *
     * <p>This makes a fresh foreign call, so a check calls it once per constant.
     *
     * @return the kind as the constant reports it
     */
    ErrorKind kind() {
        return constant.kind();
    }

    /**
     * Copies the context keys of the constant, in the order the constant's set iterates them.
     *
     * <p>This makes a fresh foreign call, so a check calls it once per constant. The copy is
     * compared by position and never sorted.
     *
     * @return a new list of the keys in iteration order
     */
    List<String> contextKeysSnapshot() {
        return new ArrayList<>(constant.contextKeys());
    }
}
