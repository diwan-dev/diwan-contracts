// --- about start ---
// desc: Module descriptor of diwan-contracts-testing: the test kit of the Diwan contracts.
// --- about end ---
/**
 * The test kit of the Diwan contracts.
 */
module org.aristonis.diwan.contracts.testing {
    requires transitive org.aristonis.diwan.contracts;

    exports org.aristonis.diwan.contracts.testing;
    exports org.aristonis.diwan.contracts.testing.config;
    exports org.aristonis.diwan.contracts.testing.console;
    exports org.aristonis.diwan.contracts.testing.error;
    exports org.aristonis.diwan.contracts.testing.support;
    exports org.aristonis.diwan.contracts.testing.validation;
}
