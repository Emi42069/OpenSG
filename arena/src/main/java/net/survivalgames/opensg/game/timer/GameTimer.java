package net.survivalgames.opensg.game.timer;


import lombok.Getter;
import lombok.Setter;
import net.survivalgames.opensg.util.Pair;

@Getter
public class GameTimer {

    private int currentTime;
    private int initialTime;

    public void setTime(int newTime) {
        currentTime = newTime;
        initialTime = newTime;
    }

    public int decrement(){
        return --currentTime;
    }

    public int reset() {
        currentTime = initialTime;
        return currentTime;
    }

    public String toString() {
        return String.format("%d:%02d", currentTime / 60, currentTime % 60);
    }

    public String toString(DisplayType displayType) {
        switch (displayType) {
            case CLOCK_FACE:
                return String.format("%d:%02d", currentTime / 60, currentTime % 60);
            case COMPACT_LABEL:
                return String.format("%d%s %02dm", currentTime / 60, currentTime / 60 > 0 ? "" : "m", currentTime % 60);
        }
        return toString();
    }

    public String formatAnnouncement(String message) {
        int seconds = Math.max(0, currentTime);
        int minutes = seconds / 60;
        int remainder = seconds % 60;
        String duration = minutes == 0 ? seconds + "s" : minutes + "m"
                + (remainder == 0 ? "" : " and " + remainder + "s");
        // Preserve existing language files, brackets and chat colors.
        message = message.replace("%numeral%&8] &c%unit%", duration + "&8]&c")
                .replace("%numeral%&8] &4%unit%", duration + "&8]&4")
                .replace("%numeral% %unit%", duration)
                .replace("%numeral%%unit%", duration);
        return message.replace("%numeral%", Integer.toString(seconds))
                .replace("%unit%", "s");
    }

    public Pair<Integer, String> toSignificantUnit() {
        if (currentTime < 60)
            return new Pair<>(currentTime, currentTime == 1 ? "second" : "seconds");

        int minutes = currentTime / 60;
        return new Pair<>(minutes, minutes == 1 ? "minute" : "minutes");
    }
}

