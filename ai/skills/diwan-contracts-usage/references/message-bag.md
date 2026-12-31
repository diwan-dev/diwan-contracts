# Message bag (MessageBag, MessageProvider)

Keep lists of messages under keys. Read this to fill, merge, read or test a bag.

## Message bag

`MessageBag` (package `org.aristonis.diwan.contracts.support`) keeps lists of messages under keys.
`Validator` gives one through `getMessageBag()` (it extends `MessageProvider`). Any type that
implements `MessageProvider` can be merged into a bag.

Java:

```java
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.validation.Validator;

public final class SignUpMessages {

    public static void collect(MessageBag bag, Validator validator) {
        bag.add("name", "Required.")
           .add("name", "Too short.")
           .merge(Collections.singletonMap("email", Collections.singletonList("Invalid.")))
           .merge(validator);

        boolean any = bag.has("name");
        Optional<String> first = bag.first("name");
        List<String> all = bag.get("name");
        Map<String, List<String>> matched = bag.matching("na*");
        bag.forget("name");
    }
}
```

Kotlin:

```kotlin
import java.util.Optional
import org.aristonis.diwan.contracts.support.MessageBag
import org.aristonis.diwan.contracts.validation.Validator

fun collect(bag: MessageBag, validator: Validator) {
    bag.add("name", "Required.")
        .add("name", "Too short.")
        .merge(mapOf("email" to listOf("Invalid.")))
        .merge(validator)

    val any: Boolean = bag.has("name")
    val first: Optional<String> = bag.first("name")
    val all: List<String> = bag.get("name")
    val matched: Map<String, List<String>> = bag.matching("na*")
    bag.forget("name")
}
```

`matching(pattern)` treats `*` as a wildcard and matches nothing else specially: a key equal to the
pattern text gets no priority, and a `*` inside a key is plain text. Use `get(key)` for one exact key.
`add` with an empty message throws `DiwanContractsMessageEmptyException` (code `MESSAGE_EMPTY`, kind `USAGE`, context
key `key`). Bag keys are not sanitized. To check your own bag, run the kit `MessageBagContract` in the
testing artifact with `verifyAll()`; its check names start with `bag.`.

## Errors

| Code | When |
|---|---|
| `MESSAGE_EMPTY` | `add` or `merge` is given an empty message (`DiwanContractsMessageEmptyException`, base `DiwanContractsMessageBagException`). |

## Pitfalls

- Bag keys are not sanitized. Encode them before you log them.
