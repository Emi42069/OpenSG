package net.survivalgames.opensg.common.network;

import lombok.experimental.UtilityClass;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.ToIntFunction;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
@UtilityClass
public class PlayerPing {

    private final ClassValue<ToIntFunction<Object>> readers = new ClassValue<ToIntFunction<Object>>() {
        @Override
        protected ToIntFunction<Object> computeValue(Class<?> type) {
            try {
                Method ping = type.getMethod("getPing");
                return player -> {
                    try {
                        return ((Number)ping.invoke(player)).intValue();
                    } catch (ReflectiveOperationException exception) {
                        return -1;
                    }
                };
            } catch (NoSuchMethodException unavailable) {
                try {
                    Method handle = type.getMethod("getHandle");
                    Field ping = handle.getReturnType().getField("ping");
                    return player -> {
                        try {
                            return ping.getInt(handle.invoke(player));
                        } catch (ReflectiveOperationException exception) {
                            return -1;
                        }
                    };
                } catch (ReflectiveOperationException unsupported) {
                    return player -> - 1;
                }
            }
        }
    };

    private final Map<Object, RecentPing> samples = new WeakHashMap<>();

    public void receive(Object player, UUID id, byte[] data) {
        int ms = RecentPing.decode(id, data);
        if (ms >= 0) {
            samples.computeIfAbsent(player, key -> new RecentPing()).add(ms, System.nanoTime());
        }
    }

    public int read(Object player) {
        if (player == null) {
            return -1;
        }

        RecentPing history = samples.get(player);
        int ms = history == null ? -1 : history.read(System.nanoTime());

        return ms >= 0 ? ms : readers.get(player.getClass()).applyAsInt(player);
    }
}
