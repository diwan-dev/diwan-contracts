// --- about start ---
// desc: Tests that only the Turkish-locale check changes the default locale and verifyAll skips
// it.
// outline: ConfigKitLocaleTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.LOCALE)
class ConfigKitLocaleTest {

    private static final String LOCALE_CHECK = "source.typed.enumTurkishLocale";
    private static final Locale SENTINEL = Locale.forLanguageTag("de-CH");

    /** Records the default locale each time the kit asks for a new source. */
    private static final class LocaleRecorder
            implements Function<Map<String, String>, InMemoryConfigSource> {
        private final Set<Locale> seen = new HashSet<>();

        @Override
        public InMemoryConfigSource apply(Map<String, String> entries) {
            seen.add(Locale.getDefault());
            return new InMemoryConfigSource(entries);
        }
    }

    @Test
    void everyCheckThatChangesTheDefaultLocaleIsOutOfVerifyAll() {
        Locale saved = Locale.getDefault();
        try {
            Locale.setDefault(SENTINEL);
            Set<String> changing = new HashSet<>();
            LocaleRecorder recorder = new LocaleRecorder();
            ConfigSourceContract kit = new ConfigSourceContract(recorder);
            for (ContractCheck check : kit.checks()) {
                recorder.seen.clear();
                check.run();
                if (!recorder.seen.equals(Collections.singleton(SENTINEL))
                        && !recorder.seen.isEmpty()) {
                    changing.add(check.name());
                }
            }
            assertEquals(Collections.singleton(LOCALE_CHECK), changing);

            recorder.seen.clear();
            kit.verifyAll();
            assertEquals(Collections.singleton(SENTINEL), recorder.seen);
            assertEquals(SENTINEL, Locale.getDefault());
        } finally {
            Locale.setDefault(saved);
        }
    }

    @Test
    void repositoryVerifyAllNeverSeesAnotherLocale() {
        Locale saved = Locale.getDefault();
        try {
            Locale.setDefault(SENTINEL);
            Set<Locale> seen = new HashSet<>();
            new ConfigRepositoryContract(() -> {
                seen.add(Locale.getDefault());
                return new InMemoryConfigRepository();
            }).verifyAll();
            assertEquals(Collections.singleton(SENTINEL), seen);
        } finally {
            Locale.setDefault(saved);
        }
    }

    @Test
    void bothKitsListTheLocaleCheck() {
        List<ContractCheck> source = new ConfigSourceContract(InMemoryConfigSource::new).checks();
        List<ContractCheck> repository =
                new ConfigRepositoryContract(InMemoryConfigRepository::new).checks();
        assertTrue(source.stream().anyMatch(c -> c.name().equals(LOCALE_CHECK)));
        assertTrue(repository.stream().anyMatch(c -> c.name().equals(LOCALE_CHECK)));
    }
}
