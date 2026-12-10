---
name: diwan-contracts-usage
description: Add Diwan Contracts to a project, implement the Arrayable contract on a class, read an Arrayable and convert nested values, catch DiwanException, read an error code or kind, or define a Diwan package's error codes. Use when code mentions Arrayable or toMap(), or when a Diwan library asks for an Arrayable, or when code catches DiwanException, reads an ErrorCode or ErrorKind, or a Diwan package defines its error codes.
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
