package com.blue.bluesclient.feat.blockesp;

import com.blue.bluesclient.config.BCConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = "bluesclient", value = Side.CLIENT)
public final class OpenedContainerHandler {
    private static BlockPos pendingPos;
    private static final int PENDING_TTL_TICKS = 40;
    private static int pendingAge;

    private OpenedContainerHandler() {}

    static void clearPending() {
        pendingPos = null;
        pendingAge = 0;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getWorld().isRemote || event.getEntityPlayer() != Minecraft.getMinecraft().player) return;
        clearPending();
        if (!BCConfig.TileEntityEspSkipOpened.getBooleanValue()) return;
        BlockPos pos = event.getPos();
        if (BlockEspStore.isTrackedContainer(event.getWorld(), pos)) pendingPos = pos.toImmutable();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onGuiOpen(GuiOpenEvent event) {
        GuiScreen gui = event.getGui();
        if (pendingPos == null || !(gui instanceof GuiContainer)
                || gui instanceof GuiInventory || gui instanceof GuiContainerCreative) return;

        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.world;
        if (world != null && mc.player != null && BCConfig.TileEntityEspSkipOpened.getBooleanValue()
                && BlockEspStore.isTrackedContainer(world, pendingPos)) {
            BlockEspStore.markOpenedContainer(world, pendingPos);
        }
        clearPending();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && pendingPos != null && ++pendingAge > PENDING_TTL_TICKS) {
            clearPending();
        }
    }
}
