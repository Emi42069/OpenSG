package net.survivalgames.opensg.common.network;

import java.nio.ByteBuffer;
import java.util.UUID;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class RecentPing {

    public static final String CHANNEL = "SGProxyPing";
    private static final long WINDOW = 6_000_000_000L;

    private final int[] values = new int[3];
    private final long[] times = new long[3];
    private int count, next;

    public static byte[] encode(UUID player, int millis) {
        return ByteBuffer.allocate(20).putLong(player.getMostSignificantBits()).putLong(player.getLeastSignificantBits()).putInt(millis).array();
    }

    public static int decode(UUID player, byte[] data) {
        if (data.length != 20) {
            return -1;
        }

        ByteBuffer b = ByteBuffer.wrap(data);
        if (b.getLong() != player.getMostSignificantBits() || b.getLong() != player.getLeastSignificantBits()) {
            return -1;
        }

        return b.getInt();
    }

    public void add(int millis, long now) {
        if (millis < 0) {
            return;
        }

        this.values[this.next] = millis;
        this.times[this.next] = now;
        this.next = (this.next + 1) % this.values.length;
        if (this.count < this.values.length) {
            this.count++;
        }
    }

    public int read(long now) {
        int best = -1;
        for (int i = 0; i < this.count; i++) {
            if (now - this.times[i] < WINDOW && (best < 0 || this.values[i] < best)) {
                best = this.values[i];
            }
        }

        return best;
    }
}
