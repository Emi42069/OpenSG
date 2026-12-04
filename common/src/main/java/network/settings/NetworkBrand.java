package network.settings;

public final class NetworkBrand {
    public static final String NAME = System.getenv().getOrDefault("NETWORK_NAME", "Survival Games");
    private NetworkBrand() {}
}
