# Console (ConsoleKernel)

`ConsoleKernel` (package `org.aristonis.diwan.contracts.console`) runs commands by name for one
application. The contracts jar has only the interface: you write the kernel, and every caller gets the
same rules.

## Contents

- Rules of a kernel
- Call it and write the entry
- Errors
- Test your kernel
- Pitfalls

## Rules of a kernel

A kernel implements `handle(arguments, output, errors)` and
`call(name, arguments, output, errors)`. `handle(arguments, output)` and
`call(name, arguments, output)` are default methods that pass their writer as both. There is no need to
override them; an override keeps the result of the default.

Rules an implementation follows, in short:

- Lookup is exact: case-sensitive, not trimmed, not abbreviated, never a pattern.
- Arguments are a `List<String>`. In `handle` the first token is the command name; an empty list runs
  the implementation's documented default command. In `call` the name is a separate parameter and the
  list holds only the tokens after it (`List.of()` for none).
- A null command, list, element or writer throws `NullPointerException` before anything starts.
- The command gets both writers of the caller: its result goes to `output`, warnings and errors go
  to `errors`. The kernel writes the text of a run nowhere else.
- The kernel flushes both writers before it returns, also on failure and when an `Error` propagates.
  It closes and stores neither, and `PrintWriter.checkError` does not change the status.
- Both may be the same writer. Between two different writers no order is promised.
- Status is 0 to 255 and 0 means success only. A failure the kernel reports is 1. A command status
  outside 0 to 255 is reported as 1, never clamped.
- `handle` turns any `Exception` into status 1 and writes one line free of the arguments after the
  command word to `errors`, with line breaks in the message written as spaces; an `Error` propagates. `call` writes no line, because it throws: it
  passes a `DiwanException` unchanged and wraps any other `Exception` as
  `DiwanCoreErrorCode.UNKNOWN` with `causeType` and the cause kept. The kept cause is yours to log;
  the kernel never writes it. An `InterruptedException` sets the thread's interrupt flag again first.
- No error text and no text the kernel writes holds an argument after the command word.
- The kernel is thread-safe and keeps no per-call data in a field.

## Call it and write the entry

Run a command from code. `call` is not followed by `terminate`:

```java
import java.io.PrintWriter;
import java.util.List;
import org.aristonis.diwan.contracts.console.ConsoleKernel;

public final class YearReport {

    public static int run(ConsoleKernel kernel, PrintWriter output, PrintWriter errors) {
        return kernel.call("report", List.of("--year", "2026"), output, errors);
    }
}
```

The command-line entry calls `handle`, then `terminate` in a `finally` block, then exits with the
status. Start the status at 1, so an `Error` that leaves `handle` still gives `terminate` a status;
after such an `Error` the entry lets it go on after `terminate`. `terminate` takes no writer:

```java
import java.io.PrintWriter;
import java.util.List;
import org.aristonis.diwan.contracts.console.ConsoleKernel;

public final class Entry {

    // Call this from main with your kernel and List.of(args).
    public static void run(ConsoleKernel kernel, List<String> arguments) {
        PrintWriter output = new PrintWriter(System.out);
        PrintWriter errors = new PrintWriter(System.err);
        int status = 1;
        try {
            status = kernel.handle(arguments, output, errors);
        } finally {
            kernel.terminate(arguments, status);
        }
        System.exit(status);
    }
}
```

List the commands with `kernel.commandNames()`: every name `call` accepts, aliases included, in
`String.compareTo` order, as an unmodifiable snapshot. It runs bootstrap first.

## Errors

An unknown command makes `call` throw a `DiwanException` of kind `USAGE` and makes `handle` return 1
without throwing. The contract names no code for it: the implementing package owns the code and the
wording of the message, so match
on the kind, or on `errorCode().code()` when you need the exact case.

The nested-call limit is `maxCallDepth()`, never the constant `DEFAULT_MAX_CALL_DEPTH`; before
bootstrap it returns the default unless the implementation read its key when it was built. The
top-level call is level 1: a limit of n lets n levels run and level n+1 throws. A unit and its depth
belong to the thread that started them, so work handed to another thread is a new top-level call. A
call to `bootstrap`, `handle`, `call` or `commandNames` from the thread that runs bootstrap throws a
`USAGE` `DiwanException` at once (`handle` returns 1); when bootstrap fails, every waiting caller gets
the same failure. An
implementation may take another value from its own configuration key, read through `ConfigSource`; the
implementing package documents that key, not this contract. A value below 1 or not a number fails
bootstrap with kind `CONFIG`, with no fallback.

## Test your kernel

The testing artifact `org.aristonis:diwan-contracts-testing` (test scope, same version) has the
`KernelContract` kit. Pass it a factory that gets a `KernelFixture` and returns your kernel:

```java
new KernelContract(fixture -> {
    MyKernel kernel = new MyKernel();
    fixture.commands().forEach((name, command) ->
            kernel.register(name, (arguments, output, errors) -> {
                try {
                    return command.run(arguments, output, errors);
                } catch (RuntimeException | Error e) {
                    throw e;
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }));
    fixture.aliases().forEach(kernel::alias);
    kernel.setDefault(fixture.defaultCommand());
    kernel.onBootstrap(fixture::bootstrapStep);
    kernel.onEnd(fixture::endStep);
    return kernel;
}).verifyAll();
```

- The factory registers `fixture.commands()` under their names, `fixture.aliases()` as alternative
  names, and `fixture.defaultCommand()` as the command an empty argument list runs. It wires
  `fixture::bootstrapStep` into bootstrap and `fixture::endStep` into terminate.
- Register only the commands and aliases of the fixture, and turn off the commands your kernel
  brings itself, such as `list` and `help`: the kit expects `commandNames()` to hold exactly the
  registered names.
- The kit runs 60 checks, named `kernel.<group>.<rule>`. `verifyAll()` runs 59 of them and leaves
  out `kernel.locale.turkishLookup`, which sets the JVM default locale for the whole process. Run
  that check alone from `checks()`, never in parallel with locale-dependent tests.
- Each check builds its own kernels from the factory, a new kernel on every call, and a check may
  call the factory more than once. The factory must not bootstrap the kernel and must not run a
  command before it returns.
- `KitCommand.run` declares `throws Exception`. If your command interface does not declare it, adapt
  it as in the example: rethrow a `RuntimeException` or an `Error` as it is and wrap a checked
  `Exception`. If your interface declares `throws Exception`, `command::run` works. Pass the
  bootstrap step as `fixture::bootstrapStep`, never as `fixture.bootstrapStep()`.
- Clients call `KernelFixture` and do not implement it; members may be added later as default
  methods.
- The kit does not pin these rules, so your own tests must cover them:
  - A bad depth-limit value, which needs the package's own configuration key.
  - The kernel keeping no reference to the argument list or either writer after a call returns.
  - A change of the argument list by another thread during the copy.
  - Leaks inside the implementation, such as thread-locals and caches.
  - An `Exception` thrown by an end step is reported, and the other end steps still run after it.
  - A kernel whose waiting callers spin (stay `RUNNABLE`) instead of blocking: the bootstrap checks
    report it as not waiting.
  - The process exit and the platform entry, such as a `main` method.

## Pitfalls

- Calling `System.exit` inside a kernel. The kernel returns a status; only the entry code exits, after `terminate`.
- Printing to standard output from a command. Write to the `output` and `errors` writers the
  command receives.
