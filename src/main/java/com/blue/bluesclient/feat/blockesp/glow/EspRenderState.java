package com.blue.bluesclient.feat.blockesp.glow;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

/** Restore through GlStateManager so its cached state stays in sync with OpenGL. */
final class EspRenderState implements AutoCloseable {
    private static final FloatBuffer COLOR = BufferUtils.createFloatBuffer(16);
    private static final FloatBuffer CLEAR_COLOR = BufferUtils.createFloatBuffer(16);
    private static final ByteBuffer COLOR_MASK = BufferUtils.createByteBuffer(16);
    private final int matrixMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
    private final boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
    private final boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
    private final int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
    private final double clearDepth = GL11.glGetDouble(GL11.GL_DEPTH_CLEAR_VALUE);
    private final boolean alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
    private final int alphaFunc = GL11.glGetInteger(GL11.GL_ALPHA_TEST_FUNC);
    private final float alphaRef = GL11.glGetFloat(GL11.GL_ALPHA_TEST_REF);
    private final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
    private final boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
    private final boolean rescale = GL11.glIsEnabled(GL12.GL_RESCALE_NORMAL);
    private final boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
    private final boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
    private final boolean colorMaterial = GL11.glIsEnabled(GL11.GL_COLOR_MATERIAL);
    private final int srcRGB = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
    private final int dstRGB = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
    private final int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
    private final int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
    private final int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
    private final int texture;
    private final boolean textured;

    EspRenderState() {
        GL11.glGetFloat(GL11.GL_CURRENT_COLOR, COLOR);
        GL11.glGetFloat(GL11.GL_COLOR_CLEAR_VALUE, CLEAR_COLOR);
        GL11.glGetBoolean(GL11.GL_COLOR_WRITEMASK, COLOR_MASK);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        textured = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GlStateManager.color(1, 1, 1, 1);
    }

    @Override
    public void close() {
        GlStateManager.depthMask(depthWrite);
        GlStateManager.depthFunc(depthFunc);
        GlStateManager.clearDepth(clearDepth);
        GlStateManager.alphaFunc(alphaFunc, alphaRef);
        if (depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
        if (alpha) GlStateManager.enableAlpha(); else GlStateManager.disableAlpha();
        if (cull) GlStateManager.enableCull(); else GlStateManager.disableCull();
        if (rescale) GlStateManager.enableRescaleNormal(); else GlStateManager.disableRescaleNormal();
        if (lighting) GlStateManager.enableLighting(); else GlStateManager.disableLighting();
        if (fog) GlStateManager.enableFog(); else GlStateManager.disableFog();
        if (colorMaterial) GlStateManager.enableColorMaterial(); else GlStateManager.disableColorMaterial();
        GlStateManager.tryBlendFuncSeparate(srcRGB, dstRGB, srcAlpha, dstAlpha);
        if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.bindTexture(texture);
        if (textured) GlStateManager.enableTexture2D(); else GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(activeTexture);
        GlStateManager.color(COLOR.get(0), COLOR.get(1), COLOR.get(2), COLOR.get(3));
        GlStateManager.colorMask(COLOR_MASK.get(0) != 0, COLOR_MASK.get(1) != 0,
                COLOR_MASK.get(2) != 0, COLOR_MASK.get(3) != 0);
        GlStateManager.clearColor(CLEAR_COLOR.get(0), CLEAR_COLOR.get(1), CLEAR_COLOR.get(2), CLEAR_COLOR.get(3));
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(matrixMode);
    }
}
