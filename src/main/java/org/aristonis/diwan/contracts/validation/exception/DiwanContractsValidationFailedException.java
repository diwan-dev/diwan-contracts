// --- about start ---
// desc: The error of a validation that found at least one failure; it carries the errors.
// outline: DiwanContractsValidationFailedException, errors, readObject
// --- about end ---
package org.aristonis.diwan.contracts.validation.exception;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.util.Objects;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.validation.DiwanContractsValidationException;
import org.aristonis.diwan.contracts.validation.ValidationErrors;

/**
 * The error a validation raises when at least one rule failed, code {@code VALIDATION_FAILED}.
 *
 * <p>The context holds the counts {@code fieldCount} and {@code errorCount}; the errors
 * themselves are read from {@link #errors()} and never appear in the message or the context.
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
public final class DiwanContractsValidationFailedException
        extends DiwanContractsValidationException {

    private static final long serialVersionUID = 1L;

    private static final String MESSAGE = "Validation failed";
    private static final String FIELD_COUNT = "fieldCount";
    private static final String ERROR_COUNT = "errorCount";

    private transient ValidationErrors errors;

    /**
     * Creates the error for a validation that found at least one failure.
     *
     * <p>The errors are copied, so later changes of the argument never show in this exception.
     * Input values stay by reference. The counts in the context come from the copy.
     *
     * @param errors the failures found, may be empty
     * @throws NullPointerException if {@code errors} is {@code null}
     */
    public DiwanContractsValidationFailedException(ValidationErrors errors) {
        this(ErrorsSnapshot.of(Objects.requireNonNull(errors, "errors")), MESSAGE);
    }

    // The message parameter only gives this constructor a signature apart from the public one, so
    // the snapshot is taken once and both the counts and the field read that same copy.
    private DiwanContractsValidationFailedException(ValidationErrors snapshot, String message) {
        super(
                DiwanContractsErrorCode.VALIDATION_FAILED,
                message,
                context(
                        FIELD_COUNT, Integer.valueOf(snapshot.fields().size()),
                        ERROR_COUNT, Integer.valueOf(snapshot.count())));
        this.errors = snapshot;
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
