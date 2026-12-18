// --- about start ---
// desc: The one place where the kit changes the JVM default locale, and the skip-list helper.
// outline: KitLocale, with, without
// --- about end ---
package org.aristonis.diwan.contracts.testing.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.aristonis.diwan.contracts.testing.ContractCheck;

/**
 * The locale helper of the kit: it runs a body under another default locale and restores every
 * default afterwards, and it drops the checks that change the locale from a list of checks.
 *
 * <p>This is the only kit file that changes the JVM default locale. The default locale belongs to
 * the whole process, so a body run through this class must not run in parallel with tests that
 * depend on the default locale.
 *
 * <p>Thread safety: this class holds no state, but the default locale it changes is shared by the
 * whole process; call it from one thread at a time.
 */
public final class KitLocale {

    private KitLocale() {}

    /**
     * Runs a body with another default locale and restores all the saved defaults in a
     * {@code finally} block.
     *
     * @param locale the default locale to set while the body runs; not null
     * @param body the body to run; not null
     * @throws NullPointerException if {@code locale} or {@code body} is {@code null}
     */
    public static void with(Locale locale, Runnable body) {
        Objects.requireNonNull(locale, "locale");
        Objects.requireNonNull(body, "body");
        Locale saved = Locale.getDefault();
        Locale savedDisplay = Locale.getDefault(Locale.Category.DISPLAY);
        Locale savedFormat = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(locale);
            body.run();
        } finally {
            Locale.setDefault(saved);
            Locale.setDefault(Locale.Category.DISPLAY, savedDisplay);
            Locale.setDefault(Locale.Category.FORMAT, savedFormat);
        }
    }

    /**
     * Drops the checks with the given names from a list of checks.
     *
     * @param checks the checks to filter; not null
     * @param names the names of the checks to drop; not null
     * @return a new list in the same order without the named checks; never null
     * @throws NullPointerException if {@code checks} or {@code names} is {@code null}
     */
    public static List<ContractCheck> without(List<ContractCheck> checks, Set<String> names) {
        Objects.requireNonNull(checks, "checks");
        Objects.requireNonNull(names, "names");
        List<ContractCheck> kept = new ArrayList<>();
        for (ContractCheck check : checks) {
            if (!names.contains(check.name())) {
                kept.add(check);
            }
        }
        return kept;
    }
}
