package com.blue.bluesclient.feat.blockesp;

import com.blue.bluesclient.config.BCConfig;
import com.blue.bluesclient.feat.blockesp.glow.BlockBatch;
import com.blue.bluesclient.feat.blockesp.glow.ContainerGlowRenderer;
import com.blue.bluesclient.feat.blockesp.glow.ContainerOutlineRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraftforge.client.event.RenderWorldLastEvent;

import java.util.LinkedHashMap;
import java.util.Map;

/** The render thread owns the per-colour batches. Both modes use the same visibility test. */
public final class BlockEspRenderer {
    private static final Map<Integer, BlockBatch> VISIBLE = new LinkedHashMap<>();

    private BlockEspRenderer() {}

    public static void prerender(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null || !BlockEspStore.hasTargets()) {
            VISIBLE.clear();
            return;
        }
        float opacity = BCConfig.TileEntityEspTransparency.getIntegerValue() / 100F;
        if (opacity <= 0) {
            VISIBLE.clear();
            return;
        }

        RenderManager camera = mc.getRenderManager();
        Frustum frustum = new Frustum();
        frustum.setPosition(camera.viewerPosX, camera.viewerPosY, camera.viewerPosZ);
        VISIBLE.values().forEach(BlockBatch::clear);
        BlockEspStore.collectVisible(frustum, VISIBLE);
        if (VISIBLE.values().stream().allMatch(BlockBatch::isEmpty)) return;

        if (BCConfig.TileEntityEspMode.getOptionListValue() == TileEntityEspMode.GLOW
                && ContainerGlowRenderer.render(event.getPartialTicks(), VISIBLE, opacity)) return;
        ContainerOutlineRenderer.render(VISIBLE, opacity);
    }

    public static void release() {
        VISIBLE.clear();
        ContainerGlowRenderer.release();
    }
}
