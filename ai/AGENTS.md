# Diwan Contracts rules

Diwan Contracts (`org.aristonis:diwan-contracts`) is a set of shared Java interfaces and error
types that the Diwan libraries implement and accept. It has no runtime dependency. It runs on
Java 17 or later and on Android 9 (API 28) or later. It holds `Arrayable<K, V>`, the error
package (`DiwanException`, `ErrorKind`, the error codes) and the config package (`ConfigSource`,
`ConfigRepository`, `ConfigKeys`, `DiwanContractsConfigException`) with a test kit for config sources. It also
holds the validation package (`ValidationRule`, `TypeRule`, `Failures`, `Validator`, `Factory`,
`ValidationErrors`, `DiwanContractsValidationException`, `ValidatesWhenResolved`, `FieldAwareRule`,
`FieldValues`, `UncompromisedVerifier`) and the support types `MessageBag` and
`MessageProvider`, with test kits for message bags (`MessageBagContract`), for verifiers
(`UncompromisedVerifierContract`) and for validators (`ValidatorContract`). It also holds the JSON
types `Jsonable` and `JsonEncoder` and the exception `DiwanContractsJsonEncodingException` (all in the `support`
package), with the test kits `JsonEncoderContract` and `JsonableContract`. It also holds the
console package (`ConsoleKernel`), with the test kit `KernelContract`.

## Entry point

`org.aristonis.diwan.contracts.support.Arrayable<K, V>` has one method, `Map<K, V> toMap()`. A
class implements it to give its data as keys and values. Code that accepts an `Arrayable` calls
`toMap()` and converts nested values itself. On the module path, add
`requires org.aristonis.diwan.contracts;` to `module-info.java`.

## Error entry point

`org.aristonis.diwan.contracts.error.DiwanException` is the abstract base of every Diwan package
error. Catch it to handle any Diwan error. Read `errorCode().code()` for the stable code,
`errorCode().kind()` for the `ErrorKind`, and `context()` for the read-only values that describe
the error. To pin a package's shipped error codes, add `org.aristonis:diwan-contracts-testing` as a test
dependency (package `org.aristonis.diwan.contracts.testing.error`) and run `new ErrorCodePin(() -> MyCodesPinTest.class.getResourceAsStream("shipped-codes.txt"),
"shipped-codes.txt", MyErrorCode.class).verifyAll()`; the supplier opens the pin from the test's own
class and must return a new stream on every call.

## Config entry point

`org.aristonis.diwan.contracts.config.ConfigSource` is a read-only source of values addressed by
dot-separated keys such as `database.connections.main.host`. An implementer writes `get(String)`
(the stored text, or empty), `keys(String)` (the child names one level below a prefix, in
natural string order) and `snapshot(String)`; every other method is a default built on `get`, `keys` and
`prefix()`.
`snapshot(prefix)` returns a read-only source over one branch: its keys are relative to the prefix, every
read acts like the read of the full key on the parent, an error names the full key, `prefix()` is the full
path of the branch, `maxKeyDepth()` is the parent's and a key counts prefix plus key. The empty prefix gives
the whole source; a missing, value-only or stored-null prefix gives an empty source; the value of the prefix
stays on the parent; the values are fixed at the call, so take the snapshot where the values are used. A
repository snapshot reads one root. Build full keys with `ConfigKeys.join(prefix(), key)` and
`ConfigKeys.joinPrefix(prefix(), child)`. A source built from flat keys keeps both a key's value and its child
keys (`a` and `a.b`); a repository refuses that shape. Typed reads are
`getString`, `getInt`, `getLong`, `getDouble`, `getBoolean`, `getEnum`, `getDuration` and
`getStringList`, plus `require` for a text that must exist. `ConfigRepository` is a source that
can also change at run time (`set`, `setAll`, `prepend`, `push`, `has`, `toMap()`).
`ConfigKeys` holds the key and prefix checks. A list reads as indexed children
(`key.0`, `key.1`, ...); a repository stores a list as a `List`, and `toMap()` keeps write order. To test your own source, add the artifact `org.aristonis:diwan-contracts-testing` (package
`org.aristonis.diwan.contracts.testing.config`) as a test dependency and run
`new ConfigSourceContract(MySource::new).verifyAll()`. For a repository run
`new ConfigRepositoryContract(MyRepository::new).verifyAll()` (the repository kit takes a
supplier of an empty repository). The snapshot checks are named `source.snapshot.*`,
`source.shape.snapshotKeepsParentValue` and `repository.snapshot.*`. A repository calls `ConfigValues.copyForSet` or
`ConfigValues.checkElement` before its lock, and `ConfigValues.nativeText` for the text view.

