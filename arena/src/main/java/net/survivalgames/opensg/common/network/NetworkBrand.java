package net.survivalgames.opensg.common.network;

import lombok.experimental.UtilityClass;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
@UtilityClass
public class NetworkBrand {

    public final String NAME = System.getenv().getOrDefault("NETWORK_NAME", "Survival Games");
}
