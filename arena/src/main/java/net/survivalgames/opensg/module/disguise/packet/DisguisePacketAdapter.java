package net.survivalgames.opensg.module.disguise.packet;

import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import net.survivalgames.opensg.module.disguise.DisguiseService;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class DisguisePacketAdapter implements PacketListener {

    private final DisguiseService disguiseService;

    public DisguisePacketAdapter(DisguiseService disguiseService) {
        this.disguiseService = disguiseService;
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        this.disguiseService.handlePlayerInfo(event);
    }
}
