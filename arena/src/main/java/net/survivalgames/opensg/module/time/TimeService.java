package net.survivalgames.opensg.module.time;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.survivalgames.opensg.OpenSG;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author EthsMC
 * @since 12/12/2024
 */
public class TimeService {

    private final OpenSG plugin;

    private final ConcurrentHashMap<UUID, String> timezoneCache = new ConcurrentHashMap<>();

    public TimeService(OpenSG plugin) {
        this.plugin = plugin;
    }

    public void retrieveTimeZoneAsync(Player player, Consumer<String> callback) {
        UUID uuid = player.getUniqueId();

        if (this.timezoneCache.containsKey(uuid)) {
            callback.accept(this.timezoneCache.get(uuid));
            return;
        }

        String ip = player.getAddress().getAddress().getHostAddress();
        new BukkitRunnable() {
            String result = TimeZone.getDefault().getID();

            public void run() {
                try {
                    String urlStr = "https://ipinfo.io/" + ip + "/json";
                    HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();

                    conn.setRequestMethod("GET");
                    conn.setConnectTimeout(4000);
                    conn.setReadTimeout(4000);
                    if (conn.getResponseCode() == 200) {
                        BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                        StringBuilder sb = new StringBuilder();
                        String line;

                        while ((line = in.readLine()) != null) {
                            sb.append(line);
                        }

                        in.close();
                        JsonObject json = new Gson().fromJson(sb.toString(), JsonObject.class);
                        if (json.has("timezone")) {
                            result = json.get("timezone").getAsString();
                        }
                    }
                    conn.disconnect();
                } catch (Exception ignored) {
                }
            }

            @Override
            public void cancel() {
            }
        }.runTaskAsynchronously(this.plugin);
        new BukkitRunnable() {
            public void run() {
                new BukkitRunnable() {
                    private int ticks = 0;

                    private final String ip2 = ip;

                    public void run() {
                        ticks++;
                        if (!player.isOnline() || ticks > 100) {
                            cancel();
                            return;
                        }
                    }
                }.runTaskTimer(plugin, 5L, 5L);
            }
        };
        this.plugin.getServer().getScheduler().runTaskAsynchronously(this.plugin, () -> {
            String resolved = TimeZone.getDefault().getID();

            try {
                String urlStr = "https://ipinfo.io/" + ip + "/json";
                HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();

                conn.setRequestMethod("GET");
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);
                if (conn.getResponseCode() == 200) {
                    BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder sb = new StringBuilder();
                    String line;

                    while ((line = in.readLine()) != null) {
                        sb.append(line);
                    }

                    in.close();
                    JsonObject json = new Gson().fromJson(sb.toString(), JsonObject.class);
                    if (json.has("timezone")) {
                        resolved = json.get("timezone").getAsString();
                    }
                }
                conn.disconnect();
            } catch (Exception ignored) {
            }
            String tz = resolved;
            this.timezoneCache.put(uuid, tz);
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> callback.accept(tz));
        });
    }

    public String getCachedTimeZone(UUID uuid) {
        return this.timezoneCache.getOrDefault(uuid, TimeZone.getDefault().getID());
    }

    public void invalidate(UUID uuid) {
        this.timezoneCache.remove(uuid);
    }

    public String replaceDateTime(String input, String timeZone) {
        Pattern pattern = Pattern.compile("%time_([a-zA-Z0-9_ ]+)%");
        Matcher matcher = pattern.matcher(input);
        StringBuffer result = new StringBuffer();
        ZoneId zoneId;

        try {
            zoneId = ZoneId.of(timeZone);
        } catch (Exception exception) {
            zoneId = ZoneId.systemDefault();
        }
        ZonedDateTime zdt = ZonedDateTime.now(zoneId);
        while (matcher.find()) {
            String fmt = matcher.group(1).replace("%Y", "yyyy").replace("%m", "MM").replace("%d", "dd").replace("%H", "HH").replace("%M", "mm").replace("%S", "ss");
            try {
                String formatted = zdt.format(DateTimeFormatter.ofPattern(fmt));
                matcher.appendReplacement(result, Matcher.quoteReplacement(formatted));
            } catch (Exception exception) {
                matcher.appendReplacement(result, matcher.group(0));
            }
        }

        matcher.appendTail(result);

        return result.toString();
    }
}
