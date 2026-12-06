package net.survivalgames.opensg.module.sidebar;

import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDisplayScoreboard;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerScoreboardObjective;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateScore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.survivalgames.opensg.common.Pair;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.module.profile.Profile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * @author EthsMC
 * @since 12/12/2024
 */
public class Sidebar {

    private static final char[] CODES = new char[] {'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e'};
    private static final String SB_NAME = "SB-COMPONENT";
    private static final String SB_LINE_NAME = "SB-LINE-";

    private final Profile profile;

    private String title = "";
    private List<String> lines = new ArrayList<>();
    private boolean zeroBoard;

    public Sidebar(Profile profile) {
        this.profile = profile;
        this.init();
    }

    public Sidebar setTitle(String newTitle) {
        newTitle = newTitle.substring(0, Math.min(newTitle.length(), 32));
        if (this.title.equals(newTitle)) {
            return this;
        }

        User user = this.profile.getUser();
        this.title = newTitle;
        user.sendPacket(new WrapperPlayServerScoreboardObjective(SB_NAME, WrapperPlayServerScoreboardObjective.ObjectiveMode.UPDATE, Component.text(TextUtils.translate(this.title)), WrapperPlayServerScoreboardObjective.RenderType.INTEGER));

        return this;
    }

    public Sidebar setLines(List<String> newLines) {
        if (!this.zeroBoard) {
            Collections.reverse(newLines);
        }
        int sizeDifference = newLines.size() - this.lines.size();
        if (sizeDifference > 0) {
            for (int i = 0; i < sizeDifference; i++)
                showLine(this.lines.size() + i);
        } else {
            for (int i = 0; i < -sizeDifference; i++)
                hideLine(this.lines.size() - 1 - i);
        }
        for (int i = 0; i < newLines.size(); i++) {
            setLine(i, newLines.get(i));
        }

        this.lines = newLines;

        return this;
    }

    private void setLine(int lineId, String lineText) {
        if (lineId < this.lines.size() && !this.lines.isEmpty()) {
            if (this.lines.get(lineId).equals(lineText)) {
                return;
            }
        }
        User user = this.profile.getUser();
        String teamName = SB_LINE_NAME + lineId;
        Pair<String, String> splitLine = TextUtils.splitLine(lineText);
        user.sendPacket(new WrapperPlayServerTeams(teamName, WrapperPlayServerTeams.TeamMode.UPDATE, new WrapperPlayServerTeams.ScoreBoardTeamInfo(Component.text(""), Component.text(splitLine.getKey()), Component.text(splitLine.getValue()), WrapperPlayServerTeams.NameTagVisibility.ALWAYS, WrapperPlayServerTeams.CollisionRule.ALWAYS, NamedTextColor.WHITE, WrapperPlayServerTeams.OptionData.NONE), Collections.emptyList()));
    }

    private void init() {
        User user = this.profile.getUser();

        user.sendPacket(new WrapperPlayServerScoreboardObjective(SB_NAME, WrapperPlayServerScoreboardObjective.ObjectiveMode.CREATE, Component.text(""), WrapperPlayServerScoreboardObjective.RenderType.INTEGER));
        user.sendPacket(new WrapperPlayServerDisplayScoreboard(1, SB_NAME));
        for (int lineId = 0; lineId < 15; lineId++) {
            String dummyName = TextUtils.translate("&" + CODES[lineId]);
            String teamName = SB_LINE_NAME + lineId;
            user.sendPacket(new WrapperPlayServerTeams(teamName, WrapperPlayServerTeams.TeamMode.CREATE, new WrapperPlayServerTeams.ScoreBoardTeamInfo(Component.text(""), Component.text(""), Component.text(""), WrapperPlayServerTeams.NameTagVisibility.ALWAYS, WrapperPlayServerTeams.CollisionRule.ALWAYS, NamedTextColor.WHITE, WrapperPlayServerTeams.OptionData.NONE), Collections.singletonList(dummyName)));
        }
    }

    private void hideLine(int lineId) {
        User user = this.profile.getUser();
        String dummyName = TextUtils.translate("&" + CODES[lineId]);
        user.sendPacket(new WrapperPlayServerUpdateScore(dummyName, WrapperPlayServerUpdateScore.Action.REMOVE_ITEM, SB_NAME, Optional.of(this.zeroBoard ? 0 : lineId)));
    }

    private void showLine(int lineId) {
        User user = this.profile.getUser();
        String dummyName = TextUtils.translate("&" + CODES[lineId]);
        user.sendPacket(new WrapperPlayServerUpdateScore(dummyName, WrapperPlayServerUpdateScore.Action.CREATE_OR_UPDATE_ITEM, SB_NAME, Optional.of(this.zeroBoard ? 0 : lineId)));
    }
}
