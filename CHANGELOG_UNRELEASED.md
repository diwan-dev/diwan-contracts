# Unreleased changes

> **Work in progress.** This file lists what has changed since the last release, for features that are
> still being built. An entry here can still change or be removed before the release. At the release,
> the entries move into [CHANGELOG.md](CHANGELOG.md) under the new version and this file is emptied.
> Released versions are listed only in [CHANGELOG.md](CHANGELOG.md).

The entries use the [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) sections.

### Added

- New package `org.aristonis.diwan.contracts.validation`, the fourth exported package. It holds
  `ValidationRule`, `Failures`, `DataAwareRule`, `ValidatorAwareRule`, `UncompromisedVerifier`,
  `Validator`, `Factory`, `ValidatesWhenResolved`, `ValidationErrors`, `FieldErrors`,
  `ValidationError` and `ValidationException`. A rule names itself with `ruleName()`, a lowercase
  name made of letters, digits and underscores. Errors are structured (field, input, message,
  rule) and grouped by field. `Validator` has six result calls; the sixth, `getMessageBag()`, runs
  the validation once. `ValidationException.errors()` returns the grouped errors.
- `Factory.make(data, rules)` builds a validator. The validator never changes rule text:
  `ValidationError.message()` is the finished sentence the rule reported. An application translates
  by `error.rule().ruleName()` and `error.field()`.
- Any `Throwable` thrown by a rule or an after rule, an exception or an error, ends the run. Every
  later result call throws the same object; a retry needs a new validator. A `VirtualMachineError`
  passes through unstored.
- A list index in a rule key is `0|[1-9][0-9]*`. `01`, `+1` and non-ASCII digits name no list item. A map key is matched by `equals`, so a map key `01` is found.
- `Validator.after(ValidationRule)` adds a rule that runs once after all field rules, with the
  whole input as its value. A result call made from inside a rule throws
  `ValidationException.runInProgress()`.
- The validator gives one read-only view of the input to every data-aware rule, and the rule keeps
  it without copying. `validated()` returns the keys that have a rule of their own, plus the
  parents that hold them, in the shape of the input: a map stays a map, and items kept from a
  list stay a `List` in input order. A present key whose value is null is kept with the value null, and keys come in rule order. A parent key with a rule and no ruled keys under it comes back
  whole.
- New `MessageProvider`, `MessageBag` and `MessageBagException` in the `support` package.
  `MessageBag.matching` treats `*` as a wildcard only; a key equal to the pattern text gets no
  special rank.
- Five error codes in `DiwanContractsErrorCode`: `VALIDATION_FAILED` (context keys `fieldCount` and
  `errorCount`), `VALIDATION_ALREADY_RUN`, `VALIDATION_VERIFIER_UNAVAILABLE`, `MESSAGE_EMPTY`
  (raised as `MessageBagException`) and `VALIDATION_RUN_IN_PROGRESS`. `DiwanContractsException`
  gained protected `context(...)` helpers for subclasses.
- New `MessageBagContract` in the test kit. It runs named checks for a message bag, under the
  `bag.*` names. Check names do not change once shipped.
- New `UncompromisedVerifierContract` and `VerifierSource` in the test kit. It runs named checks
  for a verifier, under the `verifier.*` names, including that a source failure becomes
  `verifierUnavailable()` with no cause.
- New `ValidatorContract` in the `diwan-contracts-testing` kit. It runs 56 named checks for a
  `Factory` and the `Validator` it builds, under the `validator.<group>.<name>` names. Run them
  with `new ValidatorContract(MyFactory::new).verifyAll()`. Check names do not change once shipped.
- New `Jsonable` in the `support` package. `toJson()` returns one compact RFC 8259 value as a
  `String`. It never returns null and throws `JsonEncodingException` when the object cannot be
  written. The default method `toJson(JsonEncoder)` returns `toJson()`, and an encoder calls
  `value.toJson(this)` for each nested value so the caller's encoder reaches every level. The
  text is trusted code output, placed as it is and never validated. It is not HTML-safe. A type
  that is both `Jsonable` and `Arrayable` is written from `toJson()`.
- New `JsonEncoder` in the `support` package, with `encode` and `encodePretty`. It is the
  extension point for JSON: a caller passes an encoder on each call, and there is no
  registration. An encoder is thread-safe (its only state is a per-thread depth count), works
  on a fixed value model, and fixes the meaning of the output, not its exact bytes. `JsonEncoder.MAX_DEPTH` is 512. The type order
  is fixed: `Jsonable`, `Arrayable`, `Map`, `List`, then `null`, `String`, `Boolean` and the
  numbers. An exception from a user `toJson()` or `toMap()` passes through unchanged, a `null`
  result is `JSON_UNSUPPORTED_TYPE`, and an unexpected library failure in an adapter is the shared
  `UNKNOWN` code with `causeType` set to the class name, and the library exception is kept as
  the cause.
- New `JsonEncodingException` in the `support` package, a final class. Its factories are
  `unsupportedType`, `notFinite`, `keyNotString(type)`, `keyNotString()`, `tooDeep` and
  `invalidText`. It never carries the value that failed and never has a cause.
- Five error codes in `DiwanContractsErrorCode`, all of the `USAGE` kind: `JSON_UNSUPPORTED_TYPE`
  (context key `type`), `JSON_NOT_FINITE`, `JSON_KEY_NOT_STRING` (context key `type`),
  `JSON_TOO_DEEP` (context key `depth`) and `JSON_INVALID_TEXT`.
- New `JsonEncoderContract` in the `diwan-contracts-testing` kit. It runs 64 named checks in
  nine groups for a `JsonEncoder`. Value, text, number and safety rules run in compact and pretty
  mode and at nested places, and a missing depth limit is reported as the named failure `no depth
  limit`. `verifyAll()` skips the locale check, so run that one alone from `checks()`. Check
  names do not change once shipped.
- New `JsonableContract` in the `diwan-contracts-testing` kit. It takes a factory and the
  expected value, and runs five named checks for a `Jsonable` type.
