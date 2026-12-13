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
