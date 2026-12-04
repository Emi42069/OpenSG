package network.settings;

import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Signed public-name directory shared by the proxy and game servers. */
public final class PublicAliases {
    public static final String CHANNEL = "SGPublicNames";
    private static Map<UUID,String> names = Collections.emptyMap();
    private static long latest;
    private PublicAliases() {}
    public static synchronized String name(UUID id,String fallback) { return names.getOrDefault(id,fallback); }
    public static synchronized List<String> aliases() { return new ArrayList<>(names.values()); }
    public static synchronized UUID resolve(String alias) {
        for (Map.Entry<UUID,String> e:names.entrySet()) if(e.getValue().equalsIgnoreCase(alias)) return e.getKey();
        return null;
    }
    private static byte[] signature(byte[] body,String secret) throws GeneralSecurityException {
        Mac mac=Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
        mac.update(CHANNEL.getBytes(StandardCharsets.US_ASCII));return mac.doFinal(body);
    }
    public static byte[] encode(Map<UUID,String> entries,long timestamp,String secret) throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        DataOutputStream out=new DataOutputStream(bytes);
        out.writeLong(timestamp);out.writeInt(entries.size());
        for(Map.Entry<UUID,String> e:entries.entrySet()){
            out.writeLong(e.getKey().getMostSignificantBits());out.writeLong(e.getKey().getLeastSignificantBits());out.writeUTF(e.getValue());
        }
        bytes.write(signature(bytes.toByteArray(),secret));return bytes.toByteArray();
    }
    public static synchronized void receive(byte[] data,String secret) {
        if(data.length<44 || data.length>32767)return;
        byte[] body=Arrays.copyOf(data,data.length-32);
        try {
            if(!MessageDigest.isEqual(signature(body,secret),Arrays.copyOfRange(data,body.length,data.length)))return;
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(body));
            long timestamp=in.readLong();
            if(timestamp<latest || Math.abs(timestamp-System.currentTimeMillis())>15000)return;
            int count=in.readInt();if(count<0 || count>body.length/18)return;
            Map<UUID,String> next=new HashMap<>();
            for(int i=0;i<count;i++)next.put(new UUID(in.readLong(),in.readLong()),in.readUTF());
            if(in.available()==0){names=next;latest=timestamp;}
        } catch(IOException|GeneralSecurityException ignored) {}
    }
}

