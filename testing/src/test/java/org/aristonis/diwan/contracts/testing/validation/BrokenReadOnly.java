// --- about start ---
// desc: Test-only broken validators with a leak in the exception chain or a half read-only result.
// outline: BrokenReadOnly, cases, LeaksThroughCause, LeaksThroughSuppressed, WritableEntries,
// EntryWritableMap, SortMutates, SortableList, MutableNested
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.AbstractList;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.aristonis.diwan.contracts.validation.ReferenceValidator;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;

/**
 * Broken variants of the reference validator whose defect hides in a part of a result the checks
 * must still reach: the input value inside the cause or a suppressed exception of the
 * {@code DiwanContractsValidationFailedException}, a map whose {@code put} throws while its
 * entries stay writable, a list whose {@code set} throws while {@code sort} still changes it, and
 * a read-only top map over a nested list that can be changed.
 *
 * <p>Each variant is a nested subclass of {@link ReferenceValidator} that overrides
 * {@code validated()} or {@code failed()} and is built through a {@link ReferenceFactory}. The
 * exception has a fixed context, so no variant can carry the input there.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenReadOnly {

    private BrokenReadOnly() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Factory>> cases() {
        List<BrokenCase<Factory>> cases = new ArrayList<>();
        cases.add(
                new BrokenCase<>(
                        "LeaksThroughCause",
                        new ReferenceFactory(LeaksThroughCause::new),
                        "validator.leak.fullTraceAndFieldPath"));
        cases.add(
                new BrokenCase<>(
                        "LeaksThroughSuppressed",
                        new ReferenceFactory(LeaksThroughSuppressed::new),
                        "validator.leak.fullTraceAndFieldPath"));
        cases.add(
                new BrokenCase<>(
                        "WritableEntries",
                        new ReferenceFactory(WritableEntries::new),
                        "validator.readOnly.validatedAndFailed",
                        "validator.validated.onlyOwnRuleKeys"));
        cases.add(
                new BrokenCase<>(
                        "SortMutates",
                        new ReferenceFactory(SortMutates::new),
                        "validator.readOnly.validatedAndFailed"));
        cases.add(
                new BrokenCase<>(
                        "MutableNested",
                        new ReferenceFactory(MutableNested::new),
                        "validator.readOnly.validatedAndFailed"));
        return cases;
    }

    private static String inputsOf(ValidationErrors errors) {
        StringBuilder text = new StringBuilder("rejected input");
        for (ValidationError error : errors.all()) {
            text.append(' ').append(error.input());
        }
        return text.toString();
    }

    /** Puts the input values of the failed fields into the cause of the thrown exception. */
    private static final class LeaksThroughCause extends ReferenceValidator {

        LeaksThroughCause(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, Object> validated() {
            try {
                return super.validated();
            } catch (DiwanContractsValidationFailedException failure) {
                failure.initCause(new IllegalStateException(inputsOf(failure.errors())));
                throw failure;
            }
        }
    }

    /** Puts the input values of the failed fields into a suppressed exception of the error. */
    private static final class LeaksThroughSuppressed extends ReferenceValidator {

        LeaksThroughSuppressed(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, Object> validated() {
            try {
                return super.validated();
            } catch (DiwanContractsValidationFailedException failure) {
                failure.addSuppressed(new IllegalStateException(inputsOf(failure.errors())));
                throw failure;
            }
        }
    }

    /** Returns a map whose {@code put} throws but whose entries accept {@code setValue}. */
    private static final class WritableEntries extends ReferenceValidator {

        WritableEntries(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, Object> validated() {
            return new EntryWritableMap(new LinkedHashMap<>(super.validated()));
        }
    }

    /** A map that rejects {@code put} and removal but hands out entries that can be written. */
    private static final class EntryWritableMap extends AbstractMap<String, Object> {

        private final Map<String, Object> backing;

        EntryWritableMap(Map<String, Object> backing) {
            this.backing = backing;
        }

        @Override
        public Set<Map.Entry<String, Object>> entrySet() {
            return Collections.unmodifiableSet(backing.entrySet());
        }
    }

    /** Lists the failed rules in lists whose {@code set} throws but whose {@code sort} works. */
    private static final class SortMutates extends ReferenceValidator {

        SortMutates(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, List<ValidationRule>> failed() {
            Map<String, List<ValidationRule>> copy = new LinkedHashMap<>();
            for (Map.Entry<String, List<ValidationRule>> entry : super.failed().entrySet()) {
                copy.put(entry.getKey(), new SortableList(entry.getValue()));
            }
            return Collections.unmodifiableMap(copy);
        }
    }

    /** A list that rejects every change except {@code sort}, which reorders its own content. */
    private static final class SortableList extends AbstractList<ValidationRule> {

        private final List<ValidationRule> backing;

        SortableList(List<ValidationRule> source) {
            this.backing = new ArrayList<>(source);
        }

        @Override
        public ValidationRule get(int index) {
            return backing.get(index);
        }

        @Override
        public int size() {
            return backing.size();
        }

        @Override
        public void sort(Comparator<? super ValidationRule> order) {
            backing.sort(order);
        }
    }

    /** Returns a read-only top map and read-only nested maps over lists that can be changed. */
    private static final class MutableNested extends ReferenceValidator {

        MutableNested(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, Object> validated() {
            return asMap(super.validated());
        }

        private static Map<String, Object> asMap(Map<?, ?> source) {
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : source.entrySet()) {
                copy.put((String) entry.getKey(), loosen(entry.getValue()));
            }
            return Collections.unmodifiableMap(copy);
        }

        private static Object loosen(Object value) {
            if (value instanceof Map<?, ?>) {
                return asMap((Map<?, ?>) value);
            }
            if (value instanceof List<?>) {
                List<Object> copy = new ArrayList<>();
                for (Object element : (List<?>) value) {
                    copy.add(loosen(element));
                }
                return copy;
            }
            return value;
        }
    }
}
