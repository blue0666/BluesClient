package com.blue.bluesclient.feat.blockesp.glow;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.MinecraftForgeClient;
import org.lwjgl.opengl.GL11;

import java.util.LinkedHashSet;
import java.util.Set;

/** Writes one colour's silhouettes to the mask. No world occlusion or distance-based TESR filtering. */
final class BlockMaskBatch {
    private static final BlockRenderLayer[] LAYERS = BlockRenderLayer.values();
    private static final int MAX_VERTICES = 32768;
    private final Tessellator models = new Tessellator(1 << 18);
    private final Tessellator solids = new Tessellator(1 << 18);
    private final Set<TileEntity> tiles = new LinkedHashSet<>();

    void draw(Minecraft mc, BlockBatch positions, float partial) {
        RenderManager camera = mc.getRenderManager();
        BufferBuilder model = models.getBuffer();
        BufferBuilder solid = solids.getBuffer();
        model.setTranslation(-camera.viewerPosX, -camera.viewerPosY, -camera.viewerPosZ);
        solid.setTranslation(-camera.viewerPosX, -camera.viewerPosY, -camera.viewerPosZ);
        model.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
        solid.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        BlockRenderLayer previous = MinecraftForgeClient.getRenderLayer();
        GlStateManager.disableCull();
        try {
            BlockPos.MutableBlockPos start = new BlockPos.MutableBlockPos();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            boolean inRow = false;
            int endX = 0;
            for (int i = 0; i < positions.size(); i++) {
                positions.read(i, pos);
                IBlockState state = mc.world.getBlockState(pos);
                Block block = state.getBlock();
                if (block == Blocks.AIR) continue;
                boolean hasTile = block.hasTileEntity(state);
                if (!hasTile && state.getRenderType() == EnumBlockRenderType.MODEL
                        && state.isFullCube() && state.isOpaqueCube()) {
                    // The mask only needs alpha. Adjacent opaque cubes in one row have a single silhouette.
                    if (!inRow || pos.getX() != endX || pos.getY() != start.getY()
                            || pos.getZ() != start.getZ()) {
                        if (inRow) addRow(start, endX);
                        start.setPos(pos);
                        inRow = true;
                    }
                    endX = pos.getX() + 1;
                    continue;
                }

                boolean special = hasTile && queueTile(mc.world, pos);
                boolean drawn = addModel(mc, pos, state, model);
                if (!drawn && !special) {
                    // Invisible blocks, enclosed liquids and modded blocks without a drawable model.
                    AxisAlignedBB box = state.getSelectedBoundingBox(mc.world, pos);
                    if (box == null) box = new AxisAlignedBB(pos);
                    addBox(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
                }
                if (model.getVertexCount() >= MAX_VERTICES) {
                    drawModels(mc);
                    model.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
                }
            }
            if (inRow) addRow(start, endX);
            drawSolids();
            drawModels(mc);
        } finally {
            ForgeHooksClient.setRenderLayer(previous);
        }

        // TESRs have their own texture bindings and may draw with Minecraft's shared tessellator.
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
        for (TileEntity tile : tiles) {
            BlockPos pos = tile.getPos();
            TileEntityRendererDispatcher.instance.render(tile, pos.getX() - camera.viewerPosX,
                    pos.getY() - camera.viewerPosY, pos.getZ() - camera.viewerPosZ, partial);
        }
        tiles.clear();
    }

    private static boolean addModel(Minecraft mc, BlockPos pos, IBlockState state, BufferBuilder buffer) {
        BlockRendererDispatcher dispatcher = mc.getBlockRendererDispatcher();
        if (state.getRenderType() == EnumBlockRenderType.LIQUID) {
            ForgeHooksClient.setRenderLayer(BlockRenderLayer.TRANSLUCENT);
            return dispatcher.renderBlock(state, pos, mc.world, buffer);
        }
        if (state.getRenderType() != EnumBlockRenderType.MODEL) return false;

        Block block = state.getBlock();
        boolean drawn = false;
        long seed = MathHelper.getPositionRandom(pos);
        for (BlockRenderLayer layer : LAYERS) {
            if (!block.canRenderInLayer(state, layer)) continue;
            ForgeHooksClient.setRenderLayer(layer);
            IBlockState actual = state.getActualState(mc.world, pos);
            IBakedModel baked = dispatcher.getModelForState(actual);
            IBlockState extended = block.getExtendedState(actual, mc.world, pos);
            // checkSides=false keeps buried targets visible. World geometry also preserves hopper facing.
            drawn |= dispatcher.getBlockModelRenderer().renderModelFlat(mc.world, baked, extended,
                    pos, buffer, false, seed);
        }
        return drawn;
    }

    private boolean queueTile(World world, BlockPos pos) {
        TileEntity tile = world.getChunk(pos).getTileEntity(pos, Chunk.EnumCreateEntityType.CHECK);
        if (tile == null || tile.isInvalid() || TileEntityRendererDispatcher.instance.getRenderer(tile) == null)
            return false;
        if (tile instanceof TileEntityChest) {
            TileEntityChest chest = (TileEntityChest) tile;
            chest.checkForAdjacentChests();
            // Only the negative half draws a double chest, including when only the other half is in range.
            if (chest.adjacentChestXNeg != null) tile = chest.adjacentChestXNeg;
            else if (chest.adjacentChestZNeg != null) tile = chest.adjacentChestZNeg;
        }
        tiles.add(tile);
        return true;
    }

    private void addRow(BlockPos start, int endX) {
        addBox(start.getX(), start.getY(), start.getZ(), endX, start.getY() + 1, start.getZ() + 1);
    }

    private void addBox(double x, double y, double z, double maxX, double maxY, double maxZ) {
        BufferBuilder buffer = solids.getBuffer();
        RenderGlobal.addChainedFilledBoxVertices(buffer, x, y, z, maxX, maxY, maxZ, 1, 1, 1, 1);
        if (buffer.getVertexCount() >= MAX_VERTICES) {
            drawSolids();
            buffer.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        }
    }

    private void drawSolids() {
        GlStateManager.disableTexture2D();
        solids.draw();
    }

    private void drawModels(Minecraft mc) {
        GlStateManager.enableTexture2D();
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        models.draw();
    }
}
