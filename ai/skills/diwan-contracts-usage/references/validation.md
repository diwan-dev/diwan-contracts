# Validation (ValidationRule, Validator, Factory)

Write rules, run a validator, read its errors and test your own parts with package
`org.aristonis.diwan.contracts.validation`.

## Contents

- Write a rule
- Validate and read errors
- Errors
- Pitfalls

## Write a rule

`ValidationRule` (package `org.aristonis.diwan.contracts.validation`) checks one value. Write
`ruleName()` and `validate(attribute, value, fail)`. Call `fail.fail(message)` to report a failure for
the rule's own attribute, or `fail.fail(attribute, message)` for another one. A message is used as
given: a finished sentence that may name the field and must never contain the value. The validator
never changes rule text.

The application owns the text its user reads, so give each failure a key and parameters:

```java
default void fail(String message, String messageKey, Map<String, String> parameters);
default void fail(String attribute, String message, String messageKey, Map<String, String> parameters);
```

- Parameters are the rule's settings, such as a limit, never the validated value. A key is not empty.
- `fail(message)` and `fail(attribute, message)` give no key and no parameters.
- A wrapper that hands a rule its own `Failures` passes these two methods on too, or the key and
  the parameters are lost.

`ruleName()` returns the same text on every call and matches `[a-z][a-z0-9_]*`: a lowercase letter
first, then lowercase letters, digits and underscores, no dot and no colon.

A missing attribute reaches only a rule whose `implicit()` returns `true` (the default is `false`).
For it the validator calls `validateMissing(String attribute, Failures fail)` instead of `validate`,
Its default calls `validate(attribute, null, fail)`; override it when a
missing field must differ from a present `null`. An implicit type rule still gets `cast` with
`null`, and an `after` rule never gets the call. A value that is present and `null` goes to `validate` as `null`,
unless a rule of the path allows it. A value of the wrong type is a failure of the
rule, not an exception. A rule must not throw for bad input. If a rule does throw, the run ends: the
first result call throws that exception and every later result call throws the same one without
running anything, so retry with a new validator.

Handle a throwing rule: any `Throwable` from a rule (an exception or an `Error`) ends the run and is
rethrown as it is, never counted as a pass. A `VirtualMachineError` (`StackOverflowError`,
`OutOfMemoryError`) passes through unstored: do not use the validator after one; every later result call throws `VALIDATION_RUN_IN_PROGRESS`. A failure skips
nothing by default, apart from a failed type-rule cast and a failed implicit rule. To handle a throw for one rule, wrap that rule in
another rule that catches it and then reports a failure.

Java (API 28 safe: no pattern `instanceof`):

```java
import java.util.Collections;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.ValidationRule;

public final class MinLength implements ValidationRule {
    private final int length;

    public MinLength(int length) {
        this.length = length;
    }

    @Override
    public String ruleName() {
        return "min_length";
    }

    @Override
    public void validate(String attribute, Object value, Failures fail) {
        if (!(value instanceof String) || ((String) value).length() < length) {
            fail.fail("The name is too short.", "shop.min_length",
                    Collections.singletonMap("min", String.valueOf(length)));
        }
    }
}
```

Kotlin:

```kotlin
import org.aristonis.diwan.contracts.validation.Failures
import org.aristonis.diwan.contracts.validation.ValidationRule

class MinLength(private val length: Int) : ValidationRule {

    override fun ruleName(): String = "min_length"

    override fun validate(attribute: String, value: Any?, fail: Failures) {
        if (value !is String || value.length < length) {
            fail.fail("The name is too short.", "shop.min_length", mapOf("min" to length.toString()))
        }
    }
}
```

The validator does not replace any placeholder: it keeps the text exactly as the rule gave it.

Two more declarations, both `false` by default and returning the same value on every call:

- `boolean allowsNull()`: a present `null` at the path reaches only the implicit rules. A type rule
  that is not implicit is not called and the result keeps `null`. Only a real `null` counts.
- `boolean stopsOnFailure()`: the first failure at the path, by any rule running there, skips the
  rest of the path.

