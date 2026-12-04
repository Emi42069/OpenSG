package network.settings;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.ToIntFunction;

public final class PlayerPing {
    private PlayerPing() {}
    private static final ClassValue<ToIntFunction<Object>> readers=new ClassValue<ToIntFunction<Object>>() {
        @Override protected ToIntFunction<Object> computeValue(Class<?> type) {
            try {
                Method ping=type.getMethod("getPing");
                return player->{
                    try{return ((Number)ping.invoke(player)).intValue();}
                    catch(ReflectiveOperationException ex){return -1;}
                };
            } catch(NoSuchMethodException unavailable) {
                try {
                    Method handle=type.getMethod("getHandle");
                    Field ping=handle.getReturnType().getField("ping");
                    return player->{
                        try{return ping.getInt(handle.invoke(player));}
                        catch(ReflectiveOperationException ex){return -1;}
                    };
                } catch(ReflectiveOperationException unsupported){return player->-1;}
            }
        }
    };
    private static final java.util.Map<Object, RecentPing> samples = new java.util.WeakHashMap<>();
    public static void receive(Object player, java.util.UUID id, byte[] data) {
        int ms=RecentPing.decode(id,data);
        if(ms>=0)samples.computeIfAbsent(player,key->new RecentPing()).add(ms,System.nanoTime());
    }
    public static int read(Object player) {
        if(player==null)return -1;
        RecentPing history=samples.get(player);
        int ms=history==null ? -1 : history.read(System.nanoTime());
        return ms>=0 ? ms : readers.get(player.getClass()).applyAsInt(player);
    }
}

