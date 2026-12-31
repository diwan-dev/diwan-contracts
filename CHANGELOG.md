# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

Changes since the last release are listed in [CHANGELOG_UNRELEASED.md](CHANGELOG_UNRELEASED.md).

## [0.4.0] - 2026-12-31

### Added
- New package `org.aristonis.diwan.contracts.validation`, the fourth exported package. It holds
  `ValidationRule`, `Failures`, `FieldAwareRule`, `FieldValues`,
  `UncompromisedVerifier`, `Validator`, `Factory`, `ValidatesWhenResolved`, `ValidationErrors`,
  `FieldErrors`, `ValidationError`, and the exceptions `DiwanContractsValidationException` (abstract base) and
  `DiwanContractsValidationFailedException`. A rule names itself with `ruleName()`, a lowercase
  name made of letters, digits and underscores. Errors are structured (field, input, message,
  rule) and grouped by field. `Validator` has six result calls; the sixth, `getMessageBag()`, runs
  the validation once. `DiwanContractsValidationFailedException.errors()` returns the grouped errors.
- `Factory.make(data, rules)` builds a validator. The validator never changes rule text:
  `ValidationError.message()` is the finished sentence the rule reported. The application owns the
  text its user reads and writes it from the message key and parameters.
- A failure can carry a message key and parameters: `Failures.fail(message, messageKey,
  parameters)` and `fail(attribute, message, messageKey, parameters)` are default methods, so a
  `Failures` with only the two other methods still works and drops both. Parameter values are text,
  kept in order and read-only.
- `ValidationError.messageKey()`, `parameters()` and `ruleKey()`, the rule key as written (such as
  `tags.*`) or the reported field. `DiwanContractsValidationFailedException.errors()` keeps all three.
- Any `Throwable` thrown by a rule or an after rule, an exception or an error, ends the run. Every
  later result call throws the same object; a retry needs a new validator. A `VirtualMachineError`
  passes through unstored, and every later result call throws `VALIDATION_RUN_IN_PROGRESS`.
- A list index in a rule key is `0|[1-9][0-9]*`. `01`, `+1` and non-ASCII digits name no list item. A map key is matched by `equals`, so a map key `01` is found.
- `Validator.after(ValidationRule)` adds a rule that runs once after all field rules, with the
  whole input as its value. A result call made from inside a rule throws
  `new DiwanContractsValidationRunInProgressException()`.
- The input values a field-aware rule reads come from one read-only copy of the input. `validated()` returns the keys that have a rule of their own, plus the
  parents that hold them, in the shape of the input: a map stays a map, and items kept from a
  list stay a `List` in input order. A present key whose value is null is kept with the value null, and keys come in rule order. A parent key with a rule and no ruled keys under it comes back
  whole.
- New `MessageProvider`, `MessageBag` and `DiwanContractsMessageBagException` in the `support` package.
  `MessageBag.matching` treats `*` as a wildcard only; a key equal to the pattern text gets no
  special rank.
- Five error codes in `DiwanContractsErrorCode`: `VALIDATION_FAILED` (context keys `fieldCount` and
  `errorCount`), `VALIDATION_ALREADY_RUN`, `VALIDATION_VERIFIER_UNAVAILABLE`, `MESSAGE_EMPTY`
  (raised as `DiwanContractsMessageEmptyException`) and `VALIDATION_RUN_IN_PROGRESS`. `DiwanContractsException`
  gained protected `context(...)` helpers for subclasses.
- New `MessageBagContract` in the test kit. It runs named checks for a message bag, under the
  `bag.*` names. Check names do not change once shipped.
- New `UncompromisedVerifierContract` and `VerifierSource` in the test kit. It runs named checks
  for a verifier, under the `verifier.*` names, including that a source failure becomes
  `DiwanContractsValidationVerifierUnavailableException` with no cause.
