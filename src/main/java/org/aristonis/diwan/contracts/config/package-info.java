// --- about start ---
// desc: Package doc: what belongs in the config package.
// --- about end ---
/**
 * Configuration contracts: the interfaces a Diwan package reads its settings through.
 *
 * <p>This package holds the configuration source, the configuration repository, the key helper, the
 * value helper and the configuration exception. It does not hold default sources, an interpolator
 * or any implementation that needs a dependency: diwan-config or the client supplies them. It
 * depends on the JDK only.
 */
package org.aristonis.diwan.contracts.config;
