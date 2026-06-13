package com.seeds.mmceobserver.common.network;

import com.seeds.mmceobserver.common.ItemObserverGoggles;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class ToggleControllerPanelMessage implements IMessage {
    private boolean cycleRange;

    public ToggleControllerPanelMessage() {
    }

    public ToggleControllerPanelMessage(boolean cycleRange) {
        this.cycleRange = cycleRange;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.cycleRange = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(cycleRange);
    }

    public static class Handler implements IMessageHandler<ToggleControllerPanelMessage, IMessage> {
        @Override
        public IMessage onMessage(ToggleControllerPanelMessage message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if (message.cycleRange) {
                    ItemObserverGoggles.cycleHeldControllerPanelRange(player);
                } else {
                    ItemObserverGoggles.toggleHeldControllerPanel(player);
                }
            });
            return null;
        }
    }
}
