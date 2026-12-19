package com.blue.bluesclient.feat.blockesp.glow;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.opengl.GL11;

import java.util.Map;

/** Vanilla selection boxes share a line strip, including boxes of different colours. */
public final class ContainerOutlineRenderer {
    private static final int MAX_VERTICES = 65536;

    private ContainerOutlineRenderer() {}

    public static void render(Map<Integer, BlockBatch> batches, float opacity) {
        Minecraft mc = Minecraft.getMinecraft();
        RenderManager camera = mc.getRenderManager();
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        float previousWidth = GL11.glGetFloat(GL11.GL_LINE_WIDTH);
        try (EspRenderState ignored = new EspRenderState()) {
            GlStateManager.disableTexture2D();
            GlStateManager.disableAlpha();
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                    GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.glLineWidth(3F);
            buffer.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);
            try {
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                for (Map.Entry<Integer, BlockBatch> entry : batches.entrySet()) {
                    int rgb = entry.getKey();
                    float red = (rgb >> 16 & 255) / 255F;
                    float green = (rgb >> 8 & 255) / 255F;
                    float blue = (rgb & 255) / 255F;
                    BlockBatch batch = entry.getValue();
                    for (int i = 0; i < batch.size(); i++) {
                        batch.read(i, pos);
                        AxisAlignedBB box = mc.world.getBlockState(pos).getSelectedBoundingBox(mc.world, pos);
                        if (box == null) box = new AxisAlignedBB(pos);
                        // The first/last vertices have zero alpha, so strips can be concatenated.
                        RenderGlobal.drawBoundingBox(buffer,
                                box.minX - camera.viewerPosX - .002, box.minY - camera.viewerPosY - .002,
                                box.minZ - camera.viewerPosZ - .002, box.maxX - camera.viewerPosX + .002,
                                box.maxY - camera.viewerPosY + .002, box.maxZ - camera.viewerPosZ + .002,
                                red, green, blue, opacity);
                        if (buffer.getVertexCount() >= MAX_VERTICES) {
                            tessellator.draw();
                            buffer.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);
                        }
                    }
                }
            } finally {
                tessellator.draw();
            }
        } finally {
            GlStateManager.glLineWidth(previousWidth);
        }
    }
}
