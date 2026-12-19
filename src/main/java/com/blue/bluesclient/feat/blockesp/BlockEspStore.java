package com.blue.bluesclient.feat.blockesp;

import com.blue.bluesclient.config.BCConfig;
import com.blue.bluesclient.feat.blockesp.glow.BlockBatch;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.*;

/** Render candidates belong to the current world. Opened containers live until disconnect. */
public final class BlockEspStore {
    private static final Map<Integer, List<TileEntity>> tiles = new LinkedHashMap<>();
    private static SectionSearch sections;
    private static final int OPENED_MAX = 1024;
    private static final LinkedHashSet<Map.Entry<Integer, BlockPos>> OPENED = new LinkedHashSet<>();

    private BlockEspStore() {}

    static void beginFrame(SectionSearch search) {
        sections = search;
        tiles.clear();
    }

    static void addTile(TileEntity tile, int rgb) {
        tiles.computeIfAbsent(rgb, key -> new ArrayList<>()).add(tile);
    }

    public static boolean hasTargets() {
        return !tiles.isEmpty() || sections != null && sections.hasTargets();
    }

    // A null frustum collects all in-range targets, including those behind the camera.
    public static void collectVisible(Frustum frustum, Map<Integer, BlockBatch> output) {
        if (sections != null) sections.collectVisible(frustum, output);
        for (Map.Entry<Integer, List<TileEntity>> group : tiles.entrySet()) {
            BlockBatch result = null;
            for (TileEntity tile : group.getValue()) {
                if (tile.isInvalid()) continue;
                if (frustum != null) {
                    AxisAlignedBB box = tile.getRenderBoundingBox();
                    if (box != null && box != TileEntity.INFINITE_EXTENT_AABB && !frustum.isBoundingBoxInFrustum(box)) continue;
                }
                if (result == null) result = output.computeIfAbsent(group.getKey(), key -> new BlockBatch());
                result.add(tile.getPos());
            }
        }
    }

    public static synchronized void clearOpened() {
        OPENED.clear();
    }

    private static Map.Entry<Integer, BlockPos> openedKey(World world, BlockPos pos) {
        return new AbstractMap.SimpleImmutableEntry<>(world.provider.getDimension(), pos.toImmutable());
    }

    private static void addOpened(World world, BlockPos pos) {
        Map.Entry<Integer, BlockPos> key = openedKey(world, pos);
        OPENED.remove(key);
        OPENED.add(key);
        if (OPENED.size() > OPENED_MAX) {
            Iterator<?> it = OPENED.iterator();
            it.next();
            it.remove();
        }
    }

    static boolean isTrackedContainer(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        if (!state.getBlock().hasTileEntity(state)) return false;
        ResourceLocation id = Block.REGISTRY.getNameForObject(state.getBlock());
        for (String name : BCConfig.TileEntityEspList.getStrings()) {
            if (name != null && !name.trim().isEmpty() && new ResourceLocation(name.trim()).equals(id)) return true;
        }
        return false;
    }

    public static synchronized boolean isOpenedContainer(World world, BlockPos pos) {
        return OPENED.contains(openedKey(world, pos));
    }

    public static synchronized void markOpenedContainer(World world, BlockPos pos) {
        addOpened(world, pos);
        TileEntity te = world.getTileEntity(pos);
        if (!(te instanceof TileEntityChest)) return;
        TileEntityChest chest = (TileEntityChest) te;
        chest.checkForAdjacentChests();
        if (chest.adjacentChestXNeg != null) addOpened(world, chest.adjacentChestXNeg.getPos());
        if (chest.adjacentChestXPos != null) addOpened(world, chest.adjacentChestXPos.getPos());
        if (chest.adjacentChestZNeg != null) addOpened(world, chest.adjacentChestZNeg.getPos());
        if (chest.adjacentChestZPos != null) addOpened(world, chest.adjacentChestZPos.getPos());
    }
}
