package com.blue.bluesclient.feat.blockesp;

import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@Mod.EventBusSubscriber(modid = "bluesclient", value = Side.CLIENT)
public final class BlockEspEvents {

    private BlockEspEvents() {
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        BlockEspScanner.scanAroundPlayer();
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public static void onRenderWorldLast(RenderWorldLastEvent event) {
        BlockEspRenderer.prerender(event);
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        if (event.getWorld().isRemote) {
            com.blue.bluesclient.feat.blockesp.glow.ContainerGlowRenderer.release();
            BlockEspStore.clearScanResults();
            OpenedContainerHandler.clearPending();
        }
    }
    @SubscribeEvent
    public static void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        BlockEspStore.clearOpened();
    }
}
