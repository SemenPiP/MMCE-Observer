package com.seeds.mmceobserver.common.network;

import com.seeds.mmceobserver.MMCEObserver;
import com.seeds.mmceobserver.common.ItemObserverGoggles;
import com.seeds.mmceobserver.common.MMCEControllerIntrospector;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class ControllerPanelRequestMessage implements IMessage {
    private BlockPos pos = new BlockPos(0, 0, 0);

    public ControllerPanelRequestMessage() {
    }

    public ControllerPanelRequestMessage(BlockPos pos) {
        this.pos = pos;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.pos = BlockPos.fromLong(buf.readLong());
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(pos.toLong());
    }

    public static class Handler implements IMessageHandler<ControllerPanelRequestMessage, IMessage> {
        @Override
        public IMessage onMessage(ControllerPanelRequestMessage message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> handle(player, message.pos));
            return null;
        }

        private static void handle(EntityPlayerMP player, BlockPos pos) {
            ItemStack goggles = player.getItemStackFromSlot(EntityEquipmentSlot.HEAD);
            if (goggles.isEmpty()
                || goggles.getItem() != MMCEObserver.OBSERVER_GOGGLES
                || !ItemObserverGoggles.shouldShowControllerPanel(goggles)
                || !isWithinRange(player, pos, ItemObserverGoggles.getControllerPanelRange(goggles))) {
                return;
            }

            TileEntity tile = player.world.getTileEntity(pos);
            if (!MMCEControllerIntrospector.isControllerTile(tile)) {
                return;
            }

            NetworkHandler.CHANNEL.sendTo(MMCEControllerIntrospector.createPanelData(pos, tile), player);
        }

        private static boolean isWithinRange(EntityPlayerMP player, BlockPos pos, int range) {
            double x = player.posX - (pos.getX() + 0.5D);
            double y = player.posY - (pos.getY() + 0.5D);
            double z = player.posZ - (pos.getZ() + 0.5D);
            double allowed = range + 1.0D;
            return x * x + y * y + z * z <= allowed * allowed;
        }
    }
}
