package com.seeds.mmceobserver.common.network;

import com.seeds.mmceobserver.MMCEObserver;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

public final class NetworkHandler {
    public static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(MMCEObserver.MODID);

    private NetworkHandler() {
    }

    public static void register() {
        CHANNEL.registerMessage(CycleRangeMessage.Handler.class, CycleRangeMessage.class, 0, Side.SERVER);
        CHANNEL.registerMessage(ToggleTierMessage.Handler.class, ToggleTierMessage.class, 1, Side.SERVER);
    }
}
