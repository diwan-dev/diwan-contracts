# Configuration (ConfigSource, ConfigRepository, ConfigFile)

Read, implement, define and test configuration with package `org.aristonis.diwan.contracts.config`.

## Contents

- Read config
- Implement a source
- Read a branch
- Implement a repository
- Write a ConfigFile
- Run the kit
- Errors
- Pitfalls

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

public final class AppSettings {

    enum LogLevel { INFO, DEBUG }

    public static void read(ConfigSource source) {
        int port = source.getInt("db.port").orElse(5432);
        String host = source.require("db.host");
        Duration timeout = source.getDuration("db.timeout").orElse(Duration.ofSeconds(30));
        LogLevel level = source.getEnum("app.log", LogLevel.class).orElse(LogLevel.INFO);
        List<String> servers = source.getStringList("app.servers");
    }
}
```

Kotlin:

```kotlin
import java.time.Duration
import org.aristonis.diwan.contracts.config.ConfigSource

enum class LogLevel { INFO, DEBUG }

fun readSettings(source: ConfigSource) {
    val port: Int = source.getInt("db.port").orElse(5432)
    val host: String = source.require("db.host")
    val timeout: Duration = source.getDuration("db.timeout").orElse(Duration.ofSeconds(30))
    val level: LogLevel = source.getEnum("app.log", LogLevel::class.java).orElse(LogLevel.INFO)
    val servers: List<String> = source.getStringList("app.servers")
}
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
change while other threads read it. Write ten methods: `get`, `keys`, `snapshot`, `getStringList`, `has`,
`set`, `setAll`, `prepend`, `push` and `toMap`. The writes have no default. Reads and writes are safe across
threads, each write takes effect as a whole, and a failed write changes nothing. A snapshot of a
repository is a read-only `ConfigSource`, never a repository, and reads one consistent state. A repository
never overrides `prefix()`.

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
    // get, keys, snapshot, getStringList, has, set, setAll, prepend, push, toMap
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
import org.aristonis.diwan.contracts.config.ConfigFile
import org.aristonis.diwan.contracts.config.ConfigSource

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

## Errors

A config failure is a `DiwanContractsConfigException` (abstract, a `DiwanException`), one public
final class per code in `org.aristonis.diwan.contracts.config.exception`. Its codes have the
namespace `diwan.contracts`; the full table with kinds and context keys is in `SKILL.md`.

- Kind `CONFIG` (fix the settings): `CONFIG_KEY_MISSING`, `CONFIG_VALUE_INVALID`,
  `CONFIG_NOT_A_LIST`, `CONFIG_SET_CONFLICT`, `CONFIG_ENUM_UNAVAILABLE`.
- Kind `USAGE` (fix the code): `CONFIG_UNSUPPORTED_TYPE`, `CONFIG_UNSUPPORTED_VALUE`,
  `CONFIG_KEY_MALFORMED`, `CONFIG_KEY_TOO_DEEP`, `CONFIG_KEYS_CLASH`, `CONFIG_ENUM_AMBIGUOUS`.

Errors are value-free: the message and the context name the key and the type, never the stored
text, and there is no cause.

## Pitfalls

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