Both cover every rule list that reaches the path (`sometimes` lists included), whatever the place of
the declaring rule, and are not read on an `after` rule. Use them instead of a wrapper; a wrapper
forwards `implicit()`, `allowsNull()`, `stopsOnFailure()` and `validateMissing`; without the last, a
wrapped rule that only requires the field to be present accepts a missing field. A wrapper of a
field-aware rule implements `FieldAwareRule` too and passes the view on in both calls. In Kotlin do not
wrap with `by`: it does not forward Java default methods, so `implicit()` turns `false`. The contracts ship no nullable or bail
rule, so define your own:

```java
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.ValidationRule;

public final class Nullable implements ValidationRule {
    @Override public String ruleName() { return "nullable"; }

    @Override public boolean allowsNull() { return true; }

    @Override public void validate(String attribute, Object value, Failures fail) { }
}
```

Run order: path by path. At a path, the implicit rules that are not type rules run first (every list
that reaches it, input value; one failing ends the path), then each list's type rule, then its other
rules with the cast value.

A rule that only requires the field to be present fails in `validateMissing` alone:

```java
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.ValidationRule;

public final class Present implements ValidationRule {
    @Override
    public String ruleName() {
        return "present";
    }

    @Override
    public boolean implicit() {
        return true;
    }

    @Override
    public void validate(String attribute, Object value, Failures fail) {
        // A field that is here passes, null or not.
    }

    @Override
    public void validateMissing(String attribute, Failures fail) {
        fail.fail("The " + attribute + " field must be present.");
    }
}
```

### Read other fields

A rule that needs more than its own value implements `FieldAwareRule`. It writes `ruleName()` and
`validate(String attribute, Object value, FieldValues fields, Failures fail)`, and overrides
`validateMissing(String attribute, FieldValues fields, Failures fail)` when a missing field must differ
from a present `null`; the default passes `null` to `validate`. The rule holds no state, so one
instance may serve many validators and threads. A wrapper passes the view on. A `TypeRule` never gets
it. The calls without the view throw `UnsupportedOperationException`: do not override them.

| `FieldValues` | Gives |
|---|---|
| `String ruleKey()` | the key of the rule list that holds the rule; empty in an `after` rule |
| `boolean has(String path)` | `true` when the input holds the field, a `null` value included |
| `Object get(String path)` | the input value, `null` for a null or missing field; never casts |
| `boolean hasCast(String path)` | `false` for a missing field or a failed cast; may cast and throw |
| `Object getCast(String path)` | the value as the path's type rule casts it; may cast and throw |

`value` is cast when the list has a type rule and the rule is not implicit; the rule cannot tell. To
compare, read both sides the same way: `getCast(ruleKey())` with `getCast(other)`, or `get` with `get`.
A path is written like a rule key, from the top of the input, and a `*` is the same item. Never build
a path from an input value or key. `get(ruleKey())` is the rule's own input value and
`get(ruleKey() + "_confirmation")` a sibling. Maps and lists are read-only. Use the view only during
the call. Check the type of each value you read. A null path throws `NullPointerException`, an empty
path or segment `IllegalArgumentException`, and more stars than the rule key (any star in an `after`
rule) `DiwanContractsValidationRuleMisplacedException`.

```java
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldAwareRule;
import org.aristonis.diwan.contracts.validation.FieldValues;

final class RequiredWhen implements FieldAwareRule {
    private final String other;
    private final Object expected;

    RequiredWhen(String other, Object expected) {
        this.other = other;
        this.expected = expected;
    }

    @Override public String ruleName() { return "required_when"; }

    @Override public boolean implicit() { return true; }

    @Override
    public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
        if (value == null && expected.equals(fields.get(other))) {
            fail.fail("The " + attribute + " is required.");
        }
    }
}
```

On `items.*.code`, `new RequiredWhen("items.*.type", "book")` reads the type of the same item. In
Kotlin read the view as `fields[other]`.

To compare cast values, call `getCast`. Here `end` and `start` both have your own type rule that casts
to `LocalDate`, and `new After("start")` is on `end`:

```java
import java.time.LocalDate;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldAwareRule;
import org.aristonis.diwan.contracts.validation.FieldValues;

final class After implements FieldAwareRule {
    private final String other;

    After(String other) {
        this.other = other;
    }

    @Override public String ruleName() { return "after"; }

    @Override
    public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
        Object earlier = fields.getCast(other);
        if (!(value instanceof LocalDate) || !(earlier instanceof LocalDate)
                || !((LocalDate) value).isAfter((LocalDate) earlier)) {
            fail.fail("The " + attribute + " must be a date after the " + other + " field.");
        }
    }
}
```

A `TypeRule<T>` (extends `ValidationRule`) implements `T cast(String attribute, Object value,
Failures fail)`. Call `fail` and return anything to fail the cast; return `null` without `fail` for
a valid null. Keep one per rule list. The validator runs it first, skips the list's other rules at a
failed path, gives those that are not implicit the cast value and returns cast values from `validate()` and `validated()`.
Two in one list throw `VALIDATION_TYPE_RULE_DUPLICATE` (`DiwanContractsValidationTypeRuleDuplicateException`)
at `make` or `sometimes`. A rule that wraps a type rule must implement `TypeRule`, return the wrapped cast and forward the three declarations. A field missing from the input stays out of `validated()`; the last list's cast wins on a shared path.

An after rule is an ordinary `ValidationRule` registered with `validator.after(rule)`. It runs once
after all field rules, with attribute `""` and the read-only input map as its value. It reports with
`fail.fail(attribute, message)`; `fail.fail(message)` records under `""`. Its errors carry its
`ruleName()`, and it may also implement `FieldAwareRule`.

## Validate and read errors

`Factory.make(data, rules)` builds a `Validator`. A rule key may hold `*` as a whole path segment
(`tags.*`): the rule runs for each existing list item or map value and gets the concrete path, such
as `tags.1`. Nothing runs when there are no items. A list index in a path is `0|[1-9][0-9]*`: no
sign and no leading zero. Any other segment, such as `01`, names no list item. This applies only to a
list segment; a map key is matched by `equals`, so a map key `01` is found.

An implementation may refuse a rule that it knows cannot work: `make`, `sometimes` and `after` then
throw `DiwanContractsValidationRuleMisplacedException`.

The first call of `fails()`, `errors()`, `failed()`, `validated()`, `validate()` or `getMessageBag()`
runs the rules once. Later calls return the same result. `stopOnFirstFailure()` ends the run at its
first failure: the list in progress finishes its path, then no path, list or `after` rule runs.
Calling `sometimes(...)`, `after(...)` or `stopOnFirstFailure()`
once the run has started throws `DiwanContractsValidationAlreadyRunException` (code `VALIDATION_ALREADY_RUN`). A result call made
from inside a rule (while the run is in progress) throws `new DiwanContractsValidationRunInProgressException()`,
code `VALIDATION_RUN_IN_PROGRESS`.

Java:

```java
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;

Validator validator = factory.make(
        Collections.<String, Object>singletonMap("name", "Al"),
        Collections.singletonMap(
                "name", Collections.<ValidationRule>singletonList(new MinLength(3))));

if (validator.fails()) {
    ValidationErrors errors = validator.errors();
    String message = errors.field("name").rule("min_length").get().message();
    Object input = errors.field("name").first().get().input();
}

try {
    Map<String, Object> clean = validator.validate();
} catch (DiwanContractsValidationFailedException e) {
    int count = e.errors().count();
}
```

Kotlin:

```kotlin
import org.aristonis.diwan.contracts.validation.Factory
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException

val validator = factory.make(
    mapOf("name" to "Al"),
    mapOf("name" to listOf(MinLength(3))),
)

if (validator.fails()) {
    val errors = validator.errors()
    val message: String = errors.field("name").rule("min_length").get().message()
    val input: Any? = errors.field("name").first().get().input()
}

try {
    val clean: Map<String, Any?> = validator.validate()
} catch (e: DiwanContractsValidationFailedException) {
    val count: Int = e.errors().count()
}
```

- `errors()` groups by field in insertion order. `FieldErrors.rule(name)` looks up by `ruleName()`.
- A `ValidationError` has `field()`, `input()` (the raw value, `null` when missing), `message()` and
  `rule()` (the rule object). `failed()` returns `Map<String, List<ValidationRule>>`.