- New `ValidatorContract` in the `diwan-contracts-testing` kit. It runs 127 named checks for a
  `Factory` and the `Validator` it builds, under the `validator.<group>.<name>` names. Run them
  with `new ValidatorContract(MyFactory::new).verifyAll()`. Check names do not change once shipped.
- New `Jsonable` in the `support` package. `toJson()` returns one compact RFC 8259 value as a
  `String`. It never returns null and throws `DiwanContractsJsonEncodingException` when the object cannot be
  written. The default method `toJson(JsonEncoder)` returns `toJson()`, and an encoder calls
  `value.toJson(this)` for each nested value so the caller's encoder reaches every level. The
  text is trusted code output, placed as it is and never validated. It is not HTML-safe. A type
  that is both `Jsonable` and `Arrayable` is written from `toJson()`.
- New `JsonEncoder` in the `support` package, with `encode` and `encodePretty`. It is the
  extension point for JSON: a caller passes an encoder on each call, and there is no
  registration. An encoder is thread-safe (its only state is a per-thread depth count), works
  on a fixed value model, and fixes the meaning of the output, not its exact bytes. `JsonEncoder.DEFAULT_MAX_DEPTH` is 512 and `maxDepth()` is the limit in force, which an implementation may change from its own config key. The type order
  is fixed: `Jsonable`, `Arrayable`, `Map`, `List`, then `null`, `String`, `Boolean` and the
  numbers. An exception from a user `toJson()` or `toMap()` passes through unchanged, a `null`
  result is `JSON_UNSUPPORTED_TYPE`, and an unexpected library failure in an adapter is the shared
  `UNKNOWN` code with `causeType` set to the class name, and the library exception is kept as
  the cause.
- New `DiwanContractsJsonEncodingException` in the `support` package, the abstract base of the JSON
  errors. Each code has its own final class in `support.exception`:
  `DiwanContractsJsonUnsupportedTypeException`, `DiwanContractsJsonNotFiniteException`,
  `DiwanContractsJsonKeyNotStringException` (two constructors),
  `DiwanContractsJsonTooDeepException(limit, depth)` and `DiwanContractsJsonInvalidTextException`.
  It never carries the value that failed and never has a cause.
- Five error codes in `DiwanContractsErrorCode`, all of the `USAGE` kind: `JSON_UNSUPPORTED_TYPE`
  (context key `type`), `JSON_NOT_FINITE`, `JSON_KEY_NOT_STRING` (context key `type`),
  `JSON_TOO_DEEP` (context keys `depth` and `limit`) and `JSON_INVALID_TEXT`.
- New `JsonEncoderContract` in the `diwan-contracts-testing` kit. It runs 64 named checks in
  nine groups for a `JsonEncoder`. Value, text, number and safety rules run in compact and pretty
  mode and at nested places, and a missing depth limit is reported as the named failure `no depth
  limit`. `verifyAll()` skips the locale check, so run that one alone from `checks()`. Check
  names do not change once shipped.
- New `JsonableContract` in the `diwan-contracts-testing` kit. It takes a factory and the
  expected value, and runs five named checks for a `Jsonable` type.
- New package `org.aristonis.diwan.contracts.console`, the fifth exported package. It holds
  `ConsoleKernel`, which runs commands by name for one application, from code or from the command
  line. It has `bootstrap()`, `handle(args, output, errors)`, `call(name, args, output, errors)`,
  `commandNames()` and `terminate(args, status)`. `handle(args, output)` and
  `call(name, args, output)` are default methods that pass the same writer twice. The command gets
  both writers: its result goes to `output`, warnings and errors go to `errors`. The failure line
  of `handle` goes to `errors`, with line breaks in its message written as spaces. Both writers are flushed, never closed or stored.
  `DEFAULT_MAX_CALL_DEPTH` is the constant 16, and `maxCallDepth()` returns the limit in force, so
  read the method, not the constant. Lookup is
  exact and case-sensitive. The kernel never exits the process: the exit status belongs to the
  entry code.
