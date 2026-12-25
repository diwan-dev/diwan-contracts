// --- about start ---
// desc: Test-only broken kernels for the lookup checks, one row per defect.
// outline: BrokenKernelLookup, allCases, IdentityMatcher, AbbreviationMatcher,
// IgnoreCaseMatcher, TrimMatcher, RegexMatcher
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken variants of the reference kernel whose defect is in how a command name is found.
 *
 * <p>Each variant is a small subclass of {@link ReferenceKernel} that overrides one seam, and
 * each row names the checks it must fail. A later row is added to {@link #allCases()} only.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenKernelLookup {

    private BrokenKernelLookup() {}

    /**
     * Builds the rows of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>>> allCases() {
        List<BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>>> cases =
                new ArrayList<>();
        cases.add(
                new BrokenCase<>(
                        "identityMatcher",
                        fixture -> new IdentityMatcher(fixture),
                        "kernel.lookup.exactNameRuns",
                        "kernel.lookup.aliasRunsSameBody",
                        "kernel.args.tokensAfterNameInOrder",
                        "kernel.args.emptyListReachesTheCommand",
                        "kernel.args.callerListChangeIsNotSeen",
                        "kernel.status.passesThroughInRange",
                        "kernel.status.outOfRangeIsOne",
                        "kernel.throwable.handleWritesOneFailureLine",
                        "kernel.throwable.messageLineBreaksAreSpaces",
                        "kernel.throwable.callKeepsDiwanExceptionSame",
                        "kernel.throwable.callWrapsOtherAsUnknown",
                        "kernel.throwable.errorPropagates",
                        "kernel.throwable.interruptFlagIsKept",
                        "kernel.unknown.callThrowsUsageWithoutForeignCause",
                        "kernel.unknown.handleReturnsOneWithOneLine",
                        "kernel.privacy.failingCommandKeepsArgumentOut",
                        "kernel.privacy.foreignExceptionKeepsMessageOut",
                        "kernel.terminate.neverAfterCall",
                        "kernel.terminate.endStepExceptionStaysInside",
                        "kernel.terminate.endStepErrorPropagates",
                        "kernel.global.unitChangesNoGlobalState"));
        cases.add(
                new BrokenCase<>(
                        "abbreviationMatcher",
                        fixture -> new AbbreviationMatcher(fixture),
                        "kernel.lookup.prefixIsUnknown"));
        cases.add(
                new BrokenCase<>(
                        "ignoreCaseMatcher",
                        fixture -> new IgnoreCaseMatcher(fixture),
                        "kernel.lookup.caseAndFoldIsUnknown",
                        "kernel.writer.flushedBeforeReturn",
                        "kernel.writer.neverClosed"));
        cases.add(
                new BrokenCase<>(
                        "trimMatcher",
                        fixture -> new TrimMatcher(fixture),
                        "kernel.lookup.paddedNameIsUnknown"));
        cases.add(
                new BrokenCase<>(
                        "regexMatcher",
                        fixture -> new RegexMatcher(fixture),
                        "kernel.lookup.patternNameIsUnknown"));
        return cases;
    }

    /** Finds a name with {@code ==}, so only the very same object matches. */
    private static final class IdentityMatcher extends ReferenceKernel {

        IdentityMatcher(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        @SuppressWarnings("StringEquality")
        protected boolean nameMatches(String registered, String asked) {
            return registered == asked;
        }
    }

    /** Finds a name when the registered name starts with the asked text. */
    private static final class AbbreviationMatcher extends ReferenceKernel {

        AbbreviationMatcher(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected boolean nameMatches(String registered, String asked) {
            return registered.startsWith(asked);
        }
    }

    /** Finds a name while ignoring letter case and Unicode case folds. */
    private static final class IgnoreCaseMatcher extends ReferenceKernel {

        IgnoreCaseMatcher(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected boolean nameMatches(String registered, String asked) {
            return registered.equalsIgnoreCase(asked)
                    || registered.toLowerCase(java.util.Locale.ROOT)
                            .equals(asked.toLowerCase(java.util.Locale.ROOT));
        }
    }

    /** Finds a name after trimming the asked text. */
    private static final class TrimMatcher extends ReferenceKernel {

        TrimMatcher(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected boolean nameMatches(String registered, String asked) {
            return registered.equals(asked.trim());
        }
    }

    /** Finds a name by treating the asked text as a regular expression. */
    private static final class RegexMatcher extends ReferenceKernel {

        RegexMatcher(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected boolean nameMatches(String registered, String asked) {
            try {
                return registered.matches(asked);
            } catch (java.util.regex.PatternSyntaxException error) {
                return false;
            }
        }
    }
}
