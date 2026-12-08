---
name: diwan-contracts-usage
description: Add Diwan Contracts to a project, implement the Arrayable contract on a class, or read an Arrayable and convert nested values. Use when code mentions Arrayable or toMap(), or when a Diwan library asks for an Arrayable.
---

# Use Diwan Contracts

`Arrayable<K, V>` (package `org.aristonis.diwan.contracts.support`) is an object that turns itself
into plain data with one method, `Map<K, V> toMap()`.

## Steps

1. Add the dependency `org.aristonis:diwan-contracts:0.1.0`. Until 0.1.0 is on Maven Central, run
   `./gradlew publishToMavenLocal` in the diwan-contracts repository, add `mavenLocal()` to the
   repositories, and use `0.1.0-SNAPSHOT`. Gradle (Kotlin DSL):

   ```kotlin
   implementation("org.aristonis:diwan-contracts:0.1.0")
   ```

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

## Pitfalls

- `toMap()` never returns `null`. An object with no data returns an empty map.
- Keys are never `null`. Values may be `null`.
- Do not modify the returned map. Say in the Javadoc whether it is a fresh copy or a read-only view.
- A nested `Arrayable` value is returned as it is. The caller converts it; the implementation does
  not.
- Do not implement `Arrayable` on a list-shaped type. A `java.util.List` is already plain list data.
- `Map.of` and `Map.copyOf` reject `null` values. When a value can be `null`, build a
  `LinkedHashMap` and return it as is or through `Collections.unmodifiableMap`.
- The package has no runtime dependency. Add it yourself only when your own code implements or
  reads a contract.

Docs: `docs/en/contracts/getting-started.md` and `docs/en/contracts/arrayable.md` in
https://github.com/diwan-dev/diwan-docs
