---
name: diwan-contracts-usage
description: Uses Diwan Contracts (org.aristonis:diwan-contracts) in Java, Kotlin or Android. Use when adding the dependency, implementing or reading Arrayable and toMap(); ConfigSource, ConfigRepository, ConfigKeys, ConfigFile, ConfigValues.copyTree, typed reads such as getInt and getStringList, snapshot, or DiwanContractsConfigException; ValidationRule, TypeRule, FieldAwareRule, FieldValues, ValidatesWhenResolved, Validator, Factory.make, ValidationErrors or UncompromisedVerifier; MessageBag or MessageProvider; Jsonable, toJson, JsonEncoder or a JSON_* code; ConsoleKernel, call, handle, terminate or commandNames; catching DiwanException, reading ErrorCode or ErrorKind, defining a package's error codes or pinning them with ErrorCodePin; or testing an implementation with ConfigSourceContract, ConfigRepositoryContract, ConfigFileContract, ValidatorContract, UncompromisedVerifierContract, MessageBagContract, JsonEncoderContract, JsonableContract or KernelContract.
---

# Use Diwan Contracts

`Arrayable<K, V>` (package `org.aristonis.diwan.contracts.support`) is an object that turns itself
into plain data with one method, `Map<K, V> toMap()`.

## Reference files

Read this file first. Open a reference file only when the task matches its row.

| File | Read it when |
|---|---|
| [`references/config.md`](references/config.md) | Reading or implementing `ConfigSource` or `ConfigRepository`, typed and list reads, `ConfigKeys`, `ConfigValues`, `snapshot`, writing a `ConfigFile`, the config test kits. |
| [`references/validation.md`](references/validation.md) | Writing a `ValidationRule`, `TypeRule` or `FieldAwareRule`, running a `Validator` from a `Factory`, reading `ValidationErrors`, `UncompromisedVerifier`, the validator and verifier kits. |
| [`references/message-bag.md`](references/message-bag.md) | Using or testing a `MessageBag` or `MessageProvider`. |
| [`references/json.md`](references/json.md) | `Jsonable`, `toJson()`, writing a `JsonEncoder` adapter, `JSON_*` codes, the JSON test kits. |
| [`references/console.md`](references/console.md) | Implementing or calling a `ConsoleKernel`, the command-line entry, `KernelContract`. |
| [`references/errors.md`](references/errors.md) | Catching `DiwanException`, error kinds, `UNKNOWN`, defining a package's codes, `ErrorCodePin`. |

## Steps

1. Add the dependency `org.aristonis:diwan-contracts:0.4.0`. Gradle (Kotlin DSL):

   ```kotlin
   implementation("org.aristonis:diwan-contracts:0.4.0")
   ```

   The error-code base (`DiwanException`) needs version 0.2.0 or later; the config package
   and the test kit need 0.3.0 or later; the validation package, `MessageBag` and the console package (`ConsoleKernel`)
   need 0.4.0 or later.

2. On the module path, require the module in `module-info.java`. On the class path nothing else is
   needed.

   ```java
   module com.example.app {
       requires org.aristonis.diwan.contracts;
   }
   ```

3. Import each type from the package it lives in (all under `org.aristonis.diwan.contracts`):

| Package | Public types |
|---|---|
| `support` | `Arrayable`, `Jsonable`, `JsonEncoder`, `MessageBag`, `MessageProvider`, `DiwanContractsJsonEncodingException`, `DiwanContractsMessageBagException` |
| `support.exception` | `DiwanContractsMessageEmptyException`, the five `DiwanContractsJson...Exception` classes |
| `config` | `ConfigSource`, `ConfigRepository`, `ConfigKeys`, `ConfigValues`, `ConfigFile`, `DiwanContractsConfigException` |
| `config.exception` | one class per `CONFIG_*` code |
| `validation` | `ValidationRule`, `TypeRule`, `FieldAwareRule`, `FieldValues`, `Failures`, `Validator`, `Factory`, `ValidationErrors`, `FieldErrors`, `ValidationError`, `ValidatesWhenResolved`, `UncompromisedVerifier`, `DiwanContractsValidationException` |
| `validation.exception` | one class per `VALIDATION_*` code |
| `console` | `ConsoleKernel` |
| `error` | `DiwanException`, `DiwanContractsException`, `ErrorCode`, `ErrorKind`, `DiwanCoreErrorCode`, `DiwanContractsErrorCode` |
| `testing` (artifact `diwan-contracts-testing`) | `ContractCheck` |
| `testing.config` | `ConfigSourceContract`, `ConfigRepositoryContract`, `ConfigFileContract` |
| `testing.validation` | `ValidatorContract`, `UncompromisedVerifierContract`, `VerifierSource` |
| `testing.support` | `MessageBagContract`, `JsonEncoderContract`, `JsonableContract` |
| `testing.console` | `KernelContract`, `KernelFixture`, `KitCommand` |
| `testing.error` | `ErrorCodePin` |

