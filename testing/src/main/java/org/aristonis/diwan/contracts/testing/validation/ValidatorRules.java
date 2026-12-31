// --- about start ---
// desc: The sample validation rules the validator checks run, each with a fixed behaviour;
//   the failing rule takes pairs with or without an attribute, and the casting rule is a type
//   rule; the marking rule is a type rule that casts every value to a fixed marker; the
//   reporting rules run a given report against their sink, and the asking rule reads a cast; the
//   twin rules are distinct objects that are equal.
// outline: ValidatorRules, Counting, Recording, Failing, Twin, Throwing, KitFault, KitError,
//   ReentryProbe, Casting, Marking, Viewing, Reporting, ReportingCast, Asking
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldAwareRule;
import org.aristonis.diwan.contracts.validation.FieldValues;
import org.aristonis.diwan.contracts.validation.TypeRule;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRunInProgressException;

/**
 * The rules the validator checks hand to an implementation, kept in one place so no check group
 * repeats them. Each rule has a fixed behaviour: it counts, records, fails, throws, casts, marks,
 * keeps what its view gave for its own field or probes the validator that runs it.
 *
 * <p>No rule keeps a {@link Failures} sink after the method that received it returns. Rule names
 * match {@code [a-z][a-z0-9_]*}, and every text a rule reports is a fixed English sentence that
 * holds no input value.
 *
 * <p>Thread safety: not thread-safe; the rules keep plain counters and lists, and a check uses
 * each instance from one thread.
 */
final class ValidatorRules {

    private static final int MAX_DEPTH = 3;
    /** The rule name of {@link Casting}. */
    static final String CAST_NAME = "kit_cast";

    /** The fixed failure sentence of {@link Casting}; it holds no input value. */
    static final String CAST_TEXT = "the kit cast rule needs a text of digits";

    private static final int MAX_CAST_DIGITS = 9;
    private static final String VIEW_NAME = "kit_view";
    private static final String COUNT_NAME = "kit_count";
    private static final String TWIN_NAME = "kit_twin";
    private static final String IMPLICIT_NAME = "kit_implicit";
    private static final String THROW_NAME = "kit_throw";
    private static final String PROBE_NAME = "kit_probe";
    private static final String MARK_NAME = "kit_mark";
    private static final String RECORD_NAME = "kit_record";
    private static final String KEYED_NAME = "kit_keyed";
    private static final String KEYED_CAST_NAME = "kit_keyed_cast";
    private static final String ASK_NAME = "kit_ask";
    private static final String FAULT_TEXT = "the kit rule threw its fault";
    private static final String ERROR_TEXT = "the kit rule threw its error";

    private ValidatorRules() {}

    /** A rule that never fails and records every call it gets. */
    static final class Counting implements ValidationRule {

        private final boolean implicit;
        private final List<String> log;
        private final List<String> attributes = new ArrayList<>();
        private final List<Object> values = new ArrayList<>();
        private int calls;

        /**
         * Builds a rule that is not implicit and keeps no shared log.
         */
        Counting() {
            this(false, null);
        }

        /**
         * Builds a counting rule.
         *
         * @param implicit whether the rule also runs on a missing input
         * @param log a shared list that receives {@code name:attribute} on every call, or
         *     {@code null} for none; the list is kept, not copied
         */
        Counting(boolean implicit, List<String> log) {
            this.implicit = implicit;
            this.log = log;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            calls++;
            attributes.add(attribute);
            values.add(value);
            if (log != null) {
                log.add(ruleName() + ":" + attribute);
            }
        }

        @Override
        public String ruleName() {
            return implicit ? IMPLICIT_NAME : COUNT_NAME;
        }

        @Override
        public boolean implicit() {
            return implicit;
        }

        /**
         * Tells how often the rule ran.
         *
         * @return the number of calls to {@code validate}
         */
        int calls() {
            return calls;
        }

        /**
         * Lists the attribute of every call.
         *
         * @return a copy of the attributes in call order; never null
         */
        List<String> attributes() {
            return new ArrayList<>(attributes);
        }

