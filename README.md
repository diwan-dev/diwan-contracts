# Diwan Contracts

Diwan Contracts is a set of shared Java interfaces and error types. The Diwan libraries implement
these interfaces and accept them as input, so one library can convert or read another library's
objects without knowing their classes. It has no runtime dependency.

Version 0.1.0 has one contract, `Arrayable<K, V>`. Version 0.2.0 adds the error package
`org.aristonis.diwan.contracts.error` with four types: `DiwanException`, `ErrorCode`, `ErrorKind`
and `DiwanCoreErrorCode`.

Version 0.3.0 adds the config package `org.aristonis.diwan.contracts.config`: a read-only view of
configuration values by dot-separated keys, with typed reads, and a repository that can change at
run time. It also adds the test kit artifact `org.aristonis:diwan-contracts-testing`.

Version 0.4.0 adds the validation package `org.aristonis.diwan.contracts.validation`, which holds
the rule and error types that validation libraries share, and the support package
`org.aristonis.diwan.contracts.support` with `MessageProvider`, `MessageBag` and
`DiwanContractsMessageBagException`. The validation package also holds `TypeRule`, `ValidatesWhenResolved`,
`FieldAwareRule`, `FieldValues` and `UncompromisedVerifier`. The test kit adds `MessageBagContract` for
checking a message bag, `UncompromisedVerifierContract` for checking a verifier, and
`ValidatorContract` for checking a validator factory, and `KernelContract` for checking a
`ConsoleKernel`.

