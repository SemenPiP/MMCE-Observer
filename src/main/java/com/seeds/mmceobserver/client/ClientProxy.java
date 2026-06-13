package com.seeds.mmceobserver.client;

import com.seeds.mmceobserver.common.CommonProxy;
import com.seeds.mmceobserver.common.network.ControllerPanelDataMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

public class ClientProxy extends CommonProxy {
    @Override
    public void preInit(FMLPreInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(new ClientEventHandler(event.getModConfigurationDirectory()));
    }

    @Override
    public void handleControllerPanelData(ControllerPanelDataMessage message) {
        Minecraft.getMinecraft().addScheduledTask(() -> ClientEventHandler.acceptControllerPanelData(message));
    }

    @Override
    public void openGogglesSettings(EntityPlayer player) {
        Minecraft.getMinecraft().displayGuiScreen(new GuiObserverGogglesSettings());
    }
}