        /**
         * Lists the value of every call, each held by reference.
         *
         * @return a copy of the list, in call order, holding the very objects the rule was given
         */
        List<Object> values() {
            return new ArrayList<>(values);
        }
    }

    /** A rule that never fails and records which of its two check methods each call used. */
    static final class Recording implements ValidationRule {

        private final boolean implicit;
        private final List<Object> validated = new ArrayList<>();
        private final List<Object> missing = new ArrayList<>();

        /**
         * Builds the recording rule.
         *
         * @param implicit whether the rule also runs on a missing input
         */
        Recording(boolean implicit) {
            this.implicit = implicit;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            validated.add(attribute);
        }

        // Does not delegate to validate, so the two calls stay apart.
        @Override
        public void validateMissing(String attribute, Failures fail) {
            missing.add(attribute);
        }

        @Override
        public String ruleName() {
            return RECORD_NAME;
        }

        @Override
        public boolean implicit() {
            return implicit;
        }

        /**
         * Lists the attribute of every {@code validate} call.
         *
         * @return a copy of the attributes in call order; never null
         */
        List<Object> validated() {
            return new ArrayList<>(validated);
        }

        /**
         * Lists the attribute of every {@code validateMissing} call.
         *
         * @return a copy of the attributes in call order; never null
         */
        List<Object> missing() {
            return new ArrayList<>(missing);
        }
    }

    /**
     * A rule that fails with fixed pairs of attribute and text, where a pair without an attribute
     * reports under the field the rule runs for. Two rules are equal when name, attributes, texts
     * and the implicit flag match.
     */
    static final class Failing implements ValidationRule {

        private final String name;
        private final List<String> attributes;
        private final List<String> texts;
        private final boolean isImplicit;

        /**
         * Builds a rule that reports one failure without an attribute.
         *
         * @param name the rule name; not null
         * @param text the failure text; not null
         */
        Failing(String name, String text) {
            this(name, listOf(null), listOf(text), false);
        }

        /**
         * Builds a rule that reports one failure under a given attribute.
         *
         * @param name the rule name; not null
         * @param attribute the attribute the failure names; not null
         * @param text the failure text; not null
         * @return a new rule that reports only under the given attribute; never null
         */
        static Failing under(String name, String attribute, String text) {
            return new Failing(name, listOf(Objects.requireNonNull(attribute, "attribute")),
                    listOf(Objects.requireNonNull(text, "text")), false);
        }

        private Failing(String name, List<String> attributes, List<String> texts,
                boolean isImplicit) {
            this.name = Objects.requireNonNull(name, "name");
            this.attributes = attributes;
            this.texts = texts;
            this.isImplicit = isImplicit;
        }

        private static List<String> listOf(String only) {
            List<String> list = new ArrayList<>();
            list.add(only);
            return list;
        }

        /**
         * Builds a rule like this one with one more failure for an attribute.
         *
         * @param attribute the attribute the failure names; not null
         * @param text the failure text; not null
         * @return a new rule that reports this rule's failures and then the new one; never null
         */
        Failing and(String attribute, String text) {
            return with(Objects.requireNonNull(attribute, "attribute"), text);
        }

        /**
         * Builds a rule like this one with one more failure under the field the rule runs for.
         *
         * @param text the failure text; not null
         * @return a new rule that reports this rule's failures and then the new one; never null
         */
        Failing and(String text) {
            return with(null, text);
        }

        private Failing with(String attribute, String text) {
            List<String> moreAttributes = new ArrayList<>(attributes);
            List<String> moreTexts = new ArrayList<>(texts);
            moreAttributes.add(attribute);
            moreTexts.add(Objects.requireNonNull(text, "text"));
            return new Failing(name, moreAttributes, moreTexts, isImplicit);
        }

        /**
         * Builds a rule like this one that also runs on a missing input.
         *
         * @return a new implicit rule with this rule's name and failures; never null
         */
        Failing implicitly() {
            return new Failing(name, attributes, texts, true);
        }