Version 0.4.0 also adds the console package `org.aristonis.diwan.contracts.console` with
`ConsoleKernel`, the JSON contracts `Jsonable` and `JsonEncoder` in the support package, and
`ConfigFile` and `ConfigSource.snapshot` in the config package. It changes some 0.3.0 config rules;
the [upgrade guide](https://github.com/diwan-dev/diwan-docs/blob/main/docs/en/contracts/project/upgrade.md)
lists each one.

## Install

Gradle (Kotlin DSL):

```kotlin
implementation("org.aristonis:diwan-contracts:0.4.0")
```

Maven:

```xml
<dependency>
  <groupId>org.aristonis</groupId>
  <artifactId>diwan-contracts</artifactId>
  <version>0.4.0</version>
</dependency>
```

## Contracts

### Arrayable

`Arrayable<K, V>` is an object that can turn itself into plain key and value data. Diwan libraries
use it to convert any Diwan object into a `Map` without knowing its class. "Array" in the name
means plain data, not a Java array: the contract has no `toArray()` or `toList()`, only `toMap()`.

```java
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.aristonis.diwan.contracts.support.Arrayable;

public final class Point implements Arrayable<String, Integer> {
    private final int x;
    private final int y;

    public Point(int x, int y) {
        this.x = x;
        this.y = y;
    }

    @Override
    public Map<String, Integer> toMap() {
        Map<String, Integer> data = new LinkedHashMap<>();
        data.put("x", x);
        data.put("y", y);
        return Collections.unmodifiableMap(data);
    }
}
```

Rules for `toMap()`:

- It never returns `null`. An empty object returns an empty map.
- Keys are never `null`. Values may be `null`.
- Callers must not modify the returned map.
- A value that is itself `Arrayable` may be returned as it is. The caller converts it.

List-shaped types do not implement `Arrayable`. A `java.util.List` is already plain list data.

### Config

The config package holds six types. `ConfigSource` reads values by key: `get`, `require`, the
typed reads such as `getInt`, `getLong`, `getDouble`, `getBoolean`, `getEnum` and `getDuration`,
and `getStringList` for indexed lists, and `snapshot(prefix)` for a fixed, relative view of one branch.
`ConfigRepository` adds `set`, `setAll`, `prepend`, `push`
and `has`, and it is an `Arrayable<String, Object>`. `ConfigFile` is a package's config
definition: its top key and one nested map of every key the package reads, with the default of
each. `ConfigKeys` checks key syntax, `ConfigValues` checks and renders the values a repository
stores, and `ConfigValues.copyTree` copies and checks a whole nested map in one call, and
`DiwanContractsConfigException` is the error type. The config package needs version 0.3.0 or later. Each error
carries a code such as `CONFIG_KEY_MISSING` and names the key and the type, never the value.
A key or prefix may have at most `maxKeyDepth()` segments (`DEFAULT_MAX_KEY_DEPTH`, 32); a deeper one
is refused with `CONFIG_KEY_TOO_DEEP`.

The test kit is the separate artifact `org.aristonis:diwan-contracts-testing`, in the package
`org.aristonis.diwan.contracts.testing` and one package per group below it. It holds, in
`testing.config`, `ConfigSourceContract`,
`ConfigRepositoryContract` (the repository kit takes a supplier of an empty repository) and
`ConfigFileContract` (the config definition kit takes a supplier of a `ConfigFile`); in
`testing.support`, `MessageBagContract`, `JsonEncoderContract` and `JsonableContract`; in
`testing.validation`, `UncompromisedVerifierContract` (with its `VerifierSource`) and
`ValidatorContract`; in `testing.console`, `KernelContract` (with its `KernelFixture` and
`KitCommand`); in `testing.error`, `ErrorCodePin`; and in `testing`, `ContractCheck`. It is not part of the main JAR. Add it to the test classpath in Gradle with:

```kotlin
testImplementation("org.aristonis:diwan-contracts-testing:0.4.0")
```

or in Maven with:

```xml
<dependency>
    <groupId>org.aristonis</groupId>
    <artifactId>diwan-contracts-testing</artifactId>
    <version>0.4.0</version>
    <scope>test</scope>
</dependency>
```

Run `new ConfigSourceContract(MySource::new).verifyAll()` against a source and
`new ConfigRepositoryContract(MyRepository::new).verifyAll()` against a repository, and
`new ConfigFileContract(MyConfigFile::new).verifyAll()` against a config definition.

A library reads a typed value from any `ConfigSource`:

```java
import java.time.Duration;
import org.aristonis.diwan.contracts.config.ConfigSource;

public final class Server {
    public static int port(ConfigSource config) {
        return config.getInt("server.port").orElse(8080);
    }

    public static Duration timeout(ConfigSource config) {
        return config.getDuration("http.timeout").orElse(Duration.ofSeconds(30));
    }
}
```

### Validation

`ValidationRule` checks one attribute. A rule names itself with `ruleName()` and checks the
value in `validate(attribute, value, fail)`. It reports a problem through the `Failures` object:
`fail(message)` marks the rule's own attribute, and `fail(attribute, message)` marks another
attribute. The forms that end in `messageKey, parameters` also give the error a key. The message is a finished sentence that the validator never changes. It may name the field and
never contains the input value. `ruleName()` returns the same text on every call and
matches `[a-z][a-z0-9_]*`: a lowercase letter first, then lowercase letters, digits and underscores,
with no dot and no colon.

A rule does not run for a missing attribute unless `implicit()` returns `true`. The default is
`false`. For a missing attribute the validator calls `validateMissing(attribute, fail)` on an implicit
rule instead of `validate`; its default calls `validate` with a `null` value, so override it when a
missing field must differ from a present `null`. An implicit type rule is still cast with
`null`, and an `after` rule never gets the call. A null value that is present is passed to `validate`
as `null`, unless a rule of the path accepts it. A value of the wrong type
is a rule failure, not an exception. A rule that throws any `Throwable`, an exception or an `Error`, ends
the run: the first result call throws that same object, every later result call throws the same
object without running anything, and a retry needs a new validator. A `VirtualMachineError`
(`StackOverflowError`, `OutOfMemoryError`) passes through unstored: do not use the validator after
one; every later result
call throws `VALIDATION_RUN_IN_PROGRESS`. A rule that returns `true` from `allowsNull()` accepts a
present `null`: only the implicit rules of its path are then called. A rule that returns `true` from
`stopsOnFailure()` skips the rest of its path after the first failure there. Both default to `false`,
and cover every rule list that reaches the path. A rule that wraps another one forwards `implicit()`,
`allowsNull()`, `stopsOnFailure()` and `validateMissing`; without the last, a wrapped rule that only
requires the field to be present accepts a missing field. A wrapper of a field-aware rule implements
`FieldAwareRule` too and passes the view on in both calls.
Implicit rules run first at a path, and one that fails ends it. Otherwise a failure skips nothing,
apart from a failed type-rule cast. A result call made from inside a rule throws
`new DiwanContractsValidationRunInProgressException()` (code `VALIDATION_RUN_IN_PROGRESS`).

```java
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.ValidationRule;

public final class NotBlankRule implements ValidationRule {
    @Override
    public String ruleName() {
        return "not_blank";
    }

    @Override
    public void validate(String attribute, Object value, Failures fail) {
        if (value == null || value.toString().trim().isEmpty()) {
            fail.fail("This value is required.");
        }
    }
}
```

A rule that only requires the field to be present overrides `validateMissing`:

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

A rule that reads other input fields implements `FieldAwareRule`: the call brings a `FieldValues`
view. `has(path)` tells a present `null` from a missing field and `get(path)` gives the input value,
without a cast. `hasCast(path)` and `getCast(path)` read the value as the type rule of the path casts
it, and may run that cast and throw. `get(ruleKey())` is the rule's own input value,
`get(ruleKey() + "_confirmation")` a sibling, and a `*` is the same item; `ruleKey()` is empty in an
`after` rule. The rule holds no state, so it may be shared. A wrapper passes the view on, a type rule
never gets it, and the calls without the view throw `UnsupportedOperationException`. A path with more
stars than the rule key throws `DiwanContractsValidationRuleMisplacedException`
(`VALIDATION_RULE_MISPLACED`).

```java
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldAwareRule;
import org.aristonis.diwan.contracts.validation.FieldValues;

public final class RequiredWhenShipped implements FieldAwareRule {
    @Override
    public String ruleName() {
        return "required_when_shipped";
    }

    @Override
    public boolean implicit() {
        return true;
    }

    // Registered on "items.*.code": the path reads the type of the same item.
    @Override
    public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
        if (value == null && "shipped".equals(fields.get("items.*.type"))) {
            fail.fail("The " + attribute + " field is required for a shipped item.");
        }
    }
}
```

`Factory.make(data, rules)` builds a validator from the input and the rules per field path, in run
order. A list index in a rule key is `0|[1-9][0-9]*`; a map key is matched by `equals`. `sometimes`,
`after` and `stopOnFirstFailure` called once the run has started throw
`new DiwanContractsValidationAlreadyRunException()`.

`Validator` runs its rules once, path by path, and returns the result from `fails()`, `errors()`, `failed()`,
`validated()` or `validate()`. `errors()` gives a `ValidationErrors` object grouped by field, and
each `ValidationError` gives the field, the raw input, the message and the rule, and also `messageKey()`,
`parameters()` and `ruleKey()` (the rule key as written, such as `tags.*` when `tags.1` failed).
The application owns the text its user reads: it builds it from the key and the parameters, and
`message()` is the fallback. A rule gives both with `fail(message, messageKey, parameters)`, or with
the attribute first.
`stopOnFirstFailure()` ends the run at its first failure: the rule list in progress finishes its
current path, then no path, list or `after` rule runs.
`after(ValidationRule)` registers a rule that runs once after all field rules. It is called with the
attribute `""` and the read-only input map as its value, reports with `fail(attribute, message)`
(`fail(message)` records under `""`), and its errors carry its `ruleName()`. `validated()` returns
an unmodifiable copy of the input in its own shape: a map stays a map, and the items kept from a
list stay a list, renumbered from 0. It holds only the present keys that have a rule of their own,
plus the parent maps or lists that hold them. A parent key with a rule and no rule under it comes
back with its whole value; when a parent and keys under it both have rules, only the ruled keys
under it come back. A present key whose value is null is kept with the value null. The keys come in rule order. A failed validation can be raised
as a `DiwanContractsValidationFailedException`, whose `errors()` returns a copy of the errors. The text of these types
never includes a field name or a value. Do not log or serialize `errors()`, because each `input()`
is the raw value; encode field paths before logging them; and never deserialize untrusted data into
a `DiwanContractsValidationFailedException`, whose errors are empty after deserialization.
`ValidatesWhenResolved.validateResolved()` returns on a pass and throws `DiwanContractsValidationFailedException` on a
failure.

Run `new ValidatorContract(MyFactory::new).verifyAll()` against a factory to check that its
validators follow these rules.

Run `new KernelContract(fixture -> kernelBuiltFrom(fixture)).verifyAll()` to check a console kernel.
The factory wires `fixture::bootstrapStep` and `fixture::endStep` into the kernel. The kit runs 60
checks, and `verifyAll()` runs 59 of them. The check `kernel.locale.turkishLookup` is left out of
`verifyAll()` because it changes the JVM default locale; it runs alone from `checks()`. Each check
builds its own kernels from the factory, a new kernel on every call, and a check may call the
factory more than once. The factory must not bootstrap the kernel or run a command before it
returns. `KitCommand.run(arguments, output, errors)` declares `throws Exception`: a client command interface that does not
declare it needs an adapter that rethrows a `RuntimeException` or an `Error` as it is and wraps a
checked `Exception`. Pass the bootstrap step as `fixture::bootstrapStep`, never as
`fixture.bootstrapStep()`.

`UncompromisedVerifier` is the interface the application implements when it checks a value
against a list of known exposed values. The contract only defines the call. The application
decides how to check, and it decides how to mask sensitive input. The `input()` method always
returns the raw value. `verify(value, threshold)` returns `true` when the value was seen at most
`threshold` times, returns `false` for an empty value without asking, and throws
`new DiwanContractsValidationVerifierUnavailableException()` when the source cannot answer, so it never passes
silently. Run `new UncompromisedVerifierContract(source -> new MyVerifier(source)).verifyAll()` to
check an implementation.

### Message bag

`MessageBag` holds messages under string keys. It has `add`, `merge`, `get`, `first`, `has`,
`matching`, `forget` and `all`. `matching(pattern)` treats `*` as a wildcard and nothing else: a key
equal to the pattern text gets no special rank, so use `get(key)` for one exact key.
`MessageProvider` is the interface for any object that gives a bag. `DiwanContractsMessageBagException` reports
misuse, such as adding an empty message, and its error code names the key. Bag keys are not
sanitized, so an application must not put untrusted text in a key.

### JSON

`Jsonable` is an object that writes itself as JSON. Its `toJson()` returns one complete,
compact JSON value (RFC 8259) and never `null`. When the data cannot be written, it throws
`DiwanContractsJsonEncodingException` and returns nothing. The text is not HTML-safe, and an implementer
escapes every string and never glues raw user text into it. The contract adds no cycle guard.

`JsonEncoder` writes a plain value as JSON. `encode(value)` gives compact text and
`encodePretty(value)` gives indented text that parses to the same value. The encoder writes
`null`, strings, booleans, numbers, a `Map` with string keys, a `List`, a `Jsonable` and an
`Arrayable`, and refuses any other type. A `Jsonable` is written first, and its text is placed
as it is. Nesting deeper than `maxDepth()` is refused; the default limit is
`JsonEncoder.DEFAULT_MAX_DEPTH` (512 levels).

`DiwanContractsJsonEncodingException` reports the refusal. Its error code is one of `JSON_UNSUPPORTED_TYPE`,
`JSON_NOT_FINITE` (NaN or infinity), `JSON_KEY_NOT_STRING`, `JSON_TOO_DEEP` and
`JSON_INVALID_TEXT` (a lone UTF-16 surrogate). The message never contains the value.

```java
public final class Invoice implements Jsonable {
    @Override
    public String toJson() {
        return "{\"number\":\"A-1\",\"total\":12}";
    }
}
```

Run `new JsonableContract(() -> new Invoice(), expected).verifyAll()` to check a `Jsonable`, and
`new JsonEncoderContract(() -> new MyEncoder()).verifyAll()` to check an encoder. Here `expected`
is the value the text parses to.

### Console

`ConsoleKernel` runs commands by name for one application, from code or from the command line.
The kernel lives as long as the application. Its members:

- `bootstrap()` prepares the application and registers the commands. It runs once per kernel, and
  the other methods run it for you. A failed bootstrap is final: make a new kernel to retry.
- `handle(arguments, output, errors)` runs the command named by the first token and returns its
  exit status, from 0 to 255. It does not throw for an `Exception`: the failure becomes status 1,
  with one line in `errors` that holds no argument after the command word. When the `Exception` is
  an `InterruptedException`, the kernel sets the interrupt flag of the thread again first.
- `call(command, arguments, output, errors)` runs a named command from code. A `DiwanException`
  passes unchanged, and any other `Exception` is wrapped as a `DiwanException`. The kernel writes
  no line for a failed call.
- `handle(arguments, output)` and `call(command, arguments, output)` are default methods that pass
  `output` as both writers. Use them when one reader takes all the text.
- `commandNames()` lists every accepted name, aliases included, in `String.compareTo` order.
- `terminate(arguments, status)` ends the unit of work that `handle` started.

Lookup is exact and case-sensitive. An unknown command makes `call` throw a `DiwanException` of
kind `USAGE`, and makes `handle` return a non-zero status. A command status outside 0 to 255 is
reported as 1. How an unknown command is coded and worded belongs to the implementing package. The
kept cause of a wrapped exception is yours to log; the kernel never writes it. Calls made from
inside a command on the same thread are nested. The top-level call is level 1, so a limit of n
lets n levels run and level n+1 throws. Work handed to another thread is a new top-level call. The
limit is `maxCallDepth()`, which returns `DEFAULT_MAX_CALL_DEPTH` (16), also before bootstrap,
unless an implementation overrides it. A call to `bootstrap`, `handle`, `call` or `commandNames`
from the thread that runs bootstrap throws a `USAGE` `DiwanException` at once (`handle` returns 1)
and never waits for itself; when bootstrap fails, every waiting caller gets the same failure.

The command gets both writers: its result goes to `output`, warnings and errors go to `errors`.
Both are flushed, also when an `Error` propagates, and neither is closed or stored.
`PrintWriter.checkError` on either one does not change the status. A null writer throws
`NullPointerException`. Both may be the same writer, and its text keeps its order; between two
different writers no order is promised. `terminate` has no writer.

The entry point calls `handle`, then `terminate` in a `finally` block, and exits with the status.
After an `Error` left `handle`, it lets the `Error` go on after `terminate`:

```java
int status = 1;
try {
    status = kernel.handle(
            List.of(args), new PrintWriter(System.out), new PrintWriter(System.err));
} finally {
    kernel.terminate(List.of(args), status);
}
System.exit(status);
```

The contract holds no queue, no `Application` type and no marker interfaces.

## Errors

Every Diwan package error extends `DiwanException`. Catch that one type to catch every Diwan
package error. The error package needs version 0.2.0 or later.

```java
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.error.ErrorKind;

try {
    // a call into a Diwan package
} catch (DiwanException e) {
    String code = e.errorCode().code();
    ErrorKind kind = e.errorCode().kind();
}
```

A package pins its shipped error codes in a `shipped-codes.txt` file and checks its enums against
it in a test with `ErrorCodePin` from `diwan-contracts-testing` (version 0.3.0 or later).

## Requirements

- Java 17 or later at run time. The JAR is plain Java 17 bytecode.
- Desktop and server applications on Java 17 or later, including Spring applications.
- Android 9 (API 28) or later.
- Kotlin code can implement and call the contracts.

## For coding agents

The [`ai/`](ai/README.md) folder has an `AGENTS.md` rules file and skills for using `Arrayable`,
catching and defining Diwan error codes, reading configuration through the config contracts, and
reporting an issue. Copy them into your project so an agent writes correct Diwan Contracts code.

## Build

Run the build with the Gradle wrapper. Gradle 9.8.2 runs on JDK 21.

```sh
./gradlew testOn17
```

## License

MIT. See [LICENSE](LICENSE).
