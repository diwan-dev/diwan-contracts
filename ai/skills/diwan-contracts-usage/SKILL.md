---
name: diwan-contracts-usage
description: Add Diwan Contracts to a project, implement the Arrayable contract on a class, read an Arrayable and convert nested values, read configuration through ConfigSource or ConfigRepository with typed reads (getInt, getEnum, getDuration, getStringList), implement a config source or repository, run the config test kit, catch DiwanException, read an error code or kind, or define a Diwan package's error codes. Use when code mentions Arrayable or toMap(), ConfigSource, ConfigRepository, ConfigKeys, ConfigException, ConfigSourceContract, ConfigRepositoryContract or a config test kit, or when a Diwan library asks for an Arrayable or a config source, or when code catches DiwanException, reads an ErrorCode or ErrorKind, or a Diwan package defines its error codes.
---

# Use Diwan Contracts

`Arrayable<K, V>` (package `org.aristonis.diwan.contracts.support`) is an object that turns itself
into plain data with one method, `Map<K, V> toMap()`.

## Steps

1. Add the dependency `org.aristonis:diwan-contracts:0.2.0`. Gradle (Kotlin DSL):

   ```kotlin
   implementation("org.aristonis:diwan-contracts:0.2.0")
   ```

   The error-code base in the `## Errors` section needs version 0.2.0 or later.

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
        return Map.of("x", x, "y", y);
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
    if (value instanceof Arrayable<?, ?> arrayable) {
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
`ConfigException` when the key is missing.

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

Write only `get(String)` and `keys(String)`. Call `ConfigKeys.requireKey(key)` in `get` and
`ConfigKeys.requirePrefix(prefix)` in `keys` first, so a malformed key is one error everywhere. Never
return `null`: a missing value is `Optional.empty()` and no children is an empty set.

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

    public MapSource(Map<String, String> values) {
        this.values = new LinkedHashMap<>(values);
    }

    @Override
    public Optional<String> get(String key) {
        ConfigKeys.requireKey(key);
        return Optional.ofNullable(values.get(key));
    }

    @Override
    public Set<String> keys(String prefix) {
        ConfigKeys.requirePrefix(prefix);
        String start = prefix.isEmpty() ? "" : prefix + ".";
        Set<String> names = new TreeSet<>();
        for (String full : values.keySet()) {
            if (full.startsWith(start)) {
                String rest = full.substring(start.length());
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

class MapSource(values: Map<String, String?>) : ConfigSource {
    private val values: Map<String, String?> = LinkedHashMap(values)

    override fun get(key: String): Optional<String> {
        ConfigKeys.requireKey(key)
        return Optional.ofNullable(values[key])
    }

    override fun keys(prefix: String): Set<String> {
        ConfigKeys.requirePrefix(prefix)
        val start = if (prefix.isEmpty()) "" else "$prefix."
        val names = TreeSet<String>()
        for (full in values.keys) {
            if (full.startsWith(start)) {
                names.add(full.substring(start.length).substringBefore('.'))
            }
        }
        return Collections.unmodifiableSet(names)
    }
}
```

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
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.config.ConfigRepository;

public final class AppConfig implements ConfigRepository {
    // get, keys, getStringList, has, set, setAll, prepend, push, toMap
}

ConfigRepository repository = new AppConfig();
repository.set("app.name", "Billing");
repository.set("app.servers", List.of("a", "b"));
repository.push("app.servers", "c");
repository.setAll(Map.of("db.host", "localhost", "db.port", 5432));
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

## Run the kit

The test kit classes `ConfigSourceContract` and `ConfigRepositoryContract` (package
`org.aristonis.diwan.contracts.testing`) check that a source or a repository follows every rule.
A source kit takes a factory: a function from a flat `Map<String, String>` (a `null` value is a
stored null) to a new source. A repository kit takes a `Supplier` with no arguments that returns a
fresh empty repository; the kit fills it with `setAll` using flat dot keys and text values, so the
repository must accept that. Call `verifyAll()`. It runs every check and reports all failures in
one `AssertionError`.

The kit is the separate artifact `org.aristonis:diwan-contracts-testing`. Gradle (Kotlin DSL):

```kotlin
testImplementation("org.aristonis:diwan-contracts-testing:VERSION")
```

Maven:

```xml
<dependency>
    <groupId>org.aristonis</groupId>
    <artifactId>diwan-contracts-testing</artifactId>
    <version>VERSION</version>
    <scope>test</scope>
</dependency>
```

It adds no third-party dependency.

Java:

```java
import org.aristonis.diwan.contracts.testing.ConfigSourceContract;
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
import org.aristonis.diwan.contracts.testing.ConfigSourceContract
import org.junit.jupiter.api.Test

class MapSourceTest {
    @Test
    fun followsTheSourceContract() {
        ConfigSourceContract { values -> MapSource(values) }.verifyAll()
    }
}
```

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

## Config rules

- The accepted value forms are strict and may grow. A form rejected today may be accepted later,
  never the other way round. Do not rely on a rejection.
- A stored `null` reads as empty in every read, never as the text `null` and never as an error.
  `has(key)` is still `true` for it.
- A list is its indexed children: `servers.0`, `servers.1`. It is never one comma-separated text.
  The list key's own text is empty.
- `Duration` is ISO-8601 text only, in capitals, such as `PT30S`. `30s` and `30` are rejected.
- `getDouble` is approximate. For an exact decimal, read the `String` and convert it yourself.
- Errors never carry a configuration value: a `ConfigException` holds keys and type names only.
- Check keys with `ConfigKeys`, never by hand. A key is never a flat literal with dots; it is walked
  one segment at a time, and an empty segment is rejected.
- Under R8 or ProGuard, keep `values()` of every enum read with `getEnum`, or the read fails with
  `CONFIG_ENUM_UNAVAILABLE`.
- `set` and `setAll` copy the caller's list. `setAll` is all or nothing.
- A source that can change must override `getStringList` to read one snapshot.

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
- Never change a shipped code. Its name, kind and context keys stay the same. Pin each shipped code,
  its kind and its keys in a test.
- Throw `UNKNOWN` only for an outside failure the package has no code for. Always pass the cause.

## Pitfalls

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
- Putting row values or user data in an error's context.
- Reusing a shipped error code for another meaning. Add a new code instead.
- Catching `RuntimeException` instead of `DiwanException`. Catch `DiwanException` so other failures
  are not hidden.

Docs: `docs/en/contracts/getting-started.md` and `docs/en/contracts/arrayable.md` in
https://github.com/diwan-dev/diwan-docs
