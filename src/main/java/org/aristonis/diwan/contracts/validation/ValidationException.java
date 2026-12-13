// --- about start ---
// desc: The coded error of the validation area, built only through one static factory per code.
// outline: failed, alreadyRun, verifierUnavailable, runInProgress, errors, readObject
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.DiwanContractsException;

/**
 * The error a validation raises on purpose.
 *
 * <p>Each {@link DiwanContractsErrorCode} of the {@code VALIDATION_} family has one static factory,
 * so the context keys and the value-free messages cannot drift between implementations. The
 * factories are public because validators in other packages raise the same errors.
 *
 * <p>The message is constant text and the context holds only counts. No field name and no input
 * value appears in the message, the context or {@code toString()}. No cause is ever attached,
 * because the text of a cause can quote an input value. The wording of a message is not part of
 * the contract: classify an error by {@link #errorCode()}.
 *
 * <p>The errors travel with the exception only in memory. An exception read back from a
 * serialization stream has an <strong>empty</strong> {@link #errors()}: only its code, its message
 * and its counts survive. Do not decide anything on a deserialized {@link #errors()}, and do not
 * deserialize data from an untrusted source.
 *
 * <p>Retaining the exception retains the input values and the rule objects of its errors. Do not
 * log or serialize {@link #errors()}; the application masks what it shows. A validator's
 * {@code validate()} or {@code validated()} may rethrow the same cached exception, so the
 * identity of a thrown instance is not guaranteed.
 *
 * <p>Thread safety: immutable after construction, safe to share and to throw across threads.
 */
public final class ValidationException extends DiwanContractsException {

    private static final long serialVersionUID = 1L;

    private static final String FIELD_COUNT = "fieldCount";
    private static final String ERROR_COUNT = "errorCount";

    private transient ValidationErrors errors;

    private ValidationException(
            DiwanContractsErrorCode code,
            String message,
            Map<String, Object> context,
            ValidationErrors errors) {
        super(Objects.requireNonNull(code, "code"), message, context);
        this.errors = Objects.requireNonNull(errors, "errors");
    }

    /**
     * Creates the error for a validation that found at least one failure.
     *
     * <p>The errors are copied, so later changes of the argument never show in this exception.
     * Input values stay by reference. The counts in the context come from the copy.
     *
     * @param errors the failures found, may be empty
     * @return the error with code {@code VALIDATION_FAILED}
     * @throws NullPointerException if {@code errors} is {@code null}
     */
    public static ValidationException failed(ValidationErrors errors) {
        Objects.requireNonNull(errors, "errors");
        ValidationErrors snapshot = ErrorsSnapshot.of(errors);
        return new ValidationException(
                DiwanContractsErrorCode.VALIDATION_FAILED,
                "Validation failed",
                context(
                        FIELD_COUNT, Integer.valueOf(snapshot.fields().size()),
                        ERROR_COUNT, Integer.valueOf(snapshot.count())),
                snapshot);
    }

    /**
     * Creates the error for {@code sometimes} or {@code after} called on a validator that has
     * already run.
     *
     * @return the error with code {@code VALIDATION_ALREADY_RUN} and an empty {@link #errors()}
     */
    public static ValidationException alreadyRun() {
        return new ValidationException(
                DiwanContractsErrorCode.VALIDATION_ALREADY_RUN,
                "The validator has already run; add sometimes and after before the first result",
                Collections.<String, Object>emptyMap(),
                ErrorsSnapshot.empty());
    }

    /**
     * Creates the error for a verifier that could not reach its source of compromised values.
     *
     * @return the error with code {@code VALIDATION_VERIFIER_UNAVAILABLE} and an empty
     *     {@link #errors()}
     */
    public static ValidationException verifierUnavailable() {
        return new ValidationException(
                DiwanContractsErrorCode.VALIDATION_VERIFIER_UNAVAILABLE,
                "The compromised-value source could not be reached",
                Collections.<String, Object>emptyMap(),
                ErrorsSnapshot.empty());
    }

    /**
     * Creates the error for a result call made while the validation run is in progress.
     *
     * @return the error with code {@code VALIDATION_RUN_IN_PROGRESS} and an empty
     *     {@link #errors()}
     */
    public static ValidationException runInProgress() {
        return new ValidationException(
                DiwanContractsErrorCode.VALIDATION_RUN_IN_PROGRESS,
                "A result was requested while the validation run is in progress",
                Collections.<String, Object>emptyMap(),
                ErrorsSnapshot.empty());
    }

    /**
     * Returns the failures captured when this exception was created.
     *
     * <p>After deserialization this is empty, because the errors are transient.
     *
     * @return the immutable errors, the same instance on every call, never {@code null}
     */
    public ValidationErrors errors() {
        return errors;
    }

    /**
     * Restores the exception from a stream and resets its errors to empty.
     *
     * @param in the stream to read from
     * @throws IOException if the stream cannot be read or the base state is invalid
     * @throws ClassNotFoundException if a class in the stream cannot be found
     */
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        this.errors = ErrorsSnapshot.empty();
    }
}