- `messageKey()` is an `Optional<String>`, `parameters()` a read-only `Map<String, String>` in the
  rule's order (empty without them), and `ruleKey()` the rule key as written: `tags.*` when `tags.1`
  failed.
- `message()` is the text as the rule gave it. To show another text or language, build it from
  `messageKey()` and `parameters()`, and fall back to `message()`. Fill placeholders in one literal
  pass, never with `MessageFormat` or chained `replace`. The keys of the built-in rules of Diwan
  Validation are in `docs/en/validation/reference/message-keys.md` of
  https://github.com/diwan-dev/diwan-docs.
- `validated()` (and `validate()`) keep the input shape: they return the present input keys that have
  a rule of their own, plus the parents that hold them, and a list stays a `List`. A parent key ruled alone comes back whole, because its value is
  what its rule checked. When a parent and keys under it both have rules, only the ruled keys under
  it come back. The cast of a type rule on that map or list parent is not in the result; a ruled key
  under it still holds its own cast. A present key whose value is null is kept with the value null. The keys come in rule order.
- The validation exceptions have one class per code, with these codes: `VALIDATION_FAILED` (kind `DATA`), `VALIDATION_ALREADY_RUN`
  (kind `USAGE`), `VALIDATION_RUN_IN_PROGRESS` (kind `USAGE`), `VALIDATION_TYPE_RULE_DUPLICATE` (kind `USAGE`),
  `VALIDATION_RULE_MISPLACED` (kind `USAGE`, context `rule`, `DiwanContractsValidationRuleMisplacedException`:
  a path with more stars than the rule key, or a field rule given to `after`) and `VALIDATION_VERIFIER_UNAVAILABLE`
  (kind `TRANSIENT`). `ValidatesWhenResolved.validateResolved()` returns on a pass and throws
  `DiwanContractsValidationFailedException` on a failure. Only `DiwanContractsValidationFailedException` has `errors()`, a frozen copy that is empty after
  deserialization. Its message is constant.
- If a `sometimes()` condition throws, the exception leaves `sometimes(...)` and the validator stays
  usable. If a rule (a field rule or an after rule) throws any `Throwable`, the first result call
  rethrows it as it is, and every later result call throws the same object again without running
  anything. A `VirtualMachineError` passes through unstored; do not use the validator after one; every later result call throws `VALIDATION_RUN_IN_PROGRESS`.
- `UncompromisedVerifier.verify(value, threshold)` returns `true` when the value was seen at most
  `threshold` times. An empty value returns `false` without asking. An unreachable answer becomes
  `new DiwanContractsValidationVerifierUnavailableException()`. A negative threshold throws
  `IllegalArgumentException`. To check your own verifier, run
  `new UncompromisedVerifierContract(source -> new MyVerifier(source)).verifyAll()` from the testing
  artifact. The kit gives each check a `VerifierSource` (`timesSeen(CharSequence)`) that also throws
  `VerifierSource.Unreachable` and `VerifierSource.ErrorAnswer`; your verifier must turn each into
  `new DiwanContractsValidationVerifierUnavailableException()` with no cause. Check names are
  `verifier.<group>.<rule>`.
- `input()` always returns the raw value. Hiding sensitive input is the app's job. Do not log or
  serialize `errors()`. Field paths are not sanitized, so encode them before logging. The `toString`
  of every error and result type prints counts only.
- `DiwanContractsValidationFailedException.errors()` is transient: never deserialize untrusted data into it.

To test your own `Factory`, run `new ValidatorContract(MyFactory::new).verifyAll()` from the testing
artifact. It runs 127 checks, named `validator.<group>.<name>`. The
`validator.fields.*` group covers field-aware rules.

## Errors

The validation exceptions extend `DiwanContractsValidationException` (abstract, package
`org.aristonis.diwan.contracts.validation`); their classes are in `validation.exception`. The codes
are listed under "Validate and read errors" above, and the full table is in `SKILL.md`. An empty
failure message is `MESSAGE_EMPTY` (`DiwanContractsMessageEmptyException`).

## Pitfalls

- A `FieldAwareRule` that keeps its `FieldValues`, or is called without one: the view lives for one
  call, and the calls without it throw.
- A wrapper around a field-aware rule that is not a `FieldAwareRule` itself: its call throws.
