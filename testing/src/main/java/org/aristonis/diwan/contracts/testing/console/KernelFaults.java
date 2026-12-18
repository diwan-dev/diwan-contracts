// --- about start ---
// desc: The throwables a kernel kit command raises on purpose, so a check recognises them by type.
// outline: DiwanFault, PlainFault, KitError
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.util.Collections;
import org.aristonis.diwan.contracts.error.DiwanCoreErrorCode;
import org.aristonis.diwan.contracts.error.DiwanException;

/**
 * The throwables that the kernel kit's commands raise on purpose.
 *
 * <p>Every message is a fixed text that names the rule a check tests, never a value, so a failure
 * line cannot leak data. {@link DiwanFault} names {@link DiwanCoreErrorCode#UNKNOWN} only because
 * a {@link DiwanException} must carry a code; no check reads that code.
 */
final class KernelFaults {

    private static final String CAUSE_TYPE_KEY = "causeType";

    private KernelFaults() {}

    /** A diwan exception that a kit command throws to exercise the kernel's own error path. */
    static final class DiwanFault extends DiwanException {

        private static final long serialVersionUID = 1L;

        /**
         * Creates the fault with a fixed rule text.
         *
         * @param text the fixed text naming the rule the check tests
         */
        DiwanFault(String text) {
            super(
                    DiwanCoreErrorCode.UNKNOWN,
                    text,
                    Collections.singletonMap(CAUSE_TYPE_KEY, DiwanFault.class.getName()));
        }
    }

    /** A plain runtime exception that a kit command throws as a foreign failure. */
    static final class PlainFault extends RuntimeException {

        private static final long serialVersionUID = 1L;

        /**
         * Creates the fault with a fixed rule text.
         *
         * @param text the fixed text naming the rule the check tests
         */
        PlainFault(String text) {
            super(text);
        }
    }

    /** An error that a kit command throws to check that the kernel lets an Error through. */
    static final class KitError extends Error {

        private static final long serialVersionUID = 1L;

        /**
         * Creates the error with a fixed rule text.
         *
         * @param text the fixed text naming the rule the check tests
         */
        KitError(String text) {
            super(text);
        }
    }
}
