// --- about start ---
// desc: Package doc: what belongs in the validation package, type rules included.
// --- about end ---
/**
 * Validation contracts: the interfaces a Diwan package uses to write rules, build a validator and
 * read its errors, without depending on a validator implementation.
 *
 * <p>This package holds the rule interfaces ({@code ValidationRule}, {@code TypeRule}, {@code
 * Failures}, {@code FieldAwareRule}), the view of input and cast values ({@code FieldValues}), the
 * verifier hook ({@code UncompromisedVerifier}), the validator and its factory, the
 * input-object hook ({@code ValidatesWhenResolved}), the error
 * result ({@code ValidationErrors}, {@code FieldErrors}, {@code ValidationError}) and the
 * exceptions: the abstract {@link DiwanContractsValidationException}, whose codes each have a
 * final class in the {@code validation.exception} package, with {@code errors()} only on the
 * {@code DiwanContractsValidationFailedException} class. It does not hold a validator, a rule
 * or a rule parser: diwan-validation or the client supplies them. It holds no message
 * translator: the application owns the text its user reads and maps the message key and the
 * parameters of a {@code ValidationError} to it; without a key it falls back to the rule name or
 * the message. It depends on the JDK, the error package and the support package only.
 *
 * <p>The interfaces of this package grow only by default methods with a documented fallback.
 *
 * <p>The package also holds one package-private helper class, the frozen copy that {@code
 * DiwanContractsValidationFailedException} keeps. Everything else in the package is an interface
 * or an exception.
 */
package org.aristonis.diwan.contracts.validation;
