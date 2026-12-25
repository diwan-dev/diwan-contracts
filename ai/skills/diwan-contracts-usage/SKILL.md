---
name: diwan-contracts-usage
description: Add Diwan Contracts to a project, implement the Arrayable contract on a class, read an Arrayable and convert nested values, read configuration through ConfigSource or ConfigRepository with typed reads (getInt, getEnum, getDuration, getStringList), implement a config source or repository, write a ConfigFile (a package's config keys and defaults), check one with ConfigValues.copyTree, test it with ConfigFileContract, run the config test kit, catch DiwanException, read an error code or kind, or define a Diwan package's error codes, or pin a package's shipped error codes with ErrorCodePin, or write a validation rule (ValidationRule, FieldAwareRule that reads other fields through FieldValues, allowsNull, stopsOnFailure), run a Validator from a Factory (Factory.make), add an after rule, read its ValidationErrors, test a Factory with ValidatorContract, implement or test an UncompromisedVerifier, or use a MessageBag, or implement Jsonable, write a JsonEncoder adapter, catch DiwanContractsJsonEncodingException, or test with JsonEncoderContract or JsonableContract, or implement ConsoleKernel, run a command by name with call or handle, write the command-line entry that ends with terminate, or list command names, or test a ConsoleKernel with KernelContract. Use when code mentions Arrayable or toMap(), ConfigSource, ConfigRepository, ConfigKeys, DiwanContractsConfigException, ConfigSourceContract, ConfigRepositoryContract or a config test kit, or ConfigFile, ConfigFileContract or ConfigValues.copyTree, or when a Diwan library asks for an Arrayable or a config source, or when code catches DiwanException, reads an ErrorCode or ErrorKind, or a Diwan package defines its error codes, or code mentions ErrorCodePin, the pin kit or a shipped-codes.txt pin file, or when code mentions ValidationRule, TypeRule, Failures, Validator, ValidatesWhenResolved, FieldAwareRule, FieldValues, DiwanContractsValidationRuleMisplacedException, validateMissing(), allowsNull(), stopsOnFailure(), stopOnFirstFailure(), UncompromisedVerifier, UncompromisedVerifierContract, DiwanContractsValidationException, ValidationErrors, Factory, ValidatorContract, MessageBag or MessageProvider, or when code mentions Jsonable, toJson(), JsonEncoder, DiwanContractsJsonEncodingException, JsonEncoderContract, JsonableContract, a JSON_* error code, or JSON encoding of a Diwan value, or when code mentions ConsoleKernel, KernelContract, handle(, terminate(, commandNames(), maxCallDepth() or DEFAULT_MAX_CALL_DEPTH, or a command-line entry that runs commands by name.
---

# Use Diwan Contracts

`Arrayable<K, V>` (package `org.aristonis.diwan.contracts.support`) is an object that turns itself
into plain data with one method, `Map<K, V> toMap()`.

## Steps

1. Add the dependency `org.aristonis:diwan-contracts:0.4.0`. Gradle (Kotlin DSL):

   ```kotlin
   implementation("org.aristonis:diwan-contracts:0.4.0")
   ```

   The error-code base in the `## Errors` section needs version 0.2.0 or later; the config package
   and the test kit need 0.3.0 or later; the validation package and `MessageBag` need 0.4.0 or later; the console package (`ConsoleKernel`) needs 0.4.0 or later.

2. On the module path, require the module in `module-info.java`. On the class path nothing else is
   needed.

   ```java
   module com.example.app {
       requires org.aristonis.diwan.contracts;
   }
   ```

3. Implement `Arrayable` and return the object's data from `toMap()`.
4. To read an `Arrayable`, call `toMap()` and convert nested `Arrayable` values yourself.

## Implement it

Java:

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

Kotlin:

```kotlin
import org.aristonis.diwan.contracts.support.Arrayable

class Point(
    private val x: Int,
    private val y: Int,
) : Arrayable<String, Int> {

    override fun toMap(): Map<String, Int> {
        return mapOf("x" to x, "y" to y)
    }
}
```

## Read it

This helper turns an object and every `Arrayable` value inside it into plain maps.

Java:

```java
import java.util.LinkedHashMap;
import java.util.Map;
import org.aristonis.diwan.contracts.support.Arrayable;

static Object toPlain(Object value) {
    if (value instanceof Arrayable<?, ?>) {
        Arrayable<?, ?> arrayable = (Arrayable<?, ?>) value;
        Map<Object, Object> result = new LinkedHashMap<>();
        arrayable.toMap().forEach((key, nested) -> result.put(key, toPlain(nested)));
        return result;
    }
    return value;
}
```

Kotlin:

```kotlin
import org.aristonis.diwan.contracts.support.Arrayable

fun toPlain(value: Any?): Any? {
    if (value is Arrayable<*, *>) {
        val result = LinkedHashMap<Any?, Any?>()
        value.toMap().forEach { (key, nested) -> result[key] = toPlain(nested) }
        return result
    }
    return value
}
```

## Read config

`ConfigSource` (package `org.aristonis.diwan.contracts.config`) is a read-only source of values
addressed by dot-separated keys such as `database.connections.main.host`. Every typed read except
`getStringList` returns an `Optional`; a missing key is an empty result, never `null`. `require(key)` throws
`DiwanContractsConfigKeyMissingException` when the key is missing.

Java:

```java
import java.time.Duration;
import java.util.List;
import org.aristonis.diwan.contracts.config.ConfigSource;

int port = source.getInt("db.port").orElse(5432);
String host = source.require("db.host");
Duration timeout = source.getDuration("db.timeout").orElse(Duration.ofSeconds(30));
LogLevel level = source.getEnum("app.log", LogLevel.class).orElse(LogLevel.INFO);
List<String> servers = source.getStringList("app.servers");
```

Kotlin:

```kotlin
import java.time.Duration
import org.aristonis.diwan.contracts.config.ConfigSource

val port: Int = source.getInt("db.port").orElse(5432)
val host: String = source.require("db.host")
val timeout: Duration = source.getDuration("db.timeout").orElse(Duration.ofSeconds(30))
val level: LogLevel = source.getEnum("app.log", LogLevel::class.java).orElse(LogLevel.INFO)
val servers: List<String> = source.getStringList("app.servers")
```

The typed reads are `getString`, `getInt`, `getLong`, `getDouble`, `getBoolean`, `getEnum`,
`getDuration` and `get(key, Class)`. `getStringList` returns an empty list for a missing key.

## Implement a source

Write `get(String)`, `keys(String)` and `snapshot(String)`. In `get`, build the full key with
`ConfigKeys.join(prefix(), key)` and call `ConfigKeys.requireKey(full, maxKeyDepth())` on it first. In `keys`, call
`ConfigKeys.requirePrefix(ConfigKeys.joinPrefix(prefix(), prefix), maxKeyDepth())` first. A malformed key is then one
error everywhere. Never return `null`: a missing value is `Optional.empty()` and no children is an empty set.

`snapshot(prefix)` returns a source for one branch. Its keys are relative to the branch, an error names the full
key (`ConfigKeys.join(prefix(), key)`, `ConfigKeys.joinPrefix(prefix(), prefix)`), `prefix()` is the full path of
the branch, `maxKeyDepth()` is the same as the parent, a missing branch gives an empty source, and the result is
fixed at the call: later changes to the parent do not show in it. In `get` and `keys`, check the full key
(`prefix()` plus the key) against `maxKeyDepth()`.

A source built from flat keys keeps both a key's value and its child keys (`a` and `a.b`); a repository refuses that shape.

Java:

```java
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.aristonis.diwan.contracts.config.ConfigKeys;
import org.aristonis.diwan.contracts.config.ConfigSource;

public final class MapSource implements ConfigSource {
    private final Map<String, String> values;

    private final String prefix;

    public MapSource(Map<String, String> values) {
        this(values, "");
    }

    private MapSource(Map<String, String> values, String prefix) {
        this.values = new LinkedHashMap<>(values);
        this.prefix = prefix;
    }

    @Override
    public String prefix() {
        return prefix;
    }

    @Override
    public ConfigSource snapshot(String branch) {
        String full = ConfigKeys.joinPrefix(prefix, branch);
        ConfigKeys.requirePrefix(full, maxKeyDepth());
        return new MapSource(values, full);
    }

    @Override
    public Optional<String> get(String key) {
        String full = ConfigKeys.join(prefix, key);
        ConfigKeys.requireKey(full, maxKeyDepth());
        return Optional.ofNullable(values.get(full));
    }

    @Override
    public Set<String> keys(String child) {
        String full = ConfigKeys.joinPrefix(prefix, child);
        ConfigKeys.requirePrefix(full, maxKeyDepth());
        String start = full.isEmpty() ? "" : full + ".";
        Set<String> names = new TreeSet<>();
        for (String stored : values.keySet()) {
            if (stored.startsWith(start)) {
                String rest = stored.substring(start.length());
                int dot = rest.indexOf('.');
                names.add(dot < 0 ? rest : rest.substring(0, dot));
            }
        }
        return Collections.unmodifiableSet(names);
    }
}
```

Kotlin:

```kotlin
import java.util.Collections
import java.util.Optional
import java.util.TreeSet
import org.aristonis.diwan.contracts.config.ConfigKeys
import org.aristonis.diwan.contracts.config.ConfigSource

class MapSource(values: Map<String, String?>, private val prefix: String = "") : ConfigSource {
    private val values: Map<String, String?> = LinkedHashMap(values)

    override fun prefix(): String = prefix

    override fun snapshot(branch: String): ConfigSource {
        val full = ConfigKeys.joinPrefix(prefix, branch)
        ConfigKeys.requirePrefix(full, maxKeyDepth())
        return MapSource(values, full)
    }

    override fun get(key: String): Optional<String> {
        val full = ConfigKeys.join(prefix, key)
        ConfigKeys.requireKey(full, maxKeyDepth())
        return Optional.ofNullable(values[full])
    }

    override fun keys(child: String): Set<String> {
        val full = ConfigKeys.joinPrefix(prefix, child)
        ConfigKeys.requirePrefix(full, maxKeyDepth())
        val start = if (full.isEmpty()) "" else "$full."
        val names = TreeSet<String>()
        for (stored in values.keys) {
            if (stored.startsWith(start)) {
                names.add(stored.substring(start.length).substringBefore('.'))
            }
        }
        return Collections.unmodifiableSet(names)
    }
}
```

## Read a branch

`snapshot(prefix)` narrows a source to one branch, with keys relative to it:

```java
ConfigSource main = env.snapshot("database.connections.main");
String host = main.require("host");   // reads database.connections.main.host
```

A missing branch gives an empty source. `main.prefix()` is `database.connections.main`, and the result does not change when the parent does.

## Implement a repository

`ConfigRepository` extends `ConfigSource` and `Arrayable<String, Object>`. It is a source that can
change while other threads read it. Beyond `get` and `keys`, write `getStringList`, `has`, `set`,
`setAll`, `prepend`, `push` and `toMap`. The writes have no default. Reads and writes are safe across
threads, each write takes effect as a whole, and a failed write changes nothing.

Before taking your lock, copy each incoming value with `ConfigValues.copyForSet(key, value)` (a
list element with `checkElement`), so a bad value fails before anything changes. For the text view
of a scalar, call `ConfigValues.nativeText(key, scalar)`.

Java:

```java
Object stored = ConfigValues.copyForSet(key, value);
String text = ConfigValues.nativeText(key, scalar);
```

Kotlin:

```kotlin
val stored: Any? = ConfigValues.copyForSet(key, value)
val text: String = ConfigValues.nativeText(key, scalar)
```

Java:

```java
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.aristonis.diwan.contracts.config.ConfigRepository;

public final class AppConfig implements ConfigRepository {
    // get, keys, getStringList, has, set, setAll, prepend, push, toMap
}

ConfigRepository repository = new AppConfig();
repository.set("app.name", "Billing");
repository.set("app.servers", Arrays.asList("a", "b"));
repository.push("app.servers", "c");
Map<String, Object> db = new HashMap<>();
db.put("db.host", "localhost");
db.put("db.port", 5432);
repository.setAll(db);
boolean present = repository.has("db.host");
```

Kotlin:

```kotlin
import org.aristonis.diwan.contracts.config.ConfigRepository

val repository: ConfigRepository = AppConfig()
repository.set("app.name", "Billing")
repository.set("app.servers", listOf("a", "b"))
repository.push("app.servers", "c")
repository.setAll(mapOf("db.host" to "localhost", "db.port" to 5432))
val present: Boolean = repository.has("db.host")
```

## Write a ConfigFile

A `ConfigFile` (package `org.aristonis.diwan.contracts.config`) is the config definition of one
package: `key()` is the package prefix and `values(ConfigSource env)` builds one nested map of every
key the package reads, each with its default. Write one public, non-final class per package, in the
`config` folder of the package root. Build the map inside `values`; the map has the shape of
`ConfigRepository.toMap()` (a branch is a nested map, a list is a `List`, leaves are the types a
repository accepts). The default is a literal written in the class: the one place it lives. No value
comes from a constant, a limit included: write `orElse(512)`, never `orElse(DEFAULT_MAX_DEPTH)`. A key with no default is left
out of the map (`Map.of` cannot hold `null`), or put as `null` in a `LinkedHashMap`; a left-out key
means not set. Read the environment only through the typed getters of `ConfigSource`.

Java:

```java
import java.util.Map;
import org.aristonis.diwan.contracts.config.ConfigFile;
import org.aristonis.diwan.contracts.config.ConfigSource;

public class DatabaseConfigFile implements ConfigFile {
    @Override
    public String key() {
        return "database";
    }

    @Override
    public Map<String, Object> values(ConfigSource env) {
        return Map.of(
            "host", env.getString("DB_HOST").orElse("localhost"),
            "port", env.getInt("DB_PORT").orElse(5432),
            "pool", Map.of("max", env.getInt("DB_POOL_MAX").orElse(10)),
            "maxRows", env.getInt("DB_MAX_ROWS").orElse(1000));
    }
}
```

Kotlin:

```kotlin
class DatabaseConfigFile : ConfigFile {
    override fun key(): String = "database"

    override fun values(env: ConfigSource): Map<String, Any> = mapOf(
        "host" to env.getString("DB_HOST").orElse("localhost"),
        "port" to env.getInt("DB_PORT").orElse(5432),
        "pool" to mapOf("max" to env.getInt("DB_POOL_MAX").orElse(10)),
        "maxRows" to env.getInt("DB_MAX_ROWS").orElse(1000),
    )
}
```

The env names (`DB_PORT`) are lookups, not config keys. A correct `ConfigFile` never throws on an
empty env: it never calls `env.require()`. A required key fails in the consuming package's `from()`,
not in the file.

The package that takes a `ConfigFile` does two things. It checks `file.key()` against its own prefix,
and it runs `ConfigValues.copyTree(file.values(env))` once, then reads only the copy; it never reads
`env` directly. `copyTree` allows depth `ConfigSource.DEFAULT_MAX_KEY_DEPTH` (32), read through `maxKeyDepth()`; a list
counts one level. `copyTree(tree, maxDepth)` sets another depth, and `maxDepth` outside 3 to 1024 throws
`IllegalArgumentException`. It throws `DiwanContractsConfigKeyMalformedException` (code `CONFIG_KEY_MALFORMED`, an empty key
or one with a dot), `DiwanContractsConfigKeyTooDeepException` (code `CONFIG_KEY_TOO_DEEP`, a tree deeper than
the limit) or `CONFIG_UNSUPPORTED_VALUE` (a map that holds itself, a non-string
key, a value of an unsupported type). The error names the full dotted key and never the value.

To override a config class, copy it into the application's own config folder and edit the copy.
There is no merge and no extension point.

Test it with `ConfigFileContract` (package `org.aristonis.diwan.contracts.testing.config`, artifact
`diwan-contracts-testing`). It takes a `Supplier<ConfigFile>` and calls `values` with an env that
holds no name at all.

Java:

```java
new ConfigFileContract(DatabaseConfigFile::new).verifyAll();
```

Kotlin:

```kotlin
ConfigFileContract(::DatabaseConfigFile).verifyAll()
```

The four checks are `configFile.key.oneSegment`, `configFile.values.neverNull`,
`configFile.values.passesCopyTree` and `configFile.values.sameOnTwoCalls`. Check names never change
once shipped. Use `checks()` for one test case per rule.

## Run the kit

The test kit classes `ConfigSourceContract` and `ConfigRepositoryContract` (package
`org.aristonis.diwan.contracts.testing.config`) check that a source or a repository follows every rule.
A source kit takes a factory: a function from a flat `Map<String, String>` (a `null` value is a
stored null) to a new source. A repository kit takes a `Supplier` with no arguments that returns a
fresh empty repository; the kit fills it with `setAll` using flat dot keys and text values, so the
repository must accept that. An implementation with a configurable key depth limit also runs the source kit with a
factory whose limit is not the default. Call `verifyAll()`. It runs every check and reports all failures in
one `AssertionError`.

The kit is the separate artifact `org.aristonis:diwan-contracts-testing`. Gradle (Kotlin DSL):

```kotlin
testImplementation("org.aristonis:diwan-contracts-testing:0.4.0")
```

Maven:

```xml
<dependency>
    <groupId>org.aristonis</groupId>
    <artifactId>diwan-contracts-testing</artifactId>
    <version>0.4.0</version>
    <scope>test</scope>
</dependency>
```

It adds no third-party dependency.

Java:

```java
import org.aristonis.diwan.contracts.testing.config.ConfigSourceContract;
import org.junit.jupiter.api.Test;

class MapSourceTest {
    @Test
    void followsTheSourceContract() {
        new ConfigSourceContract(MapSource::new).verifyAll();
    }
}
```

Kotlin:

```kotlin
import org.aristonis.diwan.contracts.testing.config.ConfigSourceContract
import org.junit.jupiter.api.Test

class MapSourceTest {
    @Test
    fun followsTheSourceContract() {
        ConfigSourceContract { values -> MapSource(values) }.verifyAll()
    }
}
```

The source kit runs `source.snapshot.*` (13 checks: relative keys, full-key errors, `prefix()`, same depth, empty source for a missing branch, fixed at the call) and `source.shape.snapshotKeepsParentValue`. The repository kit also runs the source checks, including `source.snapshot.*`, and `repository.snapshot.*` (2 checks: a snapshot never sees a later `set`, `setAll`, `push` or `prepend`, and never shows half of a `setAll`).

To check a repository, use `ConfigRepositoryContract` with the supplier.

Java:

```java
new ConfigRepositoryContract(MyRepository::new).verifyAll(); // MyRepository() takes no arguments
```

Kotlin:

```kotlin
ConfigRepositoryContract { MyRepository() }.verifyAll()
```

Use `checks()` to get the list of `ContractCheck` values when each rule should be its own test case.
The `checks()` of the repository kit also holds the source checks, except `source.shape.*`, which only the source kit holds. Both kits include
`source.typed.enumTurkishLocale`, which sets the JVM default locale for the whole process;
`verifyAll()` skips it, so run it on its own, never in parallel with tests that depend on the
default locale. The checks named `source.grammar.` hold rejections a later release may accept; filter
that prefix out to keep only the stable rules. Check names outside that prefix never change; names under it may change in a minor release.

## Pin the shipped error codes

`ErrorCodePin` (package `org.aristonis.diwan.contracts.testing.error`, in the same testing artifact) checks
the error-code enums of one package against that package's pin file. The pin file lists every code the
package has shipped, one line each: `<code> <KIND> <keys>`. Fields are separated by one space, and `-`
stands for a code with no context keys. The file is UTF-8 with LF or CRLF line ends, printable ASCII only. An empty line and a
line that starts with `#` are skipped, and nothing is trimmed.

```text
diwan.example.NOT_FOUND DATA table,id
diwan.example.CLOSED USAGE -
```

The kit has eight checks, in this order: `pin.file.present`, `pin.file.notEmpty`,
`pin.file.wellFormed`, `pin.file.noDuplicateCodes`, `pin.enum.noUnpinnedCode`,
`pin.enum.noRemovedCode`, `pin.enum.kind` and `pin.enum.contextKeys`. A kit made with `withColumn`
adds a ninth, `pin.enum.extraColumns`, after them. The kit does not check where a code stands in the
file, so a new code goes at the end of the pin file by convention.

The caller's supplier opens the pin file, so pass a resource of your own class, not of the kit. The kit calls the supplier in each check, so it must return a new stream on every call.

`pin.file.noDuplicateCodes` also fails when two enum constants return one code. `pin.enum.noUnpinnedCode` also fails for a constant whose code cannot be written on a pin line.

Java:

```java
import org.aristonis.diwan.contracts.testing.error.ErrorCodePin;
import org.junit.jupiter.api.Test;

class MyCodesPinTest {
    @Test
    void pinsTheShippedCodes() {
        new ErrorCodePin(
                () -> MyCodesPinTest.class.getResourceAsStream("shipped-codes.txt"),
                "shipped-codes.txt",
                DiwanMyErrorCode.class)
            .verifyAll();
    }
}
```

Kotlin:

```kotlin
import org.aristonis.diwan.contracts.testing.error.ErrorCodePin

fun verifyShippedCodes() {
    ErrorCodePin(
        { DiwanExampleErrorCode::class.java.getResourceAsStream("shipped-codes.txt") },
        "shipped-codes.txt",
        DiwanExampleErrorCode::class.java,
    ).verifyAll()
}
```

To pin one more value per code, add a column. The function returns a non-empty text with no space,
tab or non-ASCII character, and the pin line carries that text after the keys:

```java
new ErrorCodePin(supplier, "shipped-codes.txt", DiwanMyErrorCode.class)
    .withColumn("since", code -> "0.1")
    .verifyAll();
```

Use `checks()` to get one `ContractCheck` per rule when each rule should be its own test case.
`verifyAll()` runs every check and reports all failed rules in one `AssertionError`.

The kit compares the context keys of a constant with its pin line by position and never sorts them.
So `contextKeys()` must iterate in declaration order: back it with a `LinkedHashSet` or a list, never
`Set.of`.

A planned change to a shipped code edits the enum and its pin line in the same commit, with a
BREAKING entry in the change log. The kit stops silent drift, not a planned change.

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
  it come back. A present key whose value is null is kept with the value null. The keys come in rule order.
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
artifact. It runs 123 checks, named `validator.<group>.<name>`. The
`validator.fields.*` group covers field-aware rules.

## Message bag

`MessageBag` (package `org.aristonis.diwan.contracts.support`) keeps lists of messages under keys.
`Validator` gives one through `getMessageBag()` (it extends `MessageProvider`). Any type that
implements `MessageProvider` can be merged into a bag.

Java:

```java
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.aristonis.diwan.contracts.support.MessageBag;

bag.add("name", "Required.")
   .add("name", "Too short.")
   .merge(Collections.singletonMap("email", Collections.singletonList("Invalid.")))
   .merge(validator);

boolean any = bag.has("name");
Optional<String> first = bag.first("name");
List<String> all = bag.get("name");
Map<String, List<String>> matched = bag.matching("na*");
bag.forget("name");
```

Kotlin:

```kotlin
import java.util.Optional
import org.aristonis.diwan.contracts.support.MessageBag

bag.add("name", "Required.")
    .add("name", "Too short.")
    .merge(mapOf("email" to listOf("Invalid.")))
    .merge(validator)

val any: Boolean = bag.has("name")
val first: Optional<String> = bag.first("name")
val all: List<String> = bag.get("name")
val matched: Map<String, List<String>> = bag.matching("na*")
bag.forget("name")
```

`matching(pattern)` treats `*` as a wildcard and matches nothing else specially: a key equal to the
pattern text gets no priority, and a `*` inside a key is plain text. Use `get(key)` for one exact key.
`add` with an empty message throws `DiwanContractsMessageEmptyException` (code `MESSAGE_EMPTY`, kind `USAGE`, context
key `key`). Bag keys are not sanitized. To check your own bag, run the kit `MessageBagContract` in the
testing artifact with `verifyAll()`; its check names start with `bag.`.

## JSON

`Jsonable` and `JsonEncoder` (package `org.aristonis.diwan.contracts.support`) let a Diwan library
write JSON without knowing your JSON library. The contracts jar has no JSON writer of its own.

### Jsonable

`String toJson()` returns the object as one JSON text. The default method
`String toJson(JsonEncoder encoder)` returns `toJson()`; an encoder calls `value.toJson(this)` for
every nested value, so the caller's encoder reaches each level. A class that writes nested values
itself calls `toJson(encoder)` on each nested `Jsonable`.

The text is trusted code output: an encoder places it as it is and never validates it. Escape every
string you write into it, or use a JSON writer; never glue a raw user string into it. This example
has number fields only:

```java
import org.aristonis.diwan.contracts.support.Jsonable;

final class Invoice implements Jsonable {
    @Override
    public String toJson() {
        return "{\"number\":1,\"total\":12}";
    }
}
```

- The text is exactly one RFC 8259 value, compact: no text around it, no line end, no extra white
  space.
- It is never `null` and never partial. When the data cannot be written, throw
  `DiwanContractsJsonEncodingException`.
- It is not HTML-safe. Escape it yourself before placing it in a page or a script element, for
  example by replacing each `<` with the six characters backslash, u, 0, 0, 3, c.
- Stopping a cycle through nested `toJson()` calls is your job. The contract has no cycle guard.
- A type that is both `Jsonable` and `Arrayable` is written from `toJson()`, not `toMap()`.
- Pretty output is not in the contract. A class that offers it names its own `toPrettyJson()`.

### JsonEncoder

`JsonEncoder` has `String encode(Object value)` (compact), `String encodePretty(Object value)`
(same value, white space for reading) the constant `DEFAULT_MAX_DEPTH` (512 levels, the default) and `default int maxDepth()`, the limit in force. An implementation may raise or lower it from its own config key, read through `ConfigSource` at construction (at least 1; a bad value fails with kind `CONFIG`).

- An instance is thread-safe: its only state is a per-thread depth count, removed when the
  outermost call ends. Neither method returns `null`.
- The result is text, not bytes. The contract fixes the meaning, not the bytes: two encoders may
  lay out the same value differently.
- There is no registration or discovery. The caller passes an encoder on each call to the Diwan
  code that needs one.
- The value model is closed: `null`, `String`, `Boolean`, `Byte`, `Short`, `Integer`, `Long`,
  `BigInteger`, `BigDecimal`, `Float`, `Double`, `Map` with `String` keys, `List`, `Jsonable`
  and `Arrayable`. Any other type fails with `JSON_UNSUPPORTED_TYPE`.
- The type order is fixed, first match wins: `Jsonable` (through `value.toJson(this)`), then
  `Arrayable`, then `Map`, then `List`, then `null`, `String`, `Boolean` and the numbers. A
  `Jsonable` text is placed as it is, not parsed again. An `Arrayable` that is not `Jsonable` is
  written from `toMap()`. The order holds at the top level and inside a `Map` or `List`. A `List`
  subclass that is `Jsonable` is written from its `toJson()`.
- Failure rules: an exception thrown by your `toJson()` or `toMap()` passes through unchanged. A
  `null` from `toJson()` or `toMap()` is `JSON_UNSUPPORTED_TYPE` with that object's class. An
  unexpected library failure in an adapter is the shared `UNKNOWN` code with `causeType` set to
  the library exception's class name, and the library exception is kept as the cause.
- A `Float` is written from `Float.toString(float)` and never widened to a `Double`.
- Escape control characters below U+0020, the quote and the backslash, in values and keys.

### Error codes

Every failure is one of the subclasses of `DiwanContractsJsonEncodingException` (which extends
`DiwanContractsException`). The codes are in
`diwan.contracts`, kind `USAGE`. Classify by code, never by message. Each code has its own class.

| Code | Raised when | Context key | Class |
|---|---|---|---|
| `JSON_UNSUPPORTED_TYPE` | type outside the value model | `type` | `DiwanContractsJsonUnsupportedTypeException(Class)` |
| `JSON_NOT_FINITE` | `Float` or `Double` is NaN or infinite | none | `DiwanContractsJsonNotFiniteException()` |
| `JSON_KEY_NOT_STRING` | map key is `null` or not a `String` | `type` (`null` for a null key) | `DiwanContractsJsonKeyNotStringException(Class)`, `DiwanContractsJsonKeyNotStringException()` |
| `JSON_TOO_DEEP` | nesting deeper than `maxDepth()` | `depth` (`limit` + 1 or more), `limit` | `DiwanContractsJsonTooDeepException(int limit, int depth)` |
| `JSON_INVALID_TEXT` | lone or reversed UTF-16 surrogate in a string or key | none | `DiwanContractsJsonInvalidTextException()` |

Messages and context hold a class name, a depth or a fixed phrase, never a value. The five
`JSON_*` codes never carry a cause.

### Write an adapter

Wrap the JSON library the application already uses. Turn each library failure into the matching
class:

```java
private static String write(LibraryWriter writer, Object value, int maxDepth) {
    try {
        return writer.write(value);
    } catch (LibraryTypeException e) {
        throw new DiwanContractsJsonUnsupportedTypeException(e.type());   // never e.getMessage()
    } catch (LibraryNumberException e) {
        throw new DiwanContractsJsonNotFiniteException();
    } catch (LibraryDepthException e) {
        throw new DiwanContractsJsonTooDeepException(maxDepth, e.depth());
    }
}
```

- For the five `JSON_*` codes, never copy the library's message into the Diwan error, never
  attach it as a cause or a suppressed exception, and never log a value from it. It can hold a
  value, such as a password inside a map. A type name in an error is a class name.
- For a library failure that matches none of these codes, throw the shared `UNKNOWN` code with
  `causeType` set to the library exception's class name, and pass the library exception as the
  cause. `getMessage()` holds only the code and your own text, so it is safe to log.
  `originalMessage()` returns the library's text, for local debugging only, because it may hold
  user data. Use your own subclass of the package root exception; contracts adds no class for it.
- Pre-check the whole value tree before calling the library: some libraries accept a lone
  surrogate, write NaN as text, or allow nesting deeper than `maxDepth()`. An adapter that raises the limit overrides `maxDepth()` from its own config key, and its kit run must pass. Throw `JSON_INVALID_TEXT`,
  `JSON_NOT_FINITE` and `JSON_TOO_DEEP` yourself.
- Cover the whole value model, the type order, `toJson(this)` for a nested `Jsonable`, the
  `Float` rule and the depth limit. Keep one shared instance for all callers.
- Library options (date format, naming) belong to the adapter.

### Test it

The testing artifact `org.aristonis:diwan-contracts-testing` (test scope, same version) has two
kits:

```java
new JsonEncoderContract(LibraryEncoder::new).verifyAll();

new JsonableContract(() -> new Invoice(1, 12), expected).verifyAll();
```

- `JsonEncoderContract` takes an encoder factory and runs 64 checks in nine groups
  (values 15, shape 8, text 5, number 8, failure 9, depth 10, safety 5, thread 3, locale 1), named
  `encoder.<group>.<rule>`. Value, text, number and safety rules run in compact and pretty mode and
  at nested places. A missing depth limit is reported as the named failure `no depth limit`. The check `encoder.locale.numbersAndEscapesIgnoreLocale` changes the
  JVM default locale, so `verifyAll()` skips it. Run it alone, never in parallel with
  locale-dependent tests. `checks()` returns every check, that one included.
- `JsonableContract` takes a factory for a fresh instance and the expected value (`null`,
  `String`, `Boolean`, number, `Map` with `String` keys, or `List`; numbers compare by value). It
  runs five checks named `jsonable.<group>.<rule>`. Run one kit per output shape.
- Duplicate keys in one object are the application's job. The kits do not check them.

## Console

`ConsoleKernel` (package `org.aristonis.diwan.contracts.console`) runs commands by name for one
application. The contracts jar has only the interface: you write the kernel, and every caller gets the
same rules.

A kernel implements `handle(arguments, output, errors)` and
`call(name, arguments, output, errors)`. `handle(arguments, output)` and
`call(name, arguments, output)` are default methods that pass their writer as both. There is no need to
override them; an override keeps the result of the default.

Rules an implementation follows, in short:

- Lookup is exact: case-sensitive, not trimmed, not abbreviated, never a pattern.
- Arguments are a `List<String>`. In `handle` the first token is the command name; an empty list runs
  the implementation's documented default command. In `call` the name is a separate parameter and the
  list holds only the tokens after it (`List.of()` for none).
- A null command, list, element or writer throws `NullPointerException` before anything starts.
- The command gets both writers of the caller: its result goes to `output`, warnings and errors go
  to `errors`. The kernel writes the text of a run nowhere else.
- The kernel flushes both writers before it returns, also on failure and when an `Error` propagates.
  It closes and stores neither, and `PrintWriter.checkError` does not change the status.
- Both may be the same writer. Between two different writers no order is promised.
- Status is 0 to 255 and 0 means success only. A failure the kernel reports is 1. A command status
  outside 0 to 255 is reported as 1, never clamped.
- `handle` turns any `Exception` into status 1 and writes one line free of the arguments after the
  command word to `errors`, with line breaks in the message written as spaces; an `Error` propagates. `call` writes no line, because it throws: it
  passes a `DiwanException` unchanged and wraps any other `Exception` as
  `DiwanCoreErrorCode.UNKNOWN` with `causeType` and the cause kept. The kept cause is yours to log;
  the kernel never writes it. An `InterruptedException` sets the thread's interrupt flag again first.
- No error text and no text the kernel writes holds an argument after the command word.
- The kernel is thread-safe and keeps no per-call data in a field.

Run a command from code. `call` is not followed by `terminate`:

```java
int status = kernel.call("report", List.of("--year", "2026"), output, errors);
```

The command-line entry calls `handle`, then `terminate` in a `finally` block, then exits with the
status. Start the status at 1, so an `Error` that leaves `handle` still gives `terminate` a status;
after such an `Error` the entry lets it go on after `terminate`. `terminate` takes no writer:

```java
public static void main(String[] args) {
    List<String> arguments = List.of(args);
    PrintWriter output = new PrintWriter(System.out);
    PrintWriter errors = new PrintWriter(System.err);
    int status = 1;
    try {
        status = kernel.handle(arguments, output, errors);
    } finally {
        kernel.terminate(arguments, status);
    }
    System.exit(status);
}
```

List the commands with `kernel.commandNames()`: every name `call` accepts, aliases included, in
`String.compareTo` order, as an unmodifiable snapshot. It runs bootstrap first.

An unknown command makes `call` throw a `DiwanException` of kind `USAGE` and makes `handle` return 1
without throwing. The contract names no code for it: the implementing package owns the code and the
wording of the message, so match
on the kind, or on `errorCode().code()` when you need the exact case.

The nested-call limit is `maxCallDepth()`, never the constant `DEFAULT_MAX_CALL_DEPTH`; before
bootstrap it returns the default unless the implementation read its key when it was built. The
top-level call is level 1: a limit of n lets n levels run and level n+1 throws. A unit and its depth
belong to the thread that started them, so work handed to another thread is a new top-level call. A
call to `bootstrap`, `handle`, `call` or `commandNames` from the thread that runs bootstrap throws a
`USAGE` `DiwanException` at once (`handle` returns 1); when bootstrap fails, every waiting caller gets
the same failure. An
implementation may take another value from its own configuration key, read through `ConfigSource`; the
implementing package documents that key, not this contract. A value below 1 or not a number fails
bootstrap with kind `CONFIG`, with no fallback.

### Test your kernel

The testing artifact `org.aristonis:diwan-contracts-testing` (test scope, same version) has the
`KernelContract` kit. Pass it a factory that gets a `KernelFixture` and returns your kernel:

```java
new KernelContract(fixture -> {
    MyKernel kernel = new MyKernel();
    fixture.commands().forEach((name, command) ->
            kernel.register(name, (arguments, output, errors) -> {
                try {
                    return command.run(arguments, output, errors);
                } catch (RuntimeException | Error e) {
                    throw e;
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }));
    fixture.aliases().forEach(kernel::alias);
    kernel.setDefault(fixture.defaultCommand());
    kernel.onBootstrap(fixture::bootstrapStep);
    kernel.onEnd(fixture::endStep);
    return kernel;
}).verifyAll();
```

- The factory registers `fixture.commands()` under their names, `fixture.aliases()` as alternative
  names, and `fixture.defaultCommand()` as the command an empty argument list runs. It wires
  `fixture::bootstrapStep` into bootstrap and `fixture::endStep` into terminate.
- Register only the commands and aliases of the fixture, and turn off the commands your kernel
  brings itself, such as `list` and `help`: the kit expects `commandNames()` to hold exactly the
  registered names.
- The kit runs 60 checks, named `kernel.<group>.<rule>`. `verifyAll()` runs 59 of them and leaves
  out `kernel.locale.turkishLookup`, which sets the JVM default locale for the whole process. Run
  that check alone from `checks()`, never in parallel with locale-dependent tests.
- Each check builds its own kernels from the factory, a new kernel on every call, and a check may
  call the factory more than once. The factory must not bootstrap the kernel and must not run a
  command before it returns.
- `KitCommand.run` declares `throws Exception`. If your command interface does not declare it, adapt
  it as in the example: rethrow a `RuntimeException` or an `Error` as it is and wrap a checked
  `Exception`. If your interface declares `throws Exception`, `command::run` works. Pass the
  bootstrap step as `fixture::bootstrapStep`, never as `fixture.bootstrapStep()`.
- Clients call `KernelFixture` and do not implement it; members may be added later as default
  methods.
- The kit does not pin these rules, so your own tests must cover them:
  - A bad depth-limit value, which needs the package's own configuration key.
  - The kernel keeping no reference to the argument list or either writer after a call returns.
  - A change of the argument list by another thread during the copy.
  - Leaks inside the implementation, such as thread-locals and caches.
  - An `Exception` thrown by an end step is reported, and the other end steps still run after it.
  - A kernel whose waiting callers spin (stay `RUNNABLE`) instead of blocking: the bootstrap checks
    report it as not waiting.
  - The process exit and the platform entry, such as a `main` method.

## Config rules

- The accepted value forms are strict and may grow. A form rejected today may be accepted later,
  never the other way round. Do not rely on a rejection.
- A stored `null` reads as empty in every read, never as the text `null` and never as an error.
  `has(key)` is still `true` for it.
- A list is its indexed children: `servers.0`, `servers.1`. It is never one comma-separated text.
  The list key's own text is empty.
- `Duration` is ISO-8601 text only, in capitals, such as `PT30S`. `30s` and `30` are rejected.
- `getDouble` is approximate. For an exact decimal, read the `String` and convert it yourself.
- Errors never carry a configuration value: a `DiwanContractsConfigException` holds keys and type names only.
- Check keys with `ConfigKeys`, never by hand. A key is never a flat literal with dots; it is walked
  one segment at a time, and an empty segment is rejected.
- Under R8 or ProGuard, keep `values()` of every enum read with `getEnum`, or the read fails with
  `CONFIG_ENUM_UNAVAILABLE`.
- `set` and `setAll` copy the caller's list. `setAll` is all or nothing.
- A source that can change must override `getStringList` to read one consistent state.
- A `ConfigFile` holds the one default of each key, as a literal; no value comes from a constant,
  a limit included. Consuming code never adds a second default (no `orElse(DEFAULT)` on the copied map).
- A `ConfigFile` never calls `env.require()`; a required key fails in the consuming package's
  `from()`. A consuming package never reads `env` directly once it has the copy.
- Run `ConfigValues.copyTree(file.values(env))` once; `maxDepth` is 3 to 1024, default 32. Errors name the full
  dotted key, never the value.

## Errors

Every Diwan package error extends `DiwanException`, in package `org.aristonis.diwan.contracts.error`.
Catch that one type to catch every Diwan package error.

```java
import java.util.Map;
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.error.ErrorKind;

try {
    // a call into a Diwan package
} catch (DiwanException e) {
    String code = e.errorCode().code();
    ErrorKind kind = e.errorCode().kind();
    Map<String, Object> context = e.context();
}
```

- `e.errorCode().code()` returns a stable code in the form `<namespace>.<NAME>`, for example
  `diwan.core.UNKNOWN`. Compare codes by this value, not by the message.
- `e.errorCode().kind()` returns the `ErrorKind`. Decide what to do from the kind.
- `e.context()` returns the read-only values that describe the error. The keys are the code's
  context keys, in a fixed order.
- `getMessage()` has the form `<code>: <message>`. It never holds the cause's message or any
  context value.

The six kinds, and what to do for each:

- `USAGE`: the calling code is wrong, for example a missing parameter or a call in the wrong state.
  Fix the calling code.
- `CONFIG`: the setup is wrong, for example connection settings or a missing driver. Fix the
  configuration.
- `DATA`: the data blocks the operation, for example a row is not found or a key is violated.
  Handle it as a normal case in your code.
- `TRANSIENT`: an outside failure that may pass, for example a lock conflict or a lost connection.
  Retry the operation after a delay.
- `ENVIRONMENT`: an outside failure that a retry will not fix, for example a full disk or a
  permission error. Fix the environment.
- `INTERNAL`: a case the library did not handle. Report it with the code and the steps to repeat it.

### UNKNOWN

`DiwanCoreErrorCode.UNKNOWN` has the kind `INTERNAL`. A package throws it when an outside failure
comes in and the package has no code for it. The original cause is always kept. Its `causeType`
context value holds the cause's class name only.

To debug it locally, read the cause:

```java
import java.util.Optional;

Optional<Throwable> root = e.rootCause();        // the last cause in the chain, if any
Optional<String> text = e.originalMessage();     // the message of that cause, if any
```

The raw cause message can hold row values or personal data. Use it for local debugging only.
Never return it in an API response or write it to a shared log.

### For package authors

- The contracts package has its own root, `DiwanContractsException`, and its own codes in
  `DiwanContractsErrorCode` (the config errors). Catch `DiwanException` to catch them with every
  other package.
- Define one enum `Diwan<Package>ErrorCode` that implements `ErrorCode`. Its `namespace()` returns
  `diwan.<package>`.
- Add one root exception `Diwan<Package>Exception` that extends `DiwanException`. Give any class
  below the root a short name, without the package prefix.
- A code enum implements `caseName()` and returns `name()`. A Kotlin enum implements it the same
  way with `override fun caseName() = name`. Codes can be defined in Java or Kotlin.
- Pass exactly the code's `contextKeys()` as the context. Do not leave a key out, add an extra key,
  or pass a `null` key or value. The constructor rejects any mismatch.
- Put only ids, names or counts in context, and values that can be serialized. Never put row
  values or user data in context.
- A shipped code (its name, kind and context keys) changes or is removed only on purpose, as a
  BREAKING change: a minor version bump while the version is 0.x, a major bump from 1.0. A removed
  code is never reused with another meaning.
- Pin each shipped code with `ErrorCodePin` (see `## Pin the shipped error codes`). A new code goes
  at the end of the pin file.
- Throw `UNKNOWN` only for an outside failure the package has no code for. Always pass the cause.

## Pitfalls

- A `FieldAwareRule` that keeps its `FieldValues`, or is called without one: the view lives for one
  call, and the calls without it throw.
- A wrapper around a field-aware rule that is not a `FieldAwareRule` itself: its call throws.
- `toMap()` never returns `null`. An object with no data returns an empty map.
- Keys are never `null`. Values may be `null`.
- Do not modify the returned map. Say in the Javadoc whether it is a fresh copy or a read-only view.
- A nested `Arrayable` value is returned as it is. The caller converts it; the implementation does
  not.
- Do not implement `Arrayable` on a list-shaped type. A `java.util.List` is already plain list data.
- `Arrayable` has no `toArray()` or `toList()`. "Array" in the name means plain data, not a Java
  array; `toMap()` is the only form.
- `Map.of` and `Map.copyOf` reject `null` values. When a value can be `null`, build a
  `LinkedHashMap` and return it as is or through `Collections.unmodifiableMap`.
- The package has no runtime dependency. Add it yourself only when your own code implements or
  reads a contract.
- Calling `System.exit` inside a kernel. The kernel returns a status; only the entry code exits, after `terminate`.
- Printing to standard output from a command. Write to the `output` and `errors` writers the
  command receives.
- Copying a JSON library's exception message into a `DiwanContractsJsonEncodingException`.
- Putting row values or user data in an error's context.
- Reusing a shipped error code for another meaning. Add a new code instead.
- Catching `RuntimeException` instead of `DiwanException`. Catch `DiwanException` so other failures
  are not hidden.

Docs: `docs/en/contracts/getting-started.md` and `docs/en/contracts/arrayable.md` in
https://github.com/diwan-dev/diwan-docs
