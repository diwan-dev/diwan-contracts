// --- about start ---
// desc: Contract for an object that hands out its message bag.
// outline: getMessageBag
// --- about end ---
package org.aristonis.diwan.contracts.support;

/**
 * Marks an object that holds a {@link MessageBag} and hands it out.
 *
 * <p>Diwan libraries ask a provider for its messages without knowing how it stores them. The
 * returned bag may be the provider's own live bag, so changes made through it show up in the
 * provider, or a copy, so changes made through it do not. The implementation's Javadoc says which.
 *
 * <p>Thread safety: the implementation's rule applies. A provider that returns a live bag is as
 * thread-safe as that bag, which is not thread-safe.
 */
public interface MessageProvider {

    /**
     * Hands out its message bag.
     *
     * <p>The result is never {@code null}. It may be the provider's own live bag or a copy; the
     * implementation's Javadoc states which.
     *
     * @return the bag, never null
     */
    MessageBag getMessageBag();
}
