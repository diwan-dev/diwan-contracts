// --- about start ---
// desc: Module descriptor: exports the support, error, config, validation and console packages
// and their exception packages, and requires only the JDK.
// --- about end ---
/**
 * Diwan Contracts: the shared contracts of the Diwan libraries.
 *
 * <p>The module holds the interfaces that Diwan libraries implement and accept, the shared
 * error-code base, the config contracts, the validation contracts and the console
 * contracts. The module depends on the JDK only.
 */
module org.aristonis.diwan.contracts {
    exports org.aristonis.diwan.contracts.support;
    exports org.aristonis.diwan.contracts.support.exception;
    exports org.aristonis.diwan.contracts.error;
    exports org.aristonis.diwan.contracts.config;
    exports org.aristonis.diwan.contracts.config.exception;
    exports org.aristonis.diwan.contracts.validation;
    exports org.aristonis.diwan.contracts.validation.exception;
    exports org.aristonis.diwan.contracts.console;
}
