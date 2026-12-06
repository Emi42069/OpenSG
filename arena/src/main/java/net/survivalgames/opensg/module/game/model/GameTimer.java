package net.survivalgames.opensg.module.game.model;

import lombok.Getter;
import net.survivalgames.opensg.common.Pair;
import net.survivalgames.opensg.module.game.enums.DisplayType;

/**
 * @author EthsMC
 * @since 12/12/2024
 */
@Getter
public class GameTimer {

    private int currentTime;
    private int initialTime;

    public void setTime(int newTime) {
        this.currentTime = newTime;
        this.initialTime = newTime;
    }

    public int decrement() {
        return --this.currentTime;
    }

    public int reset() {
        this.currentTime = this.initialTime;
        return this.currentTime;
    }

    public String toString() {
        return String.format("%d:%02d", this.currentTime / 60, this.currentTime % 60);
    }

    public String toString(DisplayType displayType) {
        switch (displayType) {
        case CLOCK_FACE:
            return String.format("%d:%02d", this.currentTime / 60, this.currentTime % 60);
        case COMPACT_LABEL:
            return String.format("%d%s %02dm", this.currentTime / 60, this.currentTime / 60 > 0 ? "" : "m", this.currentTime % 60);
        }
        return toString();
    }

    public String formatAnnouncement(String message) {
        int seconds = Math.max(0, this.currentTime);
        int minutes = seconds / 60;
        int remainder = seconds % 60;
        String duration = minutes == 0 ? seconds + "s" : minutes + "m" + (remainder == 0 ? "" : " and " + remainder + "s");

        message = message.replace("%numeral%&8] &c%unit%", duration + "&8]&c").replace("%numeral%&8] &4%unit%", duration + "&8]&4").replace("%numeral% %unit%", duration).replace("%numeral%%unit%", duration);

        return message.replace("%numeral%", Integer.toString(seconds)).replace("%unit%", "s");
    }

    public Pair<Integer, String> toSignificantUnit() {
        if (this.currentTime < 60) {
            return new Pair<>(this.currentTime, this.currentTime == 1 ? "second" : "seconds");
        }

        int minutes = this.currentTime / 60;

        return new Pair<>(minutes, minutes == 1 ? "minute" : "minutes");
    }
}