A package that reads config ships one public, non-final `<Package>ConfigFile` class that implements
`ConfigFile`, in the `config` folder of its package root. `key()` returns the package prefix, one
plain name such as `database`. `values(ConfigSource env)` builds one nested map of every key with
its literal default, for example `env.getInt("DB_PORT").orElse(5432)`; no value comes from a
constant, a limit included. A key with no default is left out. Env names are lookups only, and a
correct `ConfigFile` never calls `env.require()`. The consuming package checks `key()` against its
prefix and runs `ConfigValues.copyTree(file.values(env))` once, never reading `env` directly.
`copyTree` allows depth `ConfigSource.DEFAULT_MAX_KEY_DEPTH` (32), read through `maxKeyDepth()`; a list
counts one level, and a tree deeper than the limit fails with `CONFIG_KEY_TOO_DEEP`. `copyTree(tree, maxDepth)`
sets another depth, and a depth outside 3 to 1024 is refused. Apps override a config class by copying it. Test it with
`new ConfigFileContract(MyConfigFile::new).verifyAll()` (artifact `diwan-contracts-testing`, package `org.aristonis.diwan.contracts.testing.config`), or in
Kotlin `ConfigFileContract(::MyConfigFile).verifyAll()`.

## Validation entry point

`org.aristonis.diwan.contracts.validation.ValidationRule` is one check on one attribute. Implement
`validate(String attribute, Object value, Failures fail)` and `ruleName()`; `implicit()` is
`false` unless you override it. `ruleName()` returns the same text every time and matches
`[a-z][a-z0-9_]*` (no dot, no colon). A missing attribute reaches only implicit rules. For it the
validator calls `validateMissing(String attribute, Failures fail)` on an implicit rule instead of
`validate`; the default calls `validate` with a `null` value. Override it
when a missing field must differ from a present `null`. An implicit type rule still gets `cast` with
`null`, and an `after` rule never gets `validateMissing`. A present `null`
goes to `validate` as `null`, unless a rule of the path accepts it with `allowsNull()`. Report a problem only through the `fail` methods: `fail(message)` for the rule's own
attribute, `fail(attribute, message)` for another one, and the same two ending in `messageKey, parameters`. A wrong-typed value is a rule
failure, not an exception. The message is a finished sentence that may name the field and never contains the
input. The validator never changes rule text. The application owns the text its user reads: it builds it from the
`messageKey()` and `parameters()` of each error, with `message()` as the fallback, and fills placeholders in one literal
pass, never with `MessageFormat` or chained `replace`. The two `fail` methods without them give no key. Parameters are
the rule's settings, never the validated value. A wrapper that hands a rule its own `Failures` passes the two keyed
methods on, or the key and the parameters are lost.
Any exception or `Error` from a rule ends the run: the first result call rethrows it as it is, every later
result call throws the same one without running anything, and a retry needs a new validator. A `VirtualMachineError`
(`StackOverflowError`, `OutOfMemoryError`) passes through unstored: do not use the validator after one; every later result call throws `VALIDATION_RUN_IN_PROGRESS`. Besides `implicit()`, a rule may
override `allowsNull()` and `stopsOnFailure()` (both `false` by default, the same value on every call).
When a rule of a path allows null and the input there is present and `null`, only the implicit rules of
the path are called. When a rule of a path stops on failure, the first failure there skips the rest of the
path. Both cover every rule list that reaches the path, lists added by `sometimes` included, whatever the
place of the declaring rule, and neither is read on an `after` rule. Accept null and stop early with these
declarations, never with a wrapper. A rule that wraps another rule forwards `implicit()`, `allowsNull()`,
`stopsOnFailure()` and `validateMissing`; a wrapper that drops the last one lets a wrapped rule that
only requires the field to be present accept a missing field. A wrapper of a field-aware rule
implements `FieldAwareRule` too and passes the view on in both calls.

