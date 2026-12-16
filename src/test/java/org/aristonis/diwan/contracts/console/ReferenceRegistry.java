// --- about start ---
// desc: Test-only reference lookup of a console kernel: resolves a command name or an alias
// exactly, and builds the sorted, read-only commandNames snapshot.
// outline: ReferenceRegistry, commandFor, commandNames, nameMatches, arrangeNames, snapshot
// --- about end ---
package org.aristonis.diwan.contracts.console;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.testing.KernelFixture;
import org.aristonis.diwan.contracts.testing.KitCommand;

/**
 * Test-only reference of how a console kernel finds a command by name or alias and lists the names.
 *
 * <p>A lookup is exact: a registered name matches an asked text only when
 * {@link String#equals(Object)} holds, with no trimming, case folding, prefix or pattern. A
 * command name is tried before an alias, so an alias never shadows a command.
 *
 * <p>The names of {@link #commandNames()} are sorted by {@link String#compareTo(String)}, which
 * puts {@code kit.10} before {@code kit.2} and upper case before lower case. The list is built
 * fresh on each call, so a name registered later is not in an earlier list.
 *
 * <p>Each step that a broken kernel could get wrong is package-private and not final, so a test
 * subclass overrides only that step. The default of every step is the correct behaviour.
 *
 * <p>Thread safety: holds only the fixture maps, which are unmodifiable; safe to share.
 */
class ReferenceRegistry {

    private final Map<String, KitCommand> commands;
    private final Map<String, String> aliases;

    /**
     * Creates a registry over the commands and aliases of a fixture.
     *
     * @param fixture the fixture the kit built for the kernel under test; never null
     */
    ReferenceRegistry(KernelFixture fixture) {
        this.commands = fixture.commands();
        this.aliases = fixture.aliases();
    }

    /**
     * Returns the kit command that a command name or an alias names.
     *
     * @param asked the command name the caller typed; never null
     * @return the kit command for the name or for the alias target, or null when nothing matches
     */
    KitCommand commandFor(String asked) {
        String name = nameFor(asked);
        return name == null ? null : commands.get(name);
    }

    /**
     * Returns the command name that an asked text resolves to, looking at command names first.
     *
     * @param asked the command name or alias the caller typed; never null
     * @return the registered command name, or null when neither a command nor an alias matches
     */
    private String nameFor(String asked) {
        String name = firstMatch(commands.keySet(), asked);
        if (name != null) {
            return name;
        }
        String alias = firstMatch(aliases.keySet(), asked);
        return alias == null ? null : aliases.get(alias);
    }

    /**
     * Returns the first registered text that matches the asked text.
     *
     * @param registered the registered names or aliases to try, in order; never null
     * @param asked the text the caller typed; never null
     * @return the first registered text for which {@link #nameMatches(String, String)} holds, or
     *         null when none does
     */
    private String firstMatch(Collection<String> registered, String asked) {
        for (String candidate : registered) {
            if (nameMatches(candidate, asked)) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * Returns the names that the kernel must list, sorted and read-only.
     *
     * @return a new unmodifiable list of the command names and the aliases, in
     *         {@link String#compareTo(String)} order; never null, and a new list on each call
     */
    List<String> commandNames() {
        List<String> names = new ArrayList<>(commands.keySet());
        names.addAll(aliases.keySet());
        arrangeNames(names);
        return snapshot(names);
    }

    /**
     * Returns whether a registered name is the asked text.
     *
     * @param registered the registered command name or alias; never null
     * @param asked the text the caller typed; may be null, which matches nothing
     * @return true only when {@code registered} equals {@code asked} exactly
     */
    boolean nameMatches(String registered, String asked) {
        return registered.equals(asked);
    }

    /**
     * Sorts the names in place by {@link String#compareTo(String)}.
     *
     * @param names the names to sort in place; never null
     */
    void arrangeNames(List<String> names) {
        Collections.sort(names);
    }

    /**
     * Returns the read-only view of a list that the registry built for one call.
     *
     * @param arranged the names in their final order; never null and not kept by the registry
     * @return an unmodifiable list over {@code arranged}; never null
     */
    List<String> snapshot(List<String> arranged) {
        return Collections.unmodifiableList(arranged);
    }
}