- An unknown command makes `call` throw a `DiwanException` of kind `USAGE`, and makes `handle`
  return status 1 without throwing. The contract names no code for it: the implementing package
  owns the code.
- A failed `bootstrap()` is final for the kernel object: every later call throws again, and
  `handle` returns 1 again. To retry, make a new kernel. Every caller waiting for a failed
  bootstrap gets the same failure, and a call into the kernel from the thread running bootstrap
  throws a `USAGE` `DiwanException` at once instead of waiting for itself.
- Nesting depth counts the top-level `handle` or `call` as level 1, so a limit of n lets n levels
  run. Before bootstrap, `maxCallDepth()` returns the default unless the implementation read its
  key when it was built.
- On an `InterruptedException` the kernel sets the thread's interrupt flag again before it
  reports. No error text holds an argument after the command word; the wording of the
  unknown-command message belongs to the implementing package.
- A command status outside 0 to 255 is reported as 1, never clamped and never masked, so 256 is
  not 0. This holds in `handle` and in `call`.
- `terminate(args, status)` is called by the entry code, in a `finally` block, after `handle`.
  `call` is not followed by `terminate`. The kernel adds no error code.
- README: a `JSON` section for `Jsonable` and `JsonEncoder`, and a `Console` section for
  `ConsoleKernel` with the entry code pattern.
- New `KernelContract` in the `diwan-contracts-testing` kit. It runs 60 named checks in 15 groups
  for a `ConsoleKernel`, under the `kernel.<group>.<rule>` names. `verifyAll()` runs 59 of them;
  `kernel.locale.turkishLookup` sets the JVM default locale, so it runs only from `checks()`. Run
  them with a factory that builds the kernel from a `KernelFixture` and call `verifyAll()`. A
  kernel that does nothing fails every group. Check names do not change once shipped. Register only
  the commands and aliases of the fixture, and turn off the commands your kernel brings itself, such
  as `list` and `help`: the kit expects `commandNames()` to hold exactly the registered names.
- New `KernelFixture` in the kit. It describes the application under test: its commands, aliases,
  default command, bootstrap step and end step.
- New `KitCommand` in the kit. A fixture registers it as a command, and its `run(List<String>,
  PrintWriter, PrintWriter)` method returns the status and may throw `Exception`.
- New `ConfigFile` in the `config` package, the definition of one package's configuration. It has
  `key()`, the top key prefix, and `values(ConfigSource)`, a nested map of the package's keys with
  their defaults. A package ships one `ConfigFile` class and reads its configuration only from
  the map it returns.
- `ConfigValues.copyTree(tree)` and `copyTree(tree, maxDepth)` copy a nested configuration map in
  one pass. The copy checks every key and value and returns an unmodifiable map that keeps the
  source key order.
  The default depth is `ConfigSource.DEFAULT_MAX_KEY_DEPTH` (32), a list counts one level, and a
  `maxDepth` outside 3 to 1024 is refused. A tree deeper than the limit fails with
  `CONFIG_KEY_TOO_DEEP`.
- New error code `CONFIG_KEY_TOO_DEEP` (kind USAGE, context `depth` and `limit`), raised as
  `DiwanContractsConfigKeyTooDeepException(int limit, int depth)`. A key or prefix with more
  segments than the limit is refused with it, on every read and write of a `ConfigSource` and
  `ConfigRepository`. A key of exactly the limit works, and a list index counts as a segment.
- New `ConfigSource.DEFAULT_MAX_KEY_DEPTH` (32) and `maxKeyDepth()`, which `ConfigRepository`
  inherits. An implementation may override `maxKeyDepth()` with a value from its own
  configuration; the value must be 3 to 1024.
