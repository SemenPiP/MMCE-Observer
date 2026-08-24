package com.seeds.mmceobserver.common.network;

import com.seeds.mmceobserver.MMCEObserver;
import com.seeds.mmceobserver.common.ItemObserverGoggles;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class GogglesSettingsMessage implements IMessage {
    private boolean functionalHatchObserver;
    private int range;
    private int textMode;
    private boolean controllerPanel;
    private int controllerPanelRange;
    private int controllerPanelLimit;

    public GogglesSettingsMessage() {
    }

    public GogglesSettingsMessage(boolean functionalHatchObserver, int range, int textMode, boolean controllerPanel, int controllerPanelRange, int controllerPanelLimit) {
        this.functionalHatchObserver = functionalHatchObserver;
        this.range = range;
        this.textMode = textMode;
        this.controllerPanel = controllerPanel;
        this.controllerPanelRange = controllerPanelRange;
        this.controllerPanelLimit = controllerPanelLimit;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.functionalHatchObserver = buf.readBoolean();
        this.range = buf.readInt();
        this.textMode = buf.readInt();
        this.controllerPanel = buf.readBoolean();
        this.controllerPanelRange = buf.readInt();
        this.controllerPanelLimit = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(functionalHatchObserver);
        buf.writeInt(range);
        buf.writeInt(textMode);
        buf.writeBoolean(controllerPanel);
        buf.writeInt(controllerPanelRange);
        buf.writeInt(controllerPanelLimit);
    }

    public static class Handler implements IMessageHandler<GogglesSettingsMessage, IMessage> {
        @Override
        public IMessage onMessage(GogglesSettingsMessage message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                ItemStack held = player.getHeldItemMainhand();
                if (!held.isEmpty() && held.getItem() == MMCEObserver.OBSERVER_GOGGLES) {
                    ItemObserverGoggles.applySettings(
                        held,
                        message.functionalHatchObserver,
                        message.range,
                        message.textMode,
                        message.controllerPanel,
                        message.controllerPanelRange,
                        message.controllerPanelLimit
                    );
                }
            });
            return null;
        }
    }
}
