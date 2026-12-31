// --- about start ---
// desc: Test helper that serves pin file bytes through suppliers, including broken and counting
// ones.
// outline: bytes, throwingOnRead, throwingOnClose, throwingSupplier, nullSupplier, counting,
// changing, Counting
// --- about end ---
package org.aristonis.diwan.contracts.testing.error;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/** Builds the pin-source suppliers the pin kit tests hand to the kit. */
public final class ServedPin {

    /** Text carried by every thrown failure, so a test can prove the kit never repeats it. */
    public static final String SECRET = "SECRET /home/x/pin.txt";

    private ServedPin() {}

    /**
     * Serves a fresh stream over the bytes on every call.
     *
     * @param content the bytes to serve; shared by every stream, not copied
     * @return a supplier of independent streams
     */
    public static Supplier<InputStream> bytes(byte[] content) {
        return () -> new ByteArrayInputStream(content);
    }

    /**
     * Serves a stream whose read always throws {@link IOException} carrying {@link #SECRET}.
     *
     * @return a supplier of failing streams
     */
    public static Supplier<InputStream> throwingOnRead() {
        return () -> new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException(SECRET);
            }
        };
    }

    /**
     * Serves the bytes in full, then throws {@link IOException} carrying {@link #SECRET} on close.
     *
     * @param content the bytes to serve; shared by every stream, not copied
     * @return a supplier of streams whose close fails
     */
    public static Supplier<InputStream> throwingOnClose(byte[] content) {
        return () -> new ByteArrayInputStream(content) {
            @Override
            public void close() throws IOException {
                throw new IOException(SECRET);
            }
        };
    }

    /**
     * Throws {@link RuntimeException} carrying {@link #SECRET} when asked for a stream.
     *
     * @return a supplier that never returns
     */
    public static Supplier<InputStream> throwingSupplier() {
        return () -> {
            throw new RuntimeException(SECRET);
        };
    }

    /**
     * Returns {@code null} instead of a stream.
     *
     * @return a supplier that always yields null
     */
    public static Supplier<InputStream> nullSupplier() {
        return () -> null;
    }

    /**
     * Serves the bytes and counts how often the supplier is asked and how often a stream closes.
     *
     * @param content the bytes to serve
     * @return the counting supplier
     */
    public static Counting counting(byte[] content) {
        return new Counting(content);
    }

    /**
     * Serves whatever bytes the reference holds at the moment of each call.
     *
     * @param content the reference a test changes between two runs
     * @return a supplier reading the current bytes
     */
    public static Supplier<InputStream> changing(AtomicReference<byte[]> content) {
        return () -> new ByteArrayInputStream(content.get());
    }

    /** A supplier that records its calls and the closes of the streams it handed out. */
    public static final class Counting implements Supplier<InputStream> {

        private final byte[] content;
        private final AtomicInteger gets = new AtomicInteger();
        private final AtomicInteger closes = new AtomicInteger();

        private Counting(byte[] content) {
            this.content = content;
        }

        @Override
        public InputStream get() {
            gets.incrementAndGet();
            return new ByteArrayInputStream(content) {
                @Override
                public void close() throws IOException {
                    closes.incrementAndGet();
                    super.close();
                }
            };
        }

        /**
         * Returns how many times the supplier was called.
         *
         * @return the call count
         */
        public int gets() {
            return gets.get();
        }

        /**
         * Returns how many handed-out streams were closed.
         *
         * @return the close count
         */
        public int closes() {
            return closes.get();
        }
    }
}
