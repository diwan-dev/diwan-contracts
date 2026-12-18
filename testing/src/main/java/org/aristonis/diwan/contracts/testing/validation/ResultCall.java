// --- about start ---
// desc: The six calls on a validator that produce its result, each able to run the rules first.
// outline: ResultCall, call
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import org.aristonis.diwan.contracts.validation.Validator;

/**
 * The six calls that produce a validator's result. Any of them may be the first call, and the first
 * one runs every rule, so the kit's loops run each of the six as the first call through
 * {@link #values()}.
 *
 * <p>Thread safety: each constant holds no state and is safe to use from any thread.
 */
enum ResultCall {

    /** Calls {@link Validator#fails()}. */
    FAILS {
        @Override
        void call(Validator validator) {
            validator.fails();
        }
    },

    /** Calls {@link Validator#errors()}. */
    ERRORS {
        @Override
        void call(Validator validator) {
            validator.errors();
        }
    },

    /** Calls {@link Validator#failed()}. */
    FAILED {
        @Override
        void call(Validator validator) {
            validator.failed();
        }
    },

    /** Calls {@link Validator#validated()}. */
    VALIDATED {
        @Override
        void call(Validator validator) {
            validator.validated();
        }
    },

    /** Calls {@link Validator#validate()}. */
    VALIDATE {
        @Override
        void call(Validator validator) {
            validator.validate();
        }
    },

    /** Calls {@link Validator#getMessageBag()}. */
    MESSAGE_BAG {
        @Override
        void call(Validator validator) {
            validator.getMessageBag();
        }
    };

    /**
     * Makes this result call on the validator and discards what it returns.
     *
     * @param validator the validator to call; not null
     */
    abstract void call(Validator validator);
}