- New two-argument forms `ConfigKeys.requireKey(key, maxDepth)` and
  `ConfigKeys.requirePrefix(prefix, maxDepth)`. The one-argument forms apply 32. A `maxDepth`
  outside 3 to 1024 is refused with `IllegalArgumentException`.
- New check groups `source.depth` and `repository.depth` in the `diwan-contracts-testing` kit.
  They read `maxKeyDepth()`.
- New `ConfigFileContract` in the `diwan-contracts-testing` kit. It runs named checks for a
  `ConfigFile`: `configFile.key.oneSegment`, `configFile.values.neverNull`,
  `configFile.values.passesCopyTree` and `configFile.values.sameOnTwoCalls`. Check names do not
  change once shipped.
- New `ConfigSource.snapshot(String prefix)`, which returns a read-only `ConfigSource` for one
  branch of a source. Its keys are relative to the prefix, and its values are fixed at the call,
  so a later write to the parent is not seen. An error names the full key in the parent source,
  not the relative key.
- New `ConfigSource.prefix()`, the prefix a source was read at. It is empty for a whole source.
- New `ConfigKeys.join(prefix, key)` and `ConfigKeys.joinPrefix(prefix, child)`, which build the
  full key of a read from a snapshot.
- New check groups `source.snapshot` (13 checks) and `repository.snapshot` (2 checks) in the
  `diwan-contracts-testing` kit, and the row `source.shape.snapshotKeepsParentValue` in the
  source shape group. These checks are new: an implementation that passed the 0.3 kit can fail
  them, so run the kit again after adding `snapshot`.
- New `TypeRule<T>`, a `ValidationRule` whose `cast(attribute, value, fail)` turns the input into
  the type the other rules of its list check. A cast failed when the rule called `fail`; a null
  return without `fail` is a valid null cast.
- New error code `VALIDATION_TYPE_RULE_DUPLICATE` (kind `USAGE`) and its exception
  `DiwanContractsValidationTypeRuleDuplicateException`: `Factory.make` and `Validator.sometimes`
  throw it when one rule list holds two type rules.
- New kit group `validator.type` (10 checks) in `ValidatorContract`: `runsFirst`,
  `failedCastSkipsListRules`, `otherRulesGetCastValue`, `validatedHoldsCastValue`, `inputUnchanged`,
  `nullCastKept`, `duplicateRejectedAtMake`, `duplicateRejectedAtSometimes`,
  `missingFieldStaysAbsent` and `lastListCastWins`.
- `Validator` runs path by path: a list, a wildcard list included, finishes one path, its cast and
  then its rules, before the next. In each list a `TypeRule` runs first at a path, whatever its
  place, the other rules get the cast value, and a failed cast is recorded under the type rule's
  `ruleName()` and skips the other rules of that list at that path. Implicit rules that are not type
  rules run first, with the input value, from every list that reaches the path; a failing implicit
  rule skips the rest of the path.
- `Validator.validate()` and `validated()` return the cast value for a path whose rule list has a
  type rule, and the input value for any other path. The input map is never changed.
- New `ValidationRule.allowsNull()`: when it returns true and the value at its path is present and
  null, only the implicit rules of that path are called.
- New `ValidationRule.stopsOnFailure()`: when it returns true, the first failure at its path skips
  the remaining rules of that path in every list.
- New `ValidationRule.validateMissing(attribute, fail)`: the validator calls it instead of
  `validate` for a missing field on an implicit rule. The default calls `validate` with a null
  value, so existing rules do not change. A rule that wraps another rule should forward it.
- New `ValidatorContract` checks `validator.input.missingCallsValidateMissing` and
  `validator.input.missingRuleGetsViews`: a missing field goes to `validateMissing`, and a
  field-aware rule gets its view there.
- New `Validator.stopOnFirstFailure()`: once a list has finished a path and a failure is recorded, no
  further path, list or after rule runs. It is off by default.
