# Errors (DiwanException, ErrorCode, ErrorCodePin)

The error base of every Diwan package, how a package defines its codes and how to pin them.

## Contents

- DiwanException
- Kinds
- UNKNOWN
- Pin the shipped error codes
- For package authors
- Pitfalls

## DiwanException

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

## Kinds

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

## UNKNOWN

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

## For package authors

- The contracts package has its own root, `DiwanContractsException`, and its own codes in
  `DiwanContractsErrorCode` (config, validation, message bag and JSON errors). Catch `DiwanException` to catch them with every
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
- Pin each shipped code with `ErrorCodePin` (see "Pin the shipped error codes" above). A new code goes
  at the end of the pin file.
- Throw `UNKNOWN` only for an outside failure the package has no code for. Always pass the cause.

## Pitfalls

- Putting row values or user data in an error's context.
- Reusing a shipped error code for another meaning. Add a new code instead.
- Catching `RuntimeException` instead of `DiwanException`. Catch `DiwanException` so other failures
  are not hidden.