4. Implement `Arrayable` and return the object's data from `toMap()`.
5. To read an `Arrayable`, call `toMap()` and convert nested `Arrayable` values yourself.
6. For any other topic, open the matching file in the Reference files table. Catch `DiwanException`
   to catch every Diwan package error.

## Implement Arrayable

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

## Read an Arrayable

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

## Error codes

Every code is read with `errorCode().code()`: `diwan.contracts.<NAME>`, and `diwan.core.UNKNOWN`.

| Code | Kind | Context keys | When | What to do |
|---|---|---|---|---|
| `CONFIG_KEY_MISSING` | `CONFIG` | `key` | `require` found no value | set the key |
| `CONFIG_VALUE_INVALID` | `CONFIG` | `key`, `type` | the stored text does not fit the asked type | fix the value |
| `CONFIG_NOT_A_LIST` | `CONFIG` | `key` | the key does not hold a well-formed list | fix the setting |
| `CONFIG_SET_CONFLICT` | `CONFIG` | `key` | a write puts a key below a single value or a stored `null`, or uses a bad list index | write another key or index |
| `CONFIG_UNSUPPORTED_TYPE` | `USAGE` | `type` | the asked class is not supported | ask for a supported type |
| `CONFIG_UNSUPPORTED_VALUE` | `USAGE` | `key`, `type` | a value outside the accepted forms | pass an accepted form |
| `CONFIG_KEY_TOO_DEEP` | `USAGE` | `depth`, `limit` | a key, prefix or tree is deeper than `maxKeyDepth()` | use a shorter key |
| `CONFIG_KEY_MALFORMED` | `USAGE` | `key` | the key or prefix is empty or has an empty segment | fix the key |
| `CONFIG_KEYS_CLASH` | `USAGE` | `key`, `otherKey` | two keys of one `setAll` map lie on one path | pass one of them |
| `CONFIG_ENUM_AMBIGUOUS` | `USAGE` | `type` | two enum constants differ only by case | rename one |
| `CONFIG_ENUM_UNAVAILABLE` | `CONFIG` | `type` | `values()` of the enum was removed by a shrinker | keep `values()` |
| `VALIDATION_FAILED` | `DATA` | `fieldCount`, `errorCount` | a rule failed in `validate()`, `validated()` or `validateResolved()` | show the errors to the user |
| `VALIDATION_ALREADY_RUN` | `USAGE` | none | `sometimes`, `after` or `stopOnFirstFailure` after the run started | call them first |
| `VALIDATION_RUN_IN_PROGRESS` | `USAGE` | none | a result method called from inside a rule, or after a `VirtualMachineError` | do not call it there; use a new validator |
| `VALIDATION_TYPE_RULE_DUPLICATE` | `USAGE` | none | two type rules in one rule list | keep one |
| `VALIDATION_RULE_MISPLACED` | `USAGE` | `rule` | a rule cannot work where it was put | move or fix the rule |
| `VALIDATION_VERIFIER_UNAVAILABLE` | `TRANSIENT` | none | a verifier got no answer | retry later |
| `MESSAGE_EMPTY` | `USAGE` | `key` | an empty message was added or reported | pass a non-empty message |
| `JSON_UNSUPPORTED_TYPE` | `USAGE` | `type` | a type outside the value model | convert the value |
| `JSON_NOT_FINITE` | `USAGE` | none | NaN or infinite number | pass a finite number |
| `JSON_KEY_NOT_STRING` | `USAGE` | `type` | a map key is `null` or not a `String` | use `String` keys |
| `JSON_TOO_DEEP` | `USAGE` | `depth`, `limit` | nesting deeper than `maxDepth()` | flatten the value or raise the limit |
| `JSON_INVALID_TEXT` | `USAGE` | none | a lone or reversed UTF-16 surrogate | fix the text |
| `diwan.core.UNKNOWN` | `INTERNAL` | `causeType` | an outside failure with no code | read the cause locally and report it |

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
- Catching `RuntimeException` instead of `DiwanException`.
- Putting row values or user data in an error's context, or reusing a shipped error code.

Docs: `docs/en/contracts/` in https://github.com/diwan-dev/diwan-docs (`getting-started.md`,
`arrayable.md`, `errors.md`, `config.md`, `validation.md`, `message-bag.md`, `json.md`, `console.md`).
