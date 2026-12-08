/**
 * Diwan Contracts: the shared contracts of the Diwan libraries.
 *
 * <p>The module holds the interfaces that Diwan libraries implement and accept, and the shared
 * error-code base. The module depends on the JDK only.
 */
module org.aristonis.diwan.contracts {
    exports org.aristonis.diwan.contracts.support;
    exports org.aristonis.diwan.contracts.error;
}
