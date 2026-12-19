package com.blue.bluesclient.feat.blockesp;

import com.blue.bluesclient.config.BCConfig;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;

import java.util.Set;

/** Client-thread entry point. Tile entities remain live even when ordinary blocks are selected. */
public final class BlockEspScanner {
    private static WorldClient world;
    private static volatile SectionSearch search;

    private BlockEspScanner() {}

    public static void scanAroundPlayer() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null) {
            clear();
            return;
        }
        BlockEspRules.refresh(world != mc.world);
        world = mc.world;
        BlockPos origin = mc.player.getPosition();
        int radius = BCConfig.TileEntityEspDistance.getIntegerValue();
        Set<Block> targets = BlockEspRules.ordinaryBlocks();
        if (search != null && (search.world != world || search.targets != targets)) {
            search.close();
            search = null;
        }
        if (!targets.isEmpty()) {
            if (search == null) search = new SectionSearch(world, targets);
            search.tick(origin, radius);
        }

        BlockEspStore.beginFrame(search);
        if (!BlockEspRules.needsTiles()) return;
        int radiusSq = radius * radius;
        for (TileEntity tile : world.loadedTileEntityList) {
            if (tile.isInvalid()) continue;
            BlockPos pos = tile.getPos();
            if (origin.distanceSq(pos) > radiusSq || !world.isBlockLoaded(pos)) continue;
            IBlockState state = world.getBlockState(pos);
            if (!state.getBlock().hasTileEntity(state)) continue;
            int rgb = BlockEspRules.color(world, pos, state.getBlock(), tile);
            if (rgb != BlockEspRules.NONE) BlockEspStore.addTile(tile, rgb);
        }
    }

    public static void onChunkData(Chunk chunk, int mask, boolean full) {
        SectionSearch current = search;
        if (current == null || current.world != chunk.getWorld()) return;
        int sections = full ? 0xFFFF : mask;
        if (Minecraft.getMinecraft().isCallingFromMinecraftThread()) current.invalidate(chunk, sections);
        else invalidateLater(current, chunk, sections);
    }

    public static void onBlockChange(Chunk chunk, BlockPos pos, IBlockState state) {
        SectionSearch current = search;
        if (current == null || current.world != chunk.getWorld()) return;
        if (Minecraft.getMinecraft().isCallingFromMinecraftThread()) current.update(chunk, pos, state);
        else invalidateLater(current, chunk, 1 << (pos.getY() >> 4));
    }

    static void onChunkUnload(Chunk chunk) {
        SectionSearch current = search;
        if (current == null || current.world != chunk.getWorld()) return;
        if (Minecraft.getMinecraft().isCallingFromMinecraftThread()) current.unload(chunk);
        else invalidateLater(current, chunk, 0xFFFF);
    }

    // Modded off-thread writes must not race the renderer or retain a mutable BlockPos.
    private static void invalidateLater(SectionSearch current, Chunk chunk, int mask) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            if (current == search) current.invalidate(chunk, mask);
        });
    }

    static void clear() {
        if (search != null) search.close();
        search = null;
        world = null;
        BlockEspStore.beginFrame(null);
    }
}
