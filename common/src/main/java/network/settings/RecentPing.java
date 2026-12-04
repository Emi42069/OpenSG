package network.settings;

import java.nio.ByteBuffer;
import java.util.UUID;

/** Lowest observed proxy RTT from the last six seconds. */
public final class RecentPing {
    public static final String CHANNEL = "SGProxyPing";
    private static final long WINDOW = 6_000_000_000L;
    private final int[] values = new int[3];
    private final long[] times = new long[3];
    private int count, next;

    public static byte[] encode(UUID player,int millis) {
        return ByteBuffer.allocate(20).putLong(player.getMostSignificantBits())
            .putLong(player.getLeastSignificantBits()).putInt(millis).array();
    }
    public static int decode(UUID player,byte[] data) {
        if(data.length!=20)return -1;
        ByteBuffer b=ByteBuffer.wrap(data);
        if(b.getLong()!=player.getMostSignificantBits() || b.getLong()!=player.getLeastSignificantBits())return -1;
        return b.getInt();
    }
    public void add(int millis,long now) {
        if(millis<0)return;
        values[next]=millis; times[next]=now;
        next=(next+1)%values.length;
        if(count<values.length)count++;
    }
    public int read(long now) {
        int best=-1;
        for(int i=0;i<count;i++)
            if(now-times[i]<WINDOW && (best<0 || values[i]<best))best=values[i];
        return best;
    }
}
