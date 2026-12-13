// --- about start ---
// desc: Package doc: what belongs in the validation package.
// --- about end ---
/**
 * Validation contracts: the interfaces a Diwan package uses to write rules, build a validator and
 * read its errors, without depending on a validator implementation.
 *
 * <p>This package holds the rule interfaces ({@code ValidationRule}, {@code Failures}, {@code
 * DataAwareRule}, {@code ValidatorAwareRule}), the verifier hook ({@code UncompromisedVerifier}),
 * the validator and its factory, the input-object hook ({@code ValidatesWhenResolved}), the error
 * result ({@code ValidationErrors}, {@code FieldErrors}, {@code ValidationError}) and {@code
 * ValidationException}. It does not hold a validator, a rule, a rule parser or a message
 * translator: diwan-validation or the client supplies them. It depends on the JDK, the error
 * package and the support package only.
 *
 * <p>The interfaces of this package grow only by default methods with a documented fallback.
 *
 * <p>The package also holds one package-private helper class, the frozen copy that {@code
 * ValidationException} keeps. Everything else in the package is an interface or the exception.
 */
package org.aristonis.diwan.contracts.validation;
