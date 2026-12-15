// --- about start ---
// desc: Package doc: what belongs in the support package, the small interfaces for plain data,
// for JSON text and for message exchange.
// --- about end ---
/**
 * Support contracts: small interfaces for turning objects into plain data or JSON text and for
 * exchanging messages.
 *
 * <p>This package holds {@link org.aristonis.diwan.contracts.support.Arrayable}, {@link
 * org.aristonis.diwan.contracts.support.Jsonable}, {@link
 * org.aristonis.diwan.contracts.support.JsonEncoder}, {@link
 * org.aristonis.diwan.contracts.support.JsonEncodingException}, {@link
 * org.aristonis.diwan.contracts.support.MessageProvider}, {@link
 * org.aristonis.diwan.contracts.support.MessageBag} and {@link
 * org.aristonis.diwan.contracts.support.MessageBagException}. It depends on the JDK and the error
 * package only. It does not hold implementations or base classes.
 *
 * <p>Growth rule: a method added to an interface here later is a default method, so existing
 * implementations keep compiling.
 */
package org.aristonis.diwan.contracts.support;
