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
 * org.aristonis.diwan.contracts.support.MessageProvider} and {@link
 * org.aristonis.diwan.contracts.support.MessageBag}, and the abstract error bases {@link
 * org.aristonis.diwan.contracts.support.DiwanContractsJsonEncodingException} and {@link
 * org.aristonis.diwan.contracts.support.DiwanContractsMessageBagException}. Each code of those
 * bases has its own final class in the {@code support.exception} package, such as {@link
 * org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonTooDeepException}. It depends
 * on the JDK and the error package only. It holds no implementations.
 *
 * <p>Growth rule: a method added to an interface here later is a default method, so existing
 * implementations keep compiling.
 */
package org.aristonis.diwan.contracts.support;
