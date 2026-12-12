# Diwan Contracts rules

Diwan Contracts (`org.aristonis:diwan-contracts`) is a set of shared Java interfaces and error
types that the Diwan libraries implement and accept. It has no runtime dependency. It runs on
Java 17 or later and on Android 9 (API 28) or later. It holds `Arrayable<K, V>`, the error
package (`DiwanException`, `ErrorKind`, the error codes) and the config package (`ConfigSource`,
`ConfigRepository`, `ConfigKeys`, `ConfigException`) with a test kit for config sources.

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
dependency and run `new ErrorCodePin(() -> MyCodesPinTest.class.getResourceAsStream("shipped-codes.txt"),
"shipped-codes.txt", MyErrorCode.class).verifyAll()`; the supplier opens the pin from the test's own
class and must return a new stream on every call.

## Config entry point

`org.aristonis.diwan.contracts.config.ConfigSource` is a read-only source of values addressed by
dot-separated keys such as `database.connections.main.host`. An implementer writes `get(String)`
(the stored text, or empty) and `keys(String)` (the child names one level below a prefix, in
natural string order); every other method is a default built on those two. A source built from flat keys keeps both a key's value and its child keys (`a` and `a.b`); a repository refuses that shape. Typed reads are
`getString`, `getInt`, `getLong`, `getDouble`, `getBoolean`, `getEnum`, `getDuration` and
`getStringList`, plus `require` for a text that must exist. `ConfigRepository` is a source that
can also change at run time (`set`, `setAll`, `prepend`, `push`, `has`, `toMap()`).
`ConfigKeys` holds the key and prefix checks. A list is stored as indexed children
(`key.0`, `key.1`, ...). To test your own source, add the artifact `org.aristonis:diwan-contracts-testing` (package
`org.aristonis.diwan.contracts.testing`) as a test dependency and run
`new ConfigSourceContract(MySource::new).verifyAll()`. For a repository run
`new ConfigRepositoryContract(MyRepository::new).verifyAll()` (the repository kit takes a
supplier of an empty repository). A repository calls `ConfigValues.copyForSet` or
`ConfigValues.checkElement` before its lock, and `ConfigValues.nativeText` for the text view.

## Rules

Always:

- Return a non-null map from `toMap()`. An object with no data returns an empty map.
- Keep every key non-null. Values may be `null`.
- Document whether the returned map is a fresh copy or a read-only view of the object's state.
- Return a nested `Arrayable` value as it is. The caller converts it.
- Build the map with a `LinkedHashMap` (wrapped read-only if needed) when a value can be `null`.
  `Map.of` and `Map.copyOf` reject `null` values.
- Catch `DiwanException` for a Diwan error, not `RuntimeException`.
- Call `ConfigKeys.requireKey` or `ConfigKeys.requirePrefix` first inside `get` and `keys` of a
  `ConfigSource`, so a bad key is one error everywhere.
- Read config through the named getters. From Kotlin call `getInt`, never
  `get(key, Int::class.java)`.
- Override `getStringList` in a source that can change, also one that wraps a repository, so one
  call reads one snapshot.
- Keep the `values()` method of every enum you read with `getEnum` when R8 shrinks the app. Without
  it `getEnum` fails with `CONFIG_ENUM_UNAVAILABLE`.
- Classify a config failure by `errorCode()` and `kind()`, never by its message.
- Read an exact decimal (money, rates) with `getString` and convert it yourself. `getDouble` is
  approximate.
- Treat a stored `null` as empty, the same as a missing key.
- Run `ConfigSourceContract.verifyAll()` against every `ConfigSource` you write, and `ConfigRepositoryContract.verifyAll()` against every `ConfigRepository`.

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
- Return or log `originalMessage()`. It can hold row values or personal data, so use it for local
  debugging only.

## Docs

- Guides: `docs/en/contracts/` in https://github.com/diwan-dev/diwan-docs (getting started and
  `arrayable.md`).
- Source and issues: https://github.com/diwan-dev/diwan-contracts (public).
- Skills: the `skills/` folder next to this file.
