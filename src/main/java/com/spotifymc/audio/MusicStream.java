package com.spotifymc.audio;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.sounds.AudioStream;

/**
 * Hands decoded PCM to Minecraft's sound engine (OpenAL), so music plays wherever the game's
 * own sound works, on the output device chosen in Minecraft's settings.
 *
 * <p>The decoder thread {@link #put}s small chunks; the sound engine calls {@link #read} on its
 * own thread. read() never blocks: if the next chunk hasn't arrived yet it returns a moment of
 * silence, because returning nothing lets the OpenAL source run dry and stop for good.
 */
final class MusicStream implements AudioStream {
    static final int SAMPLE_RATE = 48_000;
    static final int FRAME_BYTES = 4; // 16-bit stereo
    static final int CHUNK_BYTES = SAMPLE_RATE * FRAME_BYTES / 20; // 50 ms
    static final AudioFormat FORMAT = new AudioFormat(SAMPLE_RATE, 16, 2, true, false);

    /** At most this much audio per read, so OpenAL's 4 queued buffers hold ~1 s, not 4 s. */
    private static final int MAX_READ_BYTES = CHUNK_BYTES * 5; // 250 ms

    /** ~2 s of decoded audio waiting to be played. */
    private final BlockingQueue<byte[]> queue = new ArrayBlockingQueue<>(40);
    private volatile boolean finished;
    private volatile boolean drained;
    private volatile boolean announced;

    /** Decoder side: blocks while the buffer is full. Returns false if the stream was finished meanwhile. */
    boolean put(byte[] chunk) throws InterruptedException {
        while (!finished) {
            if (queue.offer(chunk, 100, TimeUnit.MILLISECONDS)) return true;
        }
        return false;
    }

    /** No more audio is coming. With {@code discard}, also drop what's queued (used when stopping). */
    void finish(boolean discard) {
        finished = true;
        if (discard) queue.clear();
    }

    /** True once everything decoded has been handed to the sound engine. */
    boolean isDrained() {
        return drained;
    }

    @Override
    public AudioFormat getFormat() {
        return FORMAT;
    }

    @Override
    public ByteBuffer read(int maxBytes) {
        if (!announced) {
            announced = true;
            com.spotifymc.SpotifyMC.LOGGER.info("Music stream attached to Minecraft's sound engine");
        }
        int limit = Math.max(FRAME_BYTES, Math.min(maxBytes, MAX_READ_BYTES));
        ByteBuffer out = ByteBuffer.allocateDirect(limit).order(ByteOrder.LITTLE_ENDIAN);
        byte[] chunk;
        while (out.remaining() >= CHUNK_BYTES && (chunk = queue.poll()) != null) out.put(chunk);
        if (out.position() > 0) {
            out.flip();
            return out;
        }
        if (finished) {
            drained = true;
            return null; // end of the song: OpenAL plays what it has, then the source stops
        }
        // Underrun (slow network): a short silence keeps the source alive until data arrives.
        ByteBuffer silence = ByteBuffer.allocateDirect(CHUNK_BYTES).order(ByteOrder.LITTLE_ENDIAN);
        return silence; // allocateDirect is zero-filled
    }

    @Override
    public void close() {
        // Called when Minecraft releases the sound; the decoder side is stopped separately.
    }
}
