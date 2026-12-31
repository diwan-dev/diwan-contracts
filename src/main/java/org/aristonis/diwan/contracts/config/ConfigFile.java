// --- about start ---
// desc: The config definition of one package: its top key and the nested map of its keys.
// outline: ConfigFile, key, values
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.util.Map;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;

/**
 * The config definition of one package: its top key and the nested map of every key the package
 * reads, with the default of each.
 *
 * <p>A package that reads configuration ships one class that implements this interface. The keys
 * and their defaults live in one place, written as code, and an application can read the class
 * and copy it.
 *
 * <p>Shape of an implementation: a public, non-final class, one per package. {@link
 * #values(ConfigSource)} builds one nested map inside the method and has no part methods. The map
 * has the shape of {@link ConfigRepository#toMap()}: the keys are the first segments, a branch is
 * a nested map, a list is a {@link java.util.List}, and the leaves are limited to the types a
 * {@link ConfigRepository} accepts. A key with no default is left out of the map, or is put as
 * {@code null} in a {@link java.util.LinkedHashMap} when {@code Map.of} cannot hold it.
 *
 * <p>Defaults are literals written in the class, for example {@code
 * env.getInt("DB_PORT").orElse(5432)}; the literal is the one default, and a reader finds every
 * value of the package in this one map. No value comes from a constant, a limit included. The
 * environment is read only through the typed getters of {@link ConfigSource}. A value that only
 * one connection or store needs may stay text in the map: the typed getters convert it when it is
 * used, so a bad value never stops an application that does not use it.
 *
 * <p>A correct {@code ConfigFile} never throws on an empty environment: it never calls {@code
 * env.require()}. A required key fails in the consuming package when that package is built from
 * the file, not in the file itself.
 *
 * <p>To override a config class, copy it into the application's own config folder and edit the
 * copy, or replace {@code values}. There is no merge and no extension point. Config classes live
 * in the {@code config} folder of the package root; this is organisation only and nothing checks
 * it.
 *
 * <p>A package that takes a {@code ConfigFile} checks {@code key()} against its own prefix and
 * runs {@code ConfigValues.copyTree} on the result of {@code values} once. The shared contract
 * test kit runs the same checks against every implementation.
 *
 * <p>Thread safety: an implementation keeps no state between calls, so it may be called from
 * several threads.
 */
public interface ConfigFile {

    /**
     * Returns the top key of the package, the prefix under which all of its keys sit.
     *
     * <p>The key is one plain name, such as {@code database}. It is one segment, so {@link
     * ConfigKeys#segments(String)} gives exactly one segment. It is not empty, and it holds no
     * character for which {@code Character.isWhitespace} or {@code Character.isISOControl} is
     * true. It is the same on every call.
     *
     * @implSpec An implementation returns a constant.
     * @return the one-segment package prefix; never {@code null}
     */
    String key();

    /**
     * Builds the nested map of every key the package reads, with its defaults, from the given
     * environment.
     *
     * <p>The map has the shape of {@link ConfigRepository#toMap()} and holds only the value types
     * a {@link ConfigRepository} accepts. A key with no default is left out, so it is not set.
     * A {@code null} leaf means not set.
     *
     * @implSpec Each call builds a new map and keeps no reference to it, and the result is never
     *     {@code null}. Two calls with the same environment give equal maps with the same entry
     *     order. The environment is read only through its typed getters. A bad value that this
     *     method converts ends as the {@link DiwanContractsConfigValueInvalidException} of that
     *     getter, and this method rewraps nothing. A value put in the map as text is not converted
     *     here.
     * @param env the source the environment values are read from; never {@code null}
     * @return the nested map of the package keys; never {@code null}
     * @throws DiwanContractsConfigException passed through unchanged from a typed getter of {@code
     *     env}
     */
    Map<String, Object> values(ConfigSource env);
}
