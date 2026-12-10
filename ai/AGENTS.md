# Diwan Contracts rules

Diwan Contracts (`org.aristonis:diwan-contracts`) is a set of shared Java interfaces and error
types that the Diwan libraries implement and accept. It has no runtime dependency. It runs on
Java 17 or later and on Android 9 (API 28) or later. Version 0.1.0 has one contract,
`Arrayable<K, V>`. Version 0.2.0 adds the error package.

## Entry point

`org.aristonis.diwan.contracts.support.Arrayable<K, V>` has one method, `Map<K, V> toMap()`. A
class implements it to give its data as keys and values. Code that accepts an `Arrayable` calls
`toMap()` and converts nested values itself. On the module path, add
`requires org.aristonis.diwan.contracts;` to `module-info.java`.

## Error entry point

`org.aristonis.diwan.contracts.error.DiwanException` is the abstract base of every Diwan package
error. Catch it to handle any Diwan error. Read `errorCode().code()` for the stable code,
`errorCode().kind()` for the `ErrorKind`, and `context()` for the read-only values that describe
the error. This entry point needs version 0.2.0 or later.

## Rules

Always:

- Return a non-null map from `toMap()`. An object with no data returns an empty map.
- Keep every key non-null. Values may be `null`.
- Document whether the returned map is a fresh copy or a read-only view of the object's state.
- Return a nested `Arrayable` value as it is. The caller converts it.
- Build the map with a `LinkedHashMap` (wrapped read-only if needed) when a value can be `null`.
  `Map.of` and `Map.copyOf` reject `null` values.
- Catch `DiwanException` for a Diwan error, not `RuntimeException`.

Never:

- Modify a map you got from `toMap()`.
- Return `null` from `toMap()`.
- Implement `Arrayable` on a list-shaped type. A `java.util.List` is already plain list data.
- Call or expect `toArray()` or `toList()` on an `Arrayable`. The contract has only `toMap()`;
  "Array" in the name means plain data, not a Java array.
- Put row values or user data in an error's context.
- Change or reuse a shipped error code. Add a new code instead.
- Return or log `originalMessage()`. It can hold row values or personal data, so use it for local
  debugging only.

## Docs

- Guides: `docs/en/contracts/` in https://github.com/diwan-dev/diwan-docs (getting started and
  `arrayable.md`).
- Source and issues: https://github.com/diwan-dev/diwan-contracts (public).
- Skills: the `skills/` folder next to this file.
