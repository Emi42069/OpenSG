package net.survivalgames.opensg.module.chat.packet;

import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientChatMessage;

/**
 * @author EthsMC
 * @since 12/12/2024
 */
public class PingPacketAdapter implements PacketListener {

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        User user = event.getUser();

        if (event.getPacketType() != PacketType.Play.Client.CHAT_MESSAGE) {
            return;
        }

        WrapperPlayClientChatMessage chatMessage = new WrapperPlayClientChatMessage(event);
        String message = chatMessage.getMessage();
        if (message.equalsIgnoreCase("ping")) {
            user.sendMessage("pong");
        }
    }
}