- New kit groups in `ValidatorContract`: `validator.allowsNull`, `validator.stopsOnFailure`,
  `validator.implicit`, `validator.stopOnFirstFailure` and `validator.casts`, and the check
  `validator.wildcard.pathByPath`.
- New `FieldAwareRule` and `FieldValues`: a rule gets a view of the fields with each call, so it
  stores nothing and one object may serve many validators. `has` and `get` read input values,
  `hasCast` and `getCast` read cast values (each list casts a path at most once per run), `ruleKey`
  gives the rule's own key, and a `*` in a path reads the same item.
- `FieldAwareRule.validate(attribute, value, fail)` and `validateMissing(attribute, fail)`, the calls
  without the view, throw `UnsupportedOperationException`, so an unrun check is never a pass.
- A `Validator` implementation must call a `FieldAwareRule` that is not a `TypeRule` through
  `validate(attribute, value, fields, fail)` and `validateMissing(attribute, fields, fail)`, `after`
  rules included, with a view whose stars follow the key of the list that holds the rule.
- New error code `VALIDATION_RULE_MISPLACED` (kind `USAGE`, context key `rule`) and its exception
  `DiwanContractsValidationRuleMisplacedException`. A field view throws it for a path with more stars
  than the rule key, and `Factory.make`, `Validator.sometimes` and `Validator.after` may throw it
  when the implementation knows that a rule cannot work there.
- New kit group `validator.fields` (12 checks) in `ValidatorContract` for field-aware rules:
  `callsCarryTheView`, `presentNullToldFromMissing`, `inputValuesNotCast`,
  `starReadsTheSameItem`, `starKeepsADottedKey`, `starFollowsTheHoldingList`,
  `listAndMapNamedByText`, `mistakenPathThrows`, `afterRuleReadsPlainNames`,
  `valuesAreReadOnly`, `typeRuleStillCast` and `ruleKeyNamesTheHoldingList`.

### Changed
- BREAKING: `ConfigSource` (released in 0.3.0) gains the abstract method `snapshot(String prefix)`.
  Every `ConfigSource` and `ConfigRepository` implementation must add it.
- BREAKING: `ConfigKeys.requireKey(String)` and `ConfigKeys.requirePrefix(String)`, released in
  0.3.0, now refuse a key or prefix of more than 32 segments with `CONFIG_KEY_TOO_DEEP`. Pass
  `maxKeyDepth()` with the two-argument forms to use another limit.
- BREAKING: `ConfigException` is now `DiwanContractsConfigException`, in the same package, and it is
  abstract. A `catch` of it still covers all its codes.
- BREAKING: the static factories of `ConfigException` are removed. Each error code has its own public
  final class in its package's `exception` subpackage, named `DiwanContracts` + the code in
  PascalCase + `Exception`, for example `DiwanContractsConfigKeyMalformedException`. A throw site
  writes `new <Class>(...)`. Codes, messages and context keys are unchanged.
- BREAKING: an exception serialized under the old class name `ConfigException` does not deserialize
  into the new class.
- BREAKING: `ConfigRepository.set` on a key that has child keys now replaces the whole branch,
  a list branch too. It used to fail with `CONFIG_SET_CONFLICT`.
- BREAKING: `ConfigRepository.set` below a stored `List` writes by index. An index from 0 to the
  list size replaces an item, and the list size appends one. A larger, negative or malformed index
  fails with `CONFIG_SET_CONFLICT`. A `null`, `List` or `Map` value fails with
  `CONFIG_UNSUPPORTED_VALUE`.
- BREAKING: keys written as indexes 0 to n-1, in write order, make a `List` in `toMap()`.
- BREAKING: `ConfigRepository.toMap()` keeps the write order of every map. It no longer sorts keys.
  The order of an unordered input map, such as a `HashMap`, is not defined.
- BREAKING: a key below a list index (`redis.0.host`, `s.0.a`) is refused with
  `CONFIG_UNSUPPORTED_VALUE` by `set`, `setAll`, `prepend` and `push`. Before, `setAll(redis.0.host)`
  stored a map with the key `0`. Use a name like `redis.primary.host`.
