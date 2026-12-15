// --- about start ---
// desc: Package doc: what belongs in the console package.
// --- about end ---
/**
 * Console contracts: the interface a Diwan package uses to run commands by name and to start an
 * application from command-line arguments, without depending on the package that implements the
 * console.
 *
 * <p>This package holds {@code ConsoleKernel} only. It does not hold a command type, a parser, an
 * output formatter, a prompt, a lock, an error code or an exception: diwan-console or the client
 * supplies them. It depends only on the JDK; the error and config types are named only in
 * Javadoc.
 *
 * <p>The interface of this package grows only by default methods with a documented fallback, or by
 * a superinterface that re-declares methods {@code ConsoleKernel} already declares.
 */
package org.aristonis.diwan.contracts.console;