A validator runs path by path: a list finishes one path, its cast and then its rules, before the next.
When a path is first reached, the implicit rules that are not type rules, from every list that reaches
it, run first with the input value; one that fails ends the path for every list. A failed implicit type
rule does the same. Otherwise a failure skips nothing, except a failed cast (the other rules of that list
at that path) and the two cases below. `stopOnFirstFailure()` on the validator ends the run at its first
failure: the list in progress finishes its current path, then no path, list or `after` rule runs. A result call made from inside a rule throws
`DiwanContractsValidationRunInProgressException` (`VALIDATION_RUN_IN_PROGRESS`).

A `TypeRule<T>` turns the input into the type the other rules check. Implement
`T cast(String attribute, Object value, Failures fail)`: call `fail` and return anything to fail the
cast; return `null` without calling `fail` for a valid null. A rule list holds one type rule; a
validator runs it before the other rules that are not implicit, skips that list's other rules at a path whose cast failed (the failure
carries the type rule's `ruleName()`), gives the other rules that are not implicit the cast value, and returns cast values
from `validate()` and `validated()`. A validator rejects two type rules in a list at `make` and
`sometimes` with `new DiwanContractsValidationTypeRuleDuplicateException()`
(`VALIDATION_TYPE_RULE_DUPLICATE`). The input and the after-rule data stay
unchanged; `ValidatorContract` checks this under `validator.type`.
A rule that wraps a type rule, for example to change its message, must itself implement `TypeRule`, return the wrapped cast and forward the three declarations. A type rule that is not implicit is not called for a present `null` that a rule allows, and the result keeps `null`; an implicit type rule is still called. A field missing from the input stays out of `validate()` and `validated()`, even when an implicit type rule was called for it. When two rule lists with type rules reach one path, `validated()` holds the cast of the last list in run order.

A rule that reads other input fields implements `FieldAwareRule`:
`validate(attribute, value, fields, fail)`, plus `validateMissing(attribute, fields, fail)` when a
missing field differs from a present `null`. The `FieldValues` view reads dotted paths from the top.
`has` and `get` read the input and never cast. `hasCast` and `getCast` read the value as the type rule
of the path casts it, and may cast and throw. `get(ruleKey())` is the rule's own input value,
`get(ruleKey() + "_confirmation")` a sibling, and a `*` is the same item. `ruleKey()` is the key of
the list that holds the rule, empty in an `after` rule. The rule holds no state, so one instance may
be shared. A wrapper passes the view on, and a `TypeRule` never gets it. A rule cannot tell whether its `value` was cast, so a
comparing rule reads both sides the same way: `getCast(ruleKey())` with `getCast(other)`, or `get` with
`get`. Never build a path from an input value or key. An empty path or segment
throws `IllegalArgumentException`; more stars than the rule key has (any star in an `after` rule)
throws `DiwanContractsValidationRuleMisplacedException` (`VALIDATION_RULE_MISPLACED`). The two calls
without the view throw `UnsupportedOperationException`.

Build a validator with `Factory.make(data, rules)`. A rule key can hold `*` as a whole path
segment: it matches each existing list item or map value, and the rule gets the concrete path
(`tags.1`). With no items, nothing runs. A list index in a path is `0` or a number with no leading
zero and no sign (`0|[1-9][0-9]*`). This applies to a list segment only; a map key is matched by `equals`.