- BREAKING: `ConfigRepository.setAll` is the same as calling `set` for each entry in the map's
  order, all or nothing: `setAll(w.0, w.2)` now fails with `CONFIG_SET_CONFLICT`, and
  `setAll(w.1, w.0)` makes a map. It is no cheaper way to build a list; use `set(key, List)` to
  store a whole list. An index write copies the list, so its cost grows with the list length.
- BREAKING: `prepend` and `push` accept a map whose keys are exactly 0 to n-1, in any order, as a
  list, and store the result as a `List`.
- BREAKING: in the repository kit, `setOnKeyWithChildrenConflicts` is replaced by
  `setOnKeyWithChildrenReplacesBranch`, `setBelowStoredListConflicts` by
  `setBelowStoredListWritesByIndex` and `toMapIsSorted` by `toMapKeepsWriteOrder`;
  `branchReadsLikeList` now expects a `List` in `toMap()`. New repository kit checks:
  `keyBelowListIndexRefused`, `setAllWritesInOrder`, `createdNodeShapeFollowsWriteOrder`,
  `keysStaySorted`, `outOfOrderIndexMapBecomesList` and `nonIndexMapNotAList`.
- BREAKING: the test kit classes move from the one package `org.aristonis.diwan.contracts.testing`
  into one package per group, mirroring `src/main`. Only `ContractCheck` stays. Check names, check
  bodies and check order do not change. The new package is also the new import:
  `ConfigSourceContract`, `ConfigRepositoryContract` and `ConfigFileContract` are now in
  `org.aristonis.diwan.contracts.testing.config`; `KernelContract`, `KernelFixture` and `KitCommand`
  in `org.aristonis.diwan.contracts.testing.console`; `ErrorCodePin` in
  `org.aristonis.diwan.contracts.testing.error`; `MessageBagContract`, `JsonEncoderContract` and
  `JsonableContract` in `org.aristonis.diwan.contracts.testing.support`; `ValidatorContract`,
  `UncompromisedVerifierContract` and `VerifierSource` in
  `org.aristonis.diwan.contracts.testing.validation`. The module exports these six packages. The
  check classes and helpers are package-private or in the unexported `internal` package.
- New public constructor `ContractCheck(String name, Runnable body)` and public static
  `ContractCheck.verifyAll(List<ContractCheck>, String label)` in the `diwan-contracts-testing` kit,
  for kit code that builds its own checks. A test class of a client uses the kit's `checks()` and
  `verifyAll()` methods instead.
- The kits' shared helpers (`Verify` and the like) now sit in the unexported package
  `org.aristonis.diwan.contracts.testing.internal`. They are not API.
- `ConfigSource.get` Javadoc now agrees with `keys()`: a key that has only child keys has no text
  of its own, and `keys` still lists those children.
- `ConfigFile` Javadoc: a value that only one connection or store needs may stay text in the map; a
  typed getter converts it when it is used.
- `ConfigRepository` Javadoc: in a nested tree a repository is built from, a null leaf and an empty
  map mean not set, and an empty list is a stored empty list.
- The AI skill `diwan-contracts-usage` is split into a short `SKILL.md` and one file per topic in
  `references/`. Copy the whole skill folder when you update it.
- `Validator` Javadoc: when a parent and keys under it both have rules, the cast of a type rule on a
  map or list parent is not in the result.

## [0.3.0] - 2026-12-12

### Added
- Package `org.aristonis.diwan.contracts.config`, the third exported package of the module.
- `ConfigSource`: a read-only view of configuration. It reads text, lists child keys, and offers
  `require`, a generic typed read, and the named reads `getString`, `getInt`, `getLong`,
  `getDouble`, `getBoolean`, `getEnum`, `getDuration` and `getStringList`.
