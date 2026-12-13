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
`MessageBagException`. The validation package also holds `ValidatesWhenResolved`, `DataAwareRule`,
`ValidatorAwareRule` and `UncompromisedVerifier`. The test kit adds `MessageBagContract` for
checking a message bag, `UncompromisedVerifierContract` for checking a verifier, and
`ValidatorContract` for checking a validator factory.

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

The config package holds five types. `ConfigSource` reads values by key: `get`, `require`, the
typed reads such as `getInt`, `getLong`, `getDouble`, `getBoolean`, `getEnum` and `getDuration`,
and `getStringList` for indexed lists. `ConfigRepository` adds `set`, `setAll`, `prepend`, `push`
and `has`, and it is an `Arrayable<String, Object>`. `ConfigKeys` checks key syntax,
`ConfigValues` checks and renders the values a repository stores, and `ConfigException` is the
error type. The config package needs version 0.3.0 or later. Each error carries a code such as
`CONFIG_KEY_MISSING` and names the key and the type, never the value.

The test kit is the separate artifact `org.aristonis:diwan-contracts-testing`, in the package
`org.aristonis.diwan.contracts.testing`. It holds `ConfigSourceContract`,
`ConfigRepositoryContract` (the repository kit takes a supplier of an empty repository),
`MessageBagContract`, `UncompromisedVerifierContract` (with its `VerifierSource`), `ValidatorContract`,
`ContractCheck` and `ErrorCodePin`. It is not part of the main JAR. Add it to the test classpath in Gradle with:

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
`new ConfigRepositoryContract(MyRepository::new).verifyAll()` against a repository.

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
attribute. The message is a finished sentence that the validator never changes. It may name the field and
never contains the input value. `ruleName()` returns the same text on every call and
matches `[a-z][a-z0-9_]*`: a lowercase letter first, then lowercase letters, digits and underscores,
with no dot and no colon.

A rule does not run for a missing attribute unless `implicit()` returns `true`. The default is
`false`. A null value that is present is passed to the rule as `null`. A value of the wrong type
is a rule failure, not an exception. A rule that throws any `Throwable`, an exception or an `Error`, ends
the run: the first result call throws that same object, every later result call throws the same
object without running anything, and a retry needs a new validator. A `VirtualMachineError`
(`StackOverflowError`, `OutOfMemoryError`) passes through unstored: do not use the validator after
one. Every rule runs by default; a rule that stops its siblings after a failure is a rule that wraps
other rules. A result call made from inside a rule throws
`ValidationException.runInProgress()` (code `VALIDATION_RUN_IN_PROGRESS`).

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

A rule that also implements `DataAwareRule` receives the input through `setData(Map)`. The
validator builds one read-only copy of the input and passes that same view to every data-aware
rule, so the rule keeps it as given and never copies it. Such a rule holds state, so one instance
must not be shared between validators. `ValidatorAwareRule` gives a rule its `Validator` the same
way.

`Factory.make(data, rules)` builds a validator from the input and the rules per field path, in run
order. A list index in a rule key is `0|[1-9][0-9]*`; a map key is matched by `equals`. `sometimes`
and `after` called once the run has started throw `ValidationException.alreadyRun()`.

`Validator` runs its rules once and returns the result from `fails()`, `errors()`, `failed()`,
`validated()` or `validate()`. `errors()` gives a `ValidationErrors` object grouped by field, and
each `ValidationError` gives the field, the raw input, the message and the rule.
`after(ValidationRule)` registers a rule that runs once after all field rules. It is called with the
attribute `""` and the read-only input map as its value, reports with `fail(attribute, message)`
(`fail(message)` records under `""`), and its errors carry its `ruleName()`. `validated()` returns
an unmodifiable copy of the input in its own shape: a map stays a map, and the items kept from a
list stay a list, renumbered from 0. It holds only the present keys that have a rule of their own,
plus the parent maps or lists that hold them. A parent key with a rule and no rule under it comes
back with its whole value; when a parent and keys under it both have rules, only the ruled keys
under it come back. A present key whose value is null is kept with the value null. The keys come in rule order. A failed validation can be raised
as a `ValidationException`, whose `errors()` returns a copy of the errors. The text of these types
never includes a field name or a value. Do not log or serialize `errors()`, because each `input()`
is the raw value; encode field paths before logging them; and never deserialize untrusted data into
a `ValidationException`, whose errors are empty after deserialization.
`ValidatesWhenResolved.validateResolved()` returns on a pass and throws `ValidationException` on a
failure.

Run `new ValidatorContract(MyFactory::new).verifyAll()` against a factory to check that its
validators follow these rules.

`UncompromisedVerifier` is the interface the application implements when it checks a value
against a list of known exposed values. The contract only defines the call. The application
decides how to check, and it decides how to mask sensitive input. The `input()` method always
returns the raw value. `verify(value, threshold)` returns `true` when the value was seen at most
`threshold` times, returns `false` for an empty value without asking, and throws
`ValidationException.verifierUnavailable()` when the source cannot answer, so it never passes
silently. Run `new UncompromisedVerifierContract(source -> new MyVerifier(source)).verifyAll()` to
check an implementation.

### Message bag

`MessageBag` holds messages under string keys. It has `add`, `merge`, `get`, `first`, `has`,
`matching`, `forget` and `all`. `matching(pattern)` treats `*` as a wildcard and nothing else: a key
equal to the pattern text gets no special rank, so use `get(key)` for one exact key.
`MessageProvider` is the interface for any object that gives a bag. `MessageBagException` reports
misuse, such as adding an empty message, and its error code names the key. Bag keys are not
sanitized, so an application must not put untrusted text in a key.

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