The first call of `fails()`, `errors()`, `failed()`, `validated()`, `validate()` or
`getMessageBag()` runs the rules once. Later calls return the same result. Add `sometimes` and `after`
rules and call `stopOnFirstFailure()` before the first of them; later they throw
`VALIDATION_ALREADY_RUN`. An implementation may refuse a rule that it knows cannot work:
`make`, `sometimes` and `after` then throw
`DiwanContractsValidationRuleMisplacedException` (`VALIDATION_RULE_MISPLACED`).
`after(ValidationRule)`
registers a rule that runs once after all field rules; it is called with attribute `""` and the
read-only input map as its value, reports with `fail.fail(attribute, message)` (`fail(message)`
records under `""`), its errors carry its `ruleName()`, and it may also implement `FieldAwareRule`.
`validated()` keeps the input shape: it returns the present input keys that have a rule of their
own, plus the parents that hold them, and a list stays a `List`. A parent key ruled alone comes back whole, because its value is what its rule
checked; when a parent and keys under it both have rules, only the ruled keys under it come back. The cast of a type rule on that map or list parent is not in the result; a ruled key under it still holds its own cast. A present key whose value is null is kept with the value null. The keys come in rule order.
`errors()` returns
`ValidationErrors` grouped by field in insertion order; `FieldErrors.rule(name)` looks up by
`ruleName()`. Each `ValidationError` gives `field()`, `input()` (the raw value, `null` when
missing), `message()`, `rule()`, `messageKey()` (`Optional<String>`), `parameters()` (`Map<String, String>`,
read-only, in the rule's order) and `ruleKey()` (the rule key as written: `tags.*` when `tags.1` failed). `failed()` is a
`Map<String, List<ValidationRule>>`.

`validate()` throws `DiwanContractsValidationFailedException` on failure (code `VALIDATION_FAILED`,
kind `DATA`, context `fieldCount` and `errorCount`). Catch that class, or the abstract base
`DiwanContractsValidationException` to cover all six validation error classes, and classify by the class
or by `errorCode()`: `DiwanContractsValidationAlreadyRunException` (`VALIDATION_ALREADY_RUN`, kind
`USAGE`), `DiwanContractsValidationRunInProgressException` (`VALIDATION_RUN_IN_PROGRESS`, kind
`USAGE`), `DiwanContractsValidationTypeRuleDuplicateException` (`VALIDATION_TYPE_RULE_DUPLICATE`, kind
`USAGE`), `DiwanContractsValidationRuleMisplacedException` (`VALIDATION_RULE_MISPLACED`, kind `USAGE`,
context `rule`: a path with more stars than the rule key, or a rule that works on a field given to
`after`) and `DiwanContractsValidationVerifierUnavailableException` (`VALIDATION_VERIFIER_UNAVAILABLE`,
kind `TRANSIENT`, no cause). Only the failed exception has `errors()`: a frozen copy, with a constant
message. `ValidatesWhenResolved.validateResolved()` returns on a pass and throws
`DiwanContractsValidationFailedException`.

`UncompromisedVerifier.verify(CharSequence value, int threshold)` returns `true` when the value
was seen at most `threshold` times. A value of length 0 returns `false` without asking. An
unreachable or failing answer is a `new DiwanContractsValidationVerifierUnavailableException()`; other `RuntimeException`s propagate; a
negative threshold is an `IllegalArgumentException`.

`MessageBag` (package `support`) holds messages by key; `matching(pattern)` treats `*` as a
wildcard and nothing else (a key equal to the pattern text has no special rank; use `get(key)` for
one exact key); `DiwanContractsMessageBagException` is the abstract base of the bag error; its one case is
`DiwanContractsMessageEmptyException` with the code `MESSAGE_EMPTY` (kind `USAGE`, context key `key`). To test your own bag, add
`org.aristonis:diwan-contracts-testing` (package `org.aristonis.diwan.contracts.testing.support`) as a test dependency and run
`new MessageBagContract(MyBag::new).verifyAll()`. The kit groups its checks by name prefix, such as
`bag.add.` and `bag.merge.`.

To test your own `Factory`, run `new ValidatorContract(MyFactory::new).verifyAll()`. It runs 127
checks, named `validator.<group>.<name>`, grouped in `ValidatorRunChecks`,
`ValidatorRegisterChecks`, `ValidatorReportChecks`, `ValidatorInputChecks`,
`ValidatorPathChecks`, `ValidatorContentChecks`, `ValidatorResultChecks`,
`ValidatorTypeChecks`, `ValidatorFieldStopChecks`, `ValidatorRunStopChecks`,
`ValidatorCastChecks`, `ValidatorCastPathChecks` and `ValidatorFieldChecks`.

To test your own `UncompromisedVerifier`, run
`new UncompromisedVerifierContract(source -> new MyVerifier(source)).verifyAll()`. The kit passes
each check a `VerifierSource` (`timesSeen(CharSequence)`) that your verifier must ask for the
count; it also throws `VerifierSource.Unreachable` and `VerifierSource.ErrorAnswer`, and your
verifier must turn each into `new DiwanContractsValidationVerifierUnavailableException()` with no cause. Check
names are `verifier.<group>.<rule>`.

To test your own `ConsoleKernel`, run `new KernelContract(fixture -> buildKernelFrom(fixture)).verifyAll()`.
The kit runs 60 checks, named `kernel.<group>.<rule>`. `verifyAll()` runs 59 of them and leaves out `kernel.locale.turkishLookup`, which sets the JVM default locale for the whole
process; run that check on its own, from `checks()`. The factory gets a `KernelFixture` with the
kit commands, their aliases, the default command and two lifecycle steps. Each check builds its
own kernels from the factory, a new kernel on every call, and a check may call the factory more
than once. The factory must not bootstrap the kernel or run a command before it returns.
Register only the commands and aliases of the fixture, and turn off the commands your kernel brings
itself, such as `list` and `help`: the kit expects `commandNames()` to hold exactly the registered
names.
`KitCommand.run` declares `throws Exception`; adapt it for a client interface that does not
declare it by rethrowing a `RuntimeException` or an `Error` as it is and wrapping a checked
`Exception`. Wire the bootstrap step as `fixture::bootstrapStep`, never `fixture.bootstrapStep()`.

Field paths and bag keys are not sanitized. The `toString` of every error and result type prints
counts only, never a field name, key or value. Do not log or serialize `errors()`: `input()`
always returns the raw value, and masking sensitive input is the application's job. Encode field
paths and bag keys before logging them. `DiwanContractsValidationFailedException` keeps its errors transient (empty
after deserialization); never deserialize untrusted data into it.

## JSON entry point

`Jsonable` declares `toJson()`, which returns one compact RFC 8259 value and never `null`, and a
default `toJson(JsonEncoder)` that returns `toJson()`.

`JsonEncoder` has `encode(value)` (compact) and `encodePretty(value)` (indented). It refuses types
outside its value model and nesting deeper than `maxDepth()`
(default `JsonEncoder.DEFAULT_MAX_DEPTH`, 512 levels).

`DiwanContractsJsonEncodingException` subclasses carry the code of each refusal: `JSON_UNSUPPORTED_TYPE`,
`JSON_NOT_FINITE`, `JSON_KEY_NOT_STRING`, `JSON_TOO_DEEP` or `JSON_INVALID_TEXT`. Its message never
holds a value.

The kits `JsonEncoderContract` and `JsonableContract` test your own implementations.

## Console entry point

`org.aristonis.diwan.contracts.console.ConsoleKernel` runs commands by name for one application:
`handle(arguments, output, errors)` for the command line (the first token is the name) and
`call(name, arguments, output, errors)` from code. A kernel implements these two. The forms with
one writer are default methods that pass it as both; an override keeps that result. The command gets
both writers: its result goes to `output`, warnings and errors go to `errors`, and so does the
failure line of `handle`. Flush both, close and store neither. Lookup is exact and
case-sensitive. An unknown
command makes `call` throw a `DiwanException` of kind `USAGE` and makes `handle` return status 1;
its code and message belong to the implementing package, and no error text holds an argument
after the command word. On `InterruptedException` the kernel sets the thread's interrupt flag again before it
reports. The entry code calls `handle`, then calls `terminate(arguments, status)` in a `finally`
block; then it exits with the status, or, after an `Error`, lets it go on after `terminate`. Start
the status at 1 so an `Error` still gives `terminate` a status. `call` is not followed by
`terminate`. The nested-call limit is read through `maxCallDepth()`, never the constant
`DEFAULT_MAX_CALL_DEPTH`.

## Rules

Always:

- Exit the process from the entry code, never from the kernel: the kernel returns a status, and the
  entry code exits with it after `terminate`.
- Return a non-null map from `toMap()`. An object with no data returns an empty map.
- Keep every key non-null. Values may be `null`.
- Document whether the returned map is a fresh copy or a read-only view of the object's state.
- Return a nested `Arrayable` value as it is. The caller converts it.
- Build the map with a `LinkedHashMap` (wrapped read-only if needed) when a value can be `null`.
  `Map.of` and `Map.copyOf` reject `null` values.
- Catch `DiwanException` for a Diwan error, not `RuntimeException`.
- Call `ConfigKeys.requireKey(full, maxKeyDepth())` or `ConfigKeys.requirePrefix(full, maxKeyDepth())`
  first inside `get`, `keys` and `snapshot` of a `ConfigSource`, on the full key or prefix from
  `ConfigKeys.join` or `joinPrefix`, so a bad key is one error everywhere and the error names the full
  key. The one-argument forms apply 32 segments.
- Take `snapshot(prefix)` where its values are used; it never shows a later change.
- Give a snapshot the full path of its branch as `prefix()`, and an empty source for a missing,
  value-only or stored-null prefix.
- Read config through the named getters. From Kotlin call `getInt`, never
  `get(key, Int::class.java)`.
- Override `getStringList` in a source that can change, also one that wraps a repository, so one
  call reads one consistent state.
- Keep the `values()` method of every enum you read with `getEnum` when R8 shrinks the app. Without
  it `getEnum` fails with `CONFIG_ENUM_UNAVAILABLE`.
- Classify a config failure by `errorCode()` and `kind()`, never by its message.
- Read an exact decimal (money, rates) with `getString` and convert it yourself. `getDouble` is
  approximate.
- Treat a stored `null` as empty, the same as a missing key.
- Run `ConfigSourceContract.verifyAll()` against every `ConfigSource` you write, `ConfigRepositoryContract.verifyAll()` against every `ConfigRepository`, and `ConfigFileContract.verifyAll()` against every `ConfigFile` you write.
- Run `MessageBagContract.verifyAll()` against every `MessageBag` you write.
- Run `ValidatorContract.verifyAll()` against every `Factory` you write.
- Forward `implicit()`, `allowsNull()`, `stopsOnFailure()` and `validateMissing` in a rule that wraps another rule.
- Read other input fields with `FieldAwareRule` and keep no state in the rule.
- Run `KernelContract.verifyAll()` against every `ConsoleKernel` you write.
- Build every `ValidationErrors` implementation immutable.
- Fail closed in an `UncompromisedVerifier`: when you cannot get an answer, throw
  `new DiwanContractsValidationVerifierUnavailableException()`, never return `true`.

Never:

- Modify a map you got from `toMap()`.
- Return `null` from `toMap()`.
- Implement `Arrayable` on a list-shaped type. A `java.util.List` is already plain list data.
- Call or expect `toArray()` or `toList()` on an `Arrayable`. The contract has only `toMap()`;
  "Array" in the name means plain data, not a Java array.
- Put row values or user data in an error's context.
- Put a configuration value in an error's message, context or cause.
- Split a list value on commas. Each indexed child is one element, so `a,b` is one element.
- Rely on a form that is rejected today staying rejected. The accepted forms of a typed read
  may grow, never shrink.
- Change or remove a shipped error code except on purpose, as a BREAKING change (minor bump while
  0.x, major from 1.0). Never reuse a removed code. Add a new code instead.
- Put the input value in a rule's failure message.
- Throw for a wrong-typed value in a rule. Report it through `fail`.
- Call `sometimes`, `after` or `stopOnFirstFailure` after the first result call. It throws `VALIDATION_ALREADY_RUN`.
- Call a result method from inside a rule. It throws `VALIDATION_RUN_IN_PROGRESS`.
- Keep a `FieldValues` after its call, or call a field-aware rule without the view.
- Rely on `errors()` of a deserialized `DiwanContractsValidationFailedException`. It is empty after deserialization.
- Put a second default for a config value in consuming-package code (no `orElse(DEFAULT)` when the package reads the copied map). The default lives in the `ConfigFile` only.
- Call `env.require()` in a `ConfigFile`; a required key fails in the consuming package's `from()`.
- Read `env` directly in a consuming package once its `ConfigFile` copy is in use.
- Return or log `originalMessage()`. It can hold row values or personal data, so use it for local
  debugging only.

## Docs

- Guides: `docs/en/contracts/` in https://github.com/diwan-dev/diwan-docs (getting started and
  `arrayable.md`).
- Source and issues: https://github.com/diwan-dev/diwan-contracts (public).
- Skills: the `skills/` folder next to this file.
