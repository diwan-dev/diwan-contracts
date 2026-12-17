// --- about start ---
// desc: Package doc: what belongs in the config package, including the config file definition.
// --- about end ---
/**
 * Configuration contracts: the interfaces a Diwan package reads its settings through.
 *
 * <p>This package holds the configuration source, the configuration repository, the config file
 * definition, the key helper, the value helper and the abstract configuration error base
 * {@link DiwanContractsConfigException}; each of its codes has its own final class in the
 * {@code config.exception} package. The value helper also copies and checks a whole config tree
 * in one call, through
 * {@link ConfigValues#copyTree(java.util.Map)}. A key or prefix has at most
 * {@link ConfigSource#maxKeyDepth()} segments, 32 by default. The package holds no default
 * sources, no interpolator and no implementation that needs a dependency: diwan-config or the
 * client supplies them. It depends on the JDK only.
 */
package org.aristonis.diwan.contracts.config;
