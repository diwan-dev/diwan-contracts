// --- about start ---
// desc: Contract for a stable error code: namespace, name, kind and required context keys.
// outline: namespace, caseName, kind, contextKeys, code
// --- about end ---
package org.aristonis.diwan.contracts.error;

import java.io.Serializable;
import java.util.Set;

/**
 * Names one kind of failure that a Diwan library can report, with a stable, machine-readable code.
 *
 * <p>A code is the pair of a package namespace and a constant name, joined as
 * {@code namespace.NAME}. It also carries the {@link ErrorKind} of the failure and the names of the
 * context values every exception with this code must hold. A code that has shipped changes or is
 * removed only on purpose, as a BREAKING change (a minor version bump while the library is 0.x, a
 * major bump from 1.0), because its namespace, name, kind and context keys are part of the public
 * contract: callers branch on them and log pipelines index them. A removed code is never reused
 * with another meaning.
 *
 * <p>Each package defines its own codes, normally as an enum that implements this interface.
 * {@code ErrorCode} extends {@link Serializable} because exceptions store the code they were
 * created with, and an exception must stay serializable.
 *
 * @implSpec An implementation is an enum. Every method returns a non-null result, and every result
 *     is stable: the same constant returns the same value for the whole life of the library.
 *     {@link #namespace()} is dotted lower case, {@link #caseName()} is the constant name, and
 *     {@link #contextKeys()} is an unmodifiable set.
 */
public interface ErrorCode extends Serializable {

    /**
     * Returns the namespace of the package that owns this code.
     *
     * <p>The namespace is dotted lower case, for example {@code diwan.core}.
     *
     * @return the package namespace; never null
     */
    String namespace();

    /**
     * Returns the constant name of this code.
     *
     * <p>The method is not called {@code name()} so that a Kotlin enum can implement this interface:
     * the {@code name} of a Kotlin enum is a final property with the same JVM signature.
     *
     * @implSpec A Java enum returns {@code name()}.
     * @return the constant name in upper snake case, such as {@code UNKNOWN}; never null
     */
    String caseName();

    /**
     * Returns the kind of failure this code stands for.
     *
     * @return the failure kind; never null
     */
    ErrorKind kind();

    /**
     * Returns the names of the context values every exception with this code carries.
     *
     * <p>The set is never {@code null} and may be empty. Callers must not modify it, and its
     * iteration order is the order in which the keys were declared.
     *
     * @implSpec An implementation returns an unmodifiable set whose iteration order is the
     *     declaration order of the keys.
     * @return the required context keys; never null, may be empty
     */
    Set<String> contextKeys();

    /**
     * Returns the full code, the namespace and the name joined with a dot.
     *
     * <p>For example, the {@code UNKNOWN} constant of the {@code diwan.core} namespace returns
     * {@code diwan.core.UNKNOWN}.
     *
     * @return the full code; never null
     */
    default String code() {
        return namespace() + "." + caseName();
    }
}
