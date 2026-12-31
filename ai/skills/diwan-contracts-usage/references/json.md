# JSON (Jsonable, JsonEncoder)

`Jsonable` and `JsonEncoder` (package `org.aristonis.diwan.contracts.support`) let a Diwan library
write JSON without knowing your JSON library. The contracts jar has no JSON writer of its own.

## Contents

- Jsonable
- JsonEncoder
- Errors
- Write an adapter
- Test it
- Pitfalls

## Jsonable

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

## JsonEncoder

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

## Errors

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

## Write an adapter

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

## Test it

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

## Pitfalls

- Copying a JSON library's exception message into a `DiwanContractsJsonEncodingException`.
