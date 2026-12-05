package com.blue.bluesclient.feat.blockesp.glow;

import com.blue.bluesclient.config.BCConfig;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.client.shader.ShaderGroup;
import net.minecraft.util.ResourceLocation;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.BlockPos;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.util.List;

/** Render container silhouettes with their own depth buffer, then composite their outer edges. */
public final class ContainerGlowRenderer {
    private static Framebuffer mask;
    private static ShaderGroup outline;
    private static int outlineWidth, outlineHeight;
    private static int program;
    private static boolean failed;

    private ContainerGlowRenderer() {}

    public static void release() {
        if (outline != null) {
            outline.deleteShaderGroup();
            outline = null;
            outlineWidth = outlineHeight = 0;
        }
        if (mask != null) {
            mask.deleteFramebuffer();
            mask = null;
            Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(true);
        }
        if (program != 0) GL20.glDeleteProgram(program);
        program = 0;
        failed = false;
    }

    public static boolean render(float partial, List<BlockPos> positions, float red, float green, float blue) {
        float opacity = BCConfig.TileEntityEspTransparency.getIntegerValue() / 100F;
        if (positions.isEmpty() || opacity <= 0) return true;
        if (failed || !OpenGlHelper.isFramebufferEnabled() || !org.lwjgl.opengl.GLContext.getCapabilities().OpenGL20) return false;
        Minecraft mc = Minecraft.getMinecraft();
        Framebuffer scene = mc.getFramebuffer();
        int width = scene.framebufferWidth, height = scene.framebufferHeight;
        if (width <= 0 || height <= 0 || mc.world == null) return true;
        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        if (program == 0) program = makeProgram();
        if (program == 0) return false;
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int activeTexture = GL11.glGetInteger(org.lwjgl.opengl.GL13.GL_ACTIVE_TEXTURE);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        boolean textured = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        int srcRGB = GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_RGB);
        int dstRGB = GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_ALPHA);
        int dstAlpha = GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_ALPHA);
        GlStateManager.pushMatrix();
        try {
            if (mask == null || mask.framebufferWidth != width || mask.framebufferHeight != height) {
                if (mask != null) mask.deleteFramebuffer();
                mask = new Framebuffer(width, height, true);
                mask.setFramebufferColor(0, 0, 0, 0);
            }
            if (outline == null) {
                try {
                    outline = new ShaderGroup(mc.getTextureManager(), mc.getResourceManager(), scene,
                            new ResourceLocation("shaders/post/entity_outline.json"));
                } catch (java.io.IOException ex) {
                    failed = true;
                    LogManager.getLogger("BluesClient").warn("Cannot load entity outline", ex);
                    return false;
                }
            }
            Framebuffer target = outline.getFramebufferRaw("final");
            if (target.framebufferWidth != width || target.framebufferHeight != height || outlineWidth != width || outlineHeight != height) {
                outline.createBindFramebuffers(width, height);
                outlineWidth = width;
                outlineHeight = height;
            }
            GlStateManager.depthMask(true);
            mask.framebufferClear();
            mask.bindFramebuffer(true);
            GlStateManager.enableDepth();
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            GlStateManager.color(1, 1, 1, 1);
            for (BlockPos pos : positions) {
                IBlockState state = mc.world.getBlockState(pos);
                double x = pos.getX() - mc.getRenderManager().viewerPosX;
                double y = pos.getY() - mc.getRenderManager().viewerPosY;
                double z = pos.getZ() - mc.getRenderManager().viewerPosZ;
                if (state.getRenderType() == EnumBlockRenderType.MODEL) {
                    mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
                    GlStateManager.pushMatrix();
                    try {
                        GlStateManager.translate(x, y, z);
                        IBlockState actual = state.getActualState(mc.world, pos);
                        BlockRendererDispatcher dispatcher = mc.getBlockRendererDispatcher();
                        // Draw world-oriented quads. renderBlockBrightness adds a 90-degree display rotation.
                        dispatcher.getBlockModelRenderer().renderModelBrightnessColor(actual,
                                dispatcher.getModelForState(actual), 1F, 1F, 1F, 1F);
                    } finally {
                        GlStateManager.popMatrix();
                    }
                }
                TileEntity tile = mc.world.getTileEntity(pos);
                if (tile != null && TileEntityRendererDispatcher.instance.getRenderer(tile) != null) {
                    TileEntityRendererDispatcher.instance.render(tile, x, y, z, partial);
                }
            }
            // Vanilla expects a solid team colour in "final", not textured model colours.
            target.bindFramebuffer(true);
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableAlpha();
            GlStateManager.disableBlend();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            mask.bindFramebufferTexture();
            GL20.glUseProgram(program);
            GL20.glUniform1i(GL20.glGetUniformLocation(program, "silhouette"), 1);
            GL20.glUniform3f(GL20.glGetUniformLocation(program, "outlineColor"), red, green, blue);
            drawQuad();
            GL20.glUseProgram(0);
            GlStateManager.depthMask(true);
            outline.render(partial);
            scene.bindFramebuffer(true);
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableAlpha();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
            target.bindFramebufferTexture();
            GL20.glUseProgram(program);
            GL20.glUniform1i(GL20.glGetUniformLocation(program, "silhouette"), 0);
            GL20.glUniform1f(GL20.glGetUniformLocation(program, "opacity"), opacity);
            drawQuad();
            return true;
        } finally {
            GL20.glUseProgram(previousProgram);
            scene.bindFramebuffer(true);
            GlStateManager.depthMask(depthWrite);
            if (depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
            if (alpha) GlStateManager.enableAlpha(); else GlStateManager.disableAlpha();
            GlStateManager.tryBlendFuncSeparate(srcRGB, dstRGB, srcAlpha, dstAlpha);
            if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.bindTexture(texture);
            if (textured) GlStateManager.enableTexture2D(); else GlStateManager.disableTexture2D();
            GlStateManager.setActiveTexture(activeTexture);
            GlStateManager.color(1,1,1,1);
            GlStateManager.popMatrix();
        }
    }

    private static void drawQuad() {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(-1,-1); GL11.glVertex2f(1,-1);
        GL11.glVertex2f(1,1); GL11.glVertex2f(-1,1);
        GL11.glEnd();
    }

    private static int makeProgram() {
        int p = GL20.glCreateProgram();
        try {
            attach(p, GL20.GL_VERTEX_SHADER, "#version 120\nvarying vec2 uv; void main(){gl_Position=gl_Vertex;uv=gl_Vertex.xy*.5+.5;}");
            attach(p, GL20.GL_FRAGMENT_SHADER, "#version 120\nuniform sampler2D mask; uniform bool silhouette; uniform vec3 outlineColor; uniform float opacity; varying vec2 uv;"
                    + "void main(){vec4 c=texture2D(mask,uv); gl_FragColor=silhouette?vec4(outlineColor,c.a):vec4(c.rgb,c.a*opacity);}");
            GL20.glLinkProgram(p);
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0)
                throw new IllegalStateException(GL20.glGetProgramInfoLog(p, 2048));
            return p;
        } catch (RuntimeException ex) {
            GL20.glDeleteProgram(p);
            failed = true;
            LogManager.getLogger("BluesClient").warn("Container glow shader unavailable", ex);
            return 0;
        }
    }

    private static void attach(int p, int type, String source) {
        int shader = GL20.glCreateShader(type);
        try {
            GL20.glShaderSource(shader, source);
            GL20.glCompileShader(shader);
            if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0)
                throw new IllegalStateException(GL20.glGetShaderInfoLog(shader, 2048));
            GL20.glAttachShader(p, shader);
        } finally {
            GL20.glDeleteShader(shader);
        }
    }
}