        @Override
        public boolean implicit() {
            return isImplicit;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            for (int i = 0; i < texts.size(); i++) {
                String named = attributes.get(i);
                if (named == null) {
                    fail.fail(texts.get(i));
                } else {
                    fail.fail(named, texts.get(i));
                }
            }
        }

        @Override
        public String ruleName() {
            return name;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Failing)) {
                return false;
            }
            Failing that = (Failing) other;
            return name.equals(that.name) && attributes.equals(that.attributes)
                    && texts.equals(that.texts) && isImplicit == that.isImplicit;
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, attributes, texts, isImplicit);
        }
    }

    /** A rule that never fails, counts its calls and equals every other rule of this class. */
    static final class Twin implements ValidationRule {

        private int calls;

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            calls++;
        }

        @Override
        public String ruleName() {
            return TWIN_NAME;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Twin;
        }

        @Override
        public int hashCode() {
            return TWIN_NAME.hashCode();
        }

        /**
         * Tells how often the rule ran.
         *
         * @return the number of calls to {@code validate}
         */
        int calls() {
            return calls;
        }
    }

    /** The exception a {@link Throwing} rule throws. */
    static final class KitFault extends RuntimeException {

        private static final long serialVersionUID = 1L;

        /** Builds the fault with its fixed text. */
        KitFault() {
            super(FAULT_TEXT);
        }
    }

    /** The error a {@link Throwing} rule throws. */
    static final class KitError extends Error {

        private static final long serialVersionUID = 1L;

        /** Builds the error with its fixed text. */
        KitError() {
            super(ERROR_TEXT);
        }
    }

    /** A rule that counts its call and then throws one fixed throwable. */
    static final class Throwing implements ValidationRule {

        private final RuntimeException fault;
        private final Error error;
        private final boolean implicit;
        private int calls;

        private Throwing(RuntimeException fault, Error error) {
            this(fault, error, false);
        }

        private Throwing(RuntimeException fault, Error error, boolean implicit) {
            this.fault = fault;
            this.error = error;
            this.implicit = implicit;
        }

        /**
         * Builds a rule that throws a {@link KitFault}.
         *
         * @return the new rule; never null
         */
        static Throwing fault() {
            return new Throwing(new KitFault(), null);
        }

        /**
         * Builds a rule that throws a {@link KitFault} and also runs on a missing input, where
         * the default {@code validateMissing} makes it throw.
         *
         * @return the new rule; never null
         */
        static Throwing implicitFault() {
            return new Throwing(new KitFault(), null, true);
        }

        /**
         * Builds a rule that throws a {@link KitError}.
         *
         * @return the new rule; never null
         */
        static Throwing error() {
            return new Throwing(null, new KitError());
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            calls++;
            if (fault != null) {
                throw fault;
            }
            throw error;
        }

        @Override
        public String ruleName() {
            return THROW_NAME;
        }

        @Override
        public boolean implicit() {
            return implicit;
        }

        /**
         * Tells how often the rule ran.
         *
         * @return the number of calls to {@code validate}
         */
        int calls() {
            return calls;
        }

        /**
         * Gives the one object the rule throws on every call.
         *
         * @return the {@link KitFault} or {@link KitError}; never null
         */
        Throwable thrown() {
            return fault != null ? fault : error;
        }
    }

    /**
     * A rule that calls every result call on the validator running it and records any call that
     * is not refused with the in-progress error.
     */
    static final class ReentryProbe implements ValidationRule {

        private final List<String> problems = new ArrayList<>();
        private Validator validator;
        private int ran;
        private int depth;

        /**
         * Gives the probe the validator it must call.
         *
         * @param validator the validator that runs this probe; not null
         */
        void attach(Validator validator) {
            this.validator = Objects.requireNonNull(validator, "validator");
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            ran++;
            if (depth >= MAX_DEPTH) {
                return;
            }
            depth++;
            try {
                probeEachCall();
            } finally {
                depth--;
            }
        }

        private void probeEachCall() {
            if (validator == null) {
                problems.add("the probe was given no validator");
                return;
            }
            for (ResultCall call : ResultCall.values()) {
                probe(call);
            }
        }

        private void probe(ResultCall call) {
            try {
                Verify.expectCoded(
                        DiwanContractsValidationRunInProgressException.class,
                        DiwanContractsErrorCode.VALIDATION_RUN_IN_PROGRESS,
                        () -> call.call(validator));
            } catch (AssertionError refused) {
                problems.add(call.name() + " was not refused with the in-progress error");
            } catch (Throwable escaped) {
                problems.add(call.name() + " threw " + escaped.getClass().getName());
            }
        }

        @Override
        public String ruleName() {
            return PROBE_NAME;
        }

        /**
         * Tells how often the rule ran.
         *
         * @return the number of calls to {@code validate}, a guarded re-entry included
         */
        int ran() {
            return ran;
        }

        /**
         * Lists the result calls that were not refused as they should be.
         *
         * @return a copy of the problem texts, each free of input values; empty when none
         */
        List<String> problems() {
            return new ArrayList<>(problems);
        }
    }

    /**
     * A type rule that casts a text of one to nine ASCII digits to an {@link Integer} and fails
     * with {@link ValidatorRules#CAST_TEXT} for any other value. The nullable variant never fails
     * and always casts to null. Both record every call.
     */
    static final class Casting implements TypeRule<Integer> {

        private final boolean nullable;
        private final List<String> log;
        private final List<String> attributes = new ArrayList<>();
        private final List<Object> values = new ArrayList<>();

        /**
         * Builds the digit-text cast with no shared log.
         */
        Casting() {
            this(false, null);
        }

        /**
         * Builds the digit-text cast with a shared log.
         *
         * @param log a shared list that receives {@code name:attribute} on every call; the list is
         *     kept, not copied; not null
         */
        Casting(List<String> log) {
            this(false, Objects.requireNonNull(log, "log"));
        }

        private Casting(boolean nullable, List<String> log) {
            this.nullable = nullable;
            this.log = log;
        }

        /**
         * Builds a cast that returns null on every call without reporting a failure.
         *
         * @return the new rule; never null
         */
        static Casting nullable() {
            return new Casting(true, null);
        }

        @Override
        public Integer cast(String attribute, Object value, Failures fail) {
            attributes.add(attribute);
            values.add(value);
            if (log != null) {
                log.add(ruleName() + ":" + attribute);
            }
            if (nullable) {
                return null;
            }
            Integer digits = digitsOf(value);
            if (digits == null) {
                fail.fail(CAST_TEXT);
            }
            return digits;
        }

        private static Integer digitsOf(Object value) {
            if (!(value instanceof String)) {
                return null;
            }
            String text = (String) value;
            if (text.isEmpty() || text.length() > MAX_CAST_DIGITS) {
                return null;
            }
            for (int i = 0; i < text.length(); i++) {
                char digit = text.charAt(i);
                if (digit < '0' || digit > '9') {
                    return null;
                }
            }
            return Integer.valueOf(text);
        }

        @Override
        public String ruleName() {
            return CAST_NAME;
        }

        /**
         * Tells how often the rule ran.
         *
         * @return the number of calls to {@code cast}
         */
        int calls() {
            return attributes.size();
        }

        /**
         * Lists the attribute of every call.
         *
         * @return a copy of the attributes in call order; never null
         */
        List<String> attributes() {
            return new ArrayList<>(attributes);
        }

        /**
         * Lists the value of every call, each held by reference.
         *
         * @return a copy of the list, in call order, holding the very objects the rule was given
         */
        List<Object> values() {
            return new ArrayList<>(values);
        }
    }

    /**
     * A type rule that casts every value to a fixed marker and never fails. It records the value
     * of every call, and it can be implicit so that it also runs for a missing field.
     */
    static final class Marking implements TypeRule<Object> {

        private final Object marker;
        private final boolean implicit;
        private final List<String> log;
        private final List<Object> values = new ArrayList<>();
        private int missingCalls;

        /**
         * Builds the marking cast.
         *
         * @param marker the value every call returns; may be null
         * @param implicit whether the rule also runs for a field missing from the input
         */
        Marking(Object marker, boolean implicit) {
            this(marker, implicit, null);
        }

        /**
         * Builds the marking cast with a shared log.
         *
         * @param marker the value every call returns; may be null
         * @param implicit whether the rule also runs for a field missing from the input
         * @param log a shared list that receives {@code name:attribute} on every call, or
         *     {@code null} for none; the list is kept, not copied
         */
        Marking(Object marker, boolean implicit, List<String> log) {
            this.marker = marker;
            this.implicit = implicit;
            this.log = log;
        }

        @Override
        public Object cast(String attribute, Object value, Failures fail) {
            values.add(value);
            if (log != null) {
                log.add(ruleName() + ":" + attribute);
            }
            return marker;
        }

        // A validator must never call this on a type rule; the count shows that it did.
        @Override
        public void validateMissing(String attribute, Failures fail) {
            missingCalls++;
            TypeRule.super.validateMissing(attribute, fail);
        }

        @Override
        public boolean implicit() {
            return implicit;
        }

        @Override
        public String ruleName() {
            return MARK_NAME;
        }

        /**
         * Tells how often {@code validateMissing} ran.
         *
         * @return the number of calls to {@code validateMissing}
         */
        int missingCalls() {
            return missingCalls;
        }

        /**
         * Tells how often the rule ran.
         *
         * @return the number of calls to {@code cast}
         */
        int calls() {
            return values.size();
        }

        /**
         * Lists the value of every call.
         *
         * @return a copy of the list, in call order; a missing field gives null
         */
        List<Object> values() {
            return new ArrayList<>(values);
        }
    }

    /** A field-aware rule that never fails and keeps what {@code get} gave for its own field. */
    static final class Viewing implements FieldAwareRule {

        private Map<String, Object> view;

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            this.view = Collections.singletonMap(attribute, fields.get(attribute));
        }

        @Override
        public String ruleName() {
            return VIEW_NAME;
        }

        /**
         * Gives what the rule read in its last call.
         *
         * @return a map from the attribute of the call to the value {@code get} gave for it, or
         *     {@code null} when the rule was never called
         */
        Map<String, Object> view() {
            return view;
        }
    }

    /** A rule that hands the sink of every call to a given report. */
    static final class Reporting implements ValidationRule {

        private final Consumer<Failures> report;

        /**
         * Builds the reporting rule.
         *
         * @param report what each call does with its sink; it must not keep the sink
         */
        Reporting(Consumer<Failures> report) {
            this.report = Objects.requireNonNull(report, "report");
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            report.accept(fail);
        }

        @Override
        public String ruleName() {
            return KEYED_NAME;
        }
    }

    /** A type rule that hands the sink of every cast to a given report and returns null. */
    static final class ReportingCast implements TypeRule<Object> {

        private final Consumer<Failures> report;

        /**
         * Builds the reporting cast.
         *
         * @param report what each cast does with its sink; it must not keep the sink
         */
        ReportingCast(Consumer<Failures> report) {
            this.report = Objects.requireNonNull(report, "report");
        }

        @Override
        public Object cast(String attribute, Object value, Failures fail) {
            report.accept(fail);
            return null;
        }

        @Override
        public String ruleName() {
            return KEYED_CAST_NAME;
        }
    }

    /** A field-aware rule that asks for the cast value of one field and never fails. */
    static final class Asking implements FieldAwareRule {

        private final String path;

        /**
         * Builds the asking rule.
         *
         * @param path the field whose cast value each call reads; not null
         */
        Asking(String path) {
            this.path = Objects.requireNonNull(path, "path");
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            fields.getCast(path);
        }

        @Override
        public String ruleName() {
            return ASK_NAME;
        }
    }
}
