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

## Install

Gradle (Kotlin DSL):

```kotlin
implementation("org.aristonis:diwan-contracts:0.3.0")
```

Maven:

```xml
<dependency>
  <groupId>org.aristonis</groupId>
  <artifactId>diwan-contracts</artifactId>
  <version>0.3.0</version>
</dependency>
```

## Contracts

### Arrayable

`Arrayable<K, V>` is an object that can turn itself into plain key and value data. Diwan libraries
use it to convert any Diwan object into a `Map` without knowing its class. "Array" in the name
means plain data, not a Java array: the contract has no `toArray()` or `toList()`, only `toMap()`.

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
error type. The config package needs version 0.3.0 or later. Each error carries a code such as `CONFIG_KEY_MISSING` and
names the key and the type, never the value.

The test kit is the separate artifact `org.aristonis:diwan-contracts-testing`, in the package
`org.aristonis.diwan.contracts.testing`. It holds `ConfigSourceContract`,
`ConfigRepositoryContract` (the repository kit takes a supplier of an empty repository) and
`ContractCheck`, and it is not part of the main JAR. Add it to the
test classpath in Gradle with:

```kotlin
testImplementation("org.aristonis:diwan-contracts-testing:0.3.0")
```

or in Maven with:

```xml
<dependency>
    <groupId>org.aristonis</groupId>
    <artifactId>diwan-contracts-testing</artifactId>
    <version>0.3.0</version>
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