- `ConfigRepository`: a mutable configuration store with `has`, `set`, `setAll`, `prepend`, `push`
  and `toMap`.
- `ConfigKeys`: the shared key rules every configuration implementation calls. It checks key and
  prefix syntax (dot-separated, no empty segment), splits a key into segments, and finds the size
  of an indexed list.
- `ConfigValues`: the public value helper every repository calls. It offers `copyForSet`,
  `checkElement` and `nativeText`.
- `ConfigException`: the error for a configuration that cannot be read or used as asked.
- `DiwanContractsErrorCode`, the error-code enum of the module with ten codes in the namespace
  `diwan.contracts`, among them `CONFIG_ENUM_UNAVAILABLE` for an enum whose constants are not
  available (for example when R8 removes them), and `DiwanContractsException`, the root of the
  errors the module throws on purpose.
- The separate artifact `org.aristonis:diwan-contracts-testing` (package
  `org.aristonis.diwan.contracts.testing`). It depends only on diwan-contracts and does not use
  JUnit, so a test suite can run its checks with any test framework.
- `ConfigSourceContract`, `ConfigRepositoryContract` and `ContractCheck` in the test kit: named
  checks for a config source or repository. Check names never change once shipped, except the
  `source.grammar.*` checks (`intForms`, `longForms`, `doubleForms`, `booleanForms`,
  `durationForms`, `storedDecimalIsNotInteger`), which hold rejections a later release may accept
  and can be filtered by the `source.grammar.` prefix. A failure keeps only the class name and
  stack trace of an implementation exception, never its message.
- `ErrorCodePin` in the test kit checks a package's error-code enums against its pin file with the
  named checks `pin.file.present`, `pin.file.notEmpty`, `pin.file.wellFormed`,
  `pin.file.noDuplicateCodes`, `pin.enum.noUnpinnedCode`, `pin.enum.noRemovedCode`,
  `pin.enum.kind`, `pin.enum.contextKeys` and, after `withColumn`, `pin.enum.extraColumns`.
- Gradle task `shippedCodes`, part of `check`, which compares the shipped-codes pin with the last
  release tag. Gradle task `shippedCodesRelease` is the strict form, for the release step.

### Changed
- The rule for a shipped error code is reworded: it changes or is removed only on purpose, as a
  BREAKING change, and a removed code is never reused.

### Notes
- A stored `null` reads as empty.
- The dot is the only key separator.
- The accepted value forms may grow in later releases, but they never shrink.

## [0.2.0] - 2026-12-09

### Added
- Package `org.aristonis.diwan.contracts.error`: the shared error-code base that every Diwan
  package uses for its errors.
- `ErrorCode`: a stable error code. Its `code()` has the form `<namespace>.<NAME>`. Each code has
  a kind and the context keys that every exception with that code carries.
- `ErrorKind`: the kind of an error, which tells the caller what to do. The kinds are `USAGE`,
  `CONFIG`, `DATA`, `TRANSIENT`, `ENVIRONMENT` and `INTERNAL`.
- `DiwanException`: the abstract base of every Diwan package error. It holds the error code and
  checked context, and it offers `rootCause()` and `originalMessage()` for debugging.
- `DiwanCoreErrorCode.UNKNOWN`: the code for a failure that a package has no code for. The cause
  is always kept.
- A `codeSize` Gradle task that lists main Java files over 500 code lines.

## [0.1.0] - 2026-12-08

### Added
- `Arrayable<K, V>` in package `org.aristonis.diwan.contracts.support`: an object that turns itself
  into a `Map<K, V>` through `toMap()`. It never returns `null`, keys are never `null`, and nested
  `Arrayable` values are returned as they are.
- `ai/` folder: an `AGENTS.md` rules file and skills for coding agents.
- JPMS module `org.aristonis.diwan.contracts` with zero runtime dependencies, built for Java 17.
