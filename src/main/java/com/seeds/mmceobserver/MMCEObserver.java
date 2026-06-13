package com.seeds.mmceobserver;

import com.seeds.mmceobserver.common.CommonProxy;
import com.seeds.mmceobserver.common.ItemObserverGoggles;
import com.seeds.mmceobserver.common.network.NetworkHandler;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.Logger;

@Mod(
    modid = MMCEObserver.MODID,
    name = MMCEObserver.NAME,
    version = MMCEObserver.VERSION,
    dependencies = "required-after:modularmachinery",
    acceptedMinecraftVersions = "[1.12.2]"
)
@Mod.EventBusSubscriber(modid = MMCEObserver.MODID)
public class MMCEObserver {
    public static final String MODID = "mmceobserver";
    public static final String NAME = "MMCE Observer";
    public static final String VERSION = "1.0.21";

    public static final ItemObserverGoggles OBSERVER_GOGGLES = new ItemObserverGoggles();

    @SidedProxy(
        clientSide = "com.seeds.mmceobserver.client.ClientProxy",
        serverSide = "com.seeds.mmceobserver.common.CommonProxy"
    )
    public static CommonProxy proxy;

    public static Logger logger;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        logger = event.getModLog();
        NetworkHandler.register();
        proxy.preInit(event);
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(OBSERVER_GOGGLES);
    }

    public static CreativeTabs creativeTab() {
        return CreativeTabs.TOOLS;
    }
}
