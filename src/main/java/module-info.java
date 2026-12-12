// --- about start ---
// desc: Module descriptor: exports the support, error and config packages and requires only the
// JDK.
// --- about end ---
/**
 * Diwan Contracts: the shared contracts of the Diwan libraries.
 *
 * <p>The module holds the interfaces that Diwan libraries implement and accept, the shared
 * error-code base and the config contracts. The module depends on the JDK only.
 */
module org.aristonis.diwan.contracts {
    exports org.aristonis.diwan.contracts.support;
    exports org.aristonis.diwan.contracts.error;
    exports org.aristonis.diwan.contracts.config;
}
