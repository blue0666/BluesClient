package com.blue.bluesclient.feat.blockesp.glow;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.client.shader.ShaderGroup;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import java.io.IOException;
import java.nio.IntBuffer;
import java.util.Map;

/** Draw same-colour targets together, then use Minecraft's entity outline and blur. */
public final class ContainerGlowRenderer {
    private static final IntBuffer VIEWPORT = BufferUtils.createIntBuffer(16);
    private static BlockMaskBatch batch;
    private static Framebuffer mask;
    private static ShaderGroup outline;
    private static int program, silhouetteUniform, colorUniform, opacityUniform;
    private static boolean failed;

    private ContainerGlowRenderer() {}

    public static void release() {
        if (outline != null || mask != null) {
            int destination = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
            if (outline != null) outline.deleteShaderGroup();
            if (mask != null) mask.deleteFramebuffer();
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, destination);
        }
        if (program != 0) GL20.glDeleteProgram(program);
        outline = null;
        mask = null;
        batch = null;
        program = 0;
        failed = false;
    }

    public static boolean render(float partial, Map<Integer, BlockBatch> batches, float opacity) {
        if (failed || !OpenGlHelper.isFramebufferEnabled() || !GLContext.getCapabilities().OpenGL20) return false;
        Minecraft mc = Minecraft.getMinecraft();
        Framebuffer scene = mc.getFramebuffer();
        if (scene.framebufferWidth <= 0 || scene.framebufferHeight <= 0) return true;
        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int destination = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        GL11.glGetInteger(GL11.GL_VIEWPORT, VIEWPORT);
        try (EspRenderState ignored = new EspRenderState()) {
            GL20.glUseProgram(0);
            prepare(mc, scene);
            for (Map.Entry<Integer, BlockBatch> entry : batches.entrySet()) {
                if (entry.getValue().isEmpty()) continue;
                GlStateManager.depthMask(true);
                mask.framebufferClear();
                mask.bindFramebuffer(true);
                GlStateManager.enableDepth();
                GlStateManager.depthFunc(GL11.GL_LEQUAL);
                GlStateManager.enableAlpha();
                GlStateManager.alphaFunc(GL11.GL_GREATER, .1F);
                GlStateManager.disableBlend();
                GlStateManager.color(1, 1, 1, 1);
                batch.draw(mc, entry.getValue(), partial);
                drawOutline(entry.getKey(), opacity, partial, destination);
            }
            return true;
        } catch (IOException | RuntimeException e) {
            // A shader pack or modded model may not support this path. Keep the outline mode usable.
            failed = true;
            batch = null;
            LogManager.getLogger("BluesClient").warn("Container glow unavailable, falling back to boxes", e);
            return false;
        } finally {
            GL20.glUseProgram(previousProgram);
            bindDestination(destination);
        }
    }

    private static void prepare(Minecraft mc, Framebuffer scene) throws IOException {
        if (program == 0) {
            program = makeProgram();
            silhouetteUniform = GL20.glGetUniformLocation(program, "silhouette");
            colorUniform = GL20.glGetUniformLocation(program, "outlineColor");
            opacityUniform = GL20.glGetUniformLocation(program, "opacity");
            batch = new BlockMaskBatch();
        }
        if (outline == null) {
            outline = new ShaderGroup(mc.getTextureManager(), mc.getResourceManager(), scene,
                    new ResourceLocation("shaders/post/entity_outline.json"));
        }
        int width = scene.framebufferWidth, height = scene.framebufferHeight;
        if (mask == null || mask.framebufferWidth != width || mask.framebufferHeight != height) {
            if (mask != null) mask.deleteFramebuffer();
            mask = new Framebuffer(width, height, true);
            mask.setFramebufferColor(0, 0, 0, 0);
            outline.createBindFramebuffers(width, height);
        }
    }

    private static void drawOutline(int rgb, float opacity, float partial, int destination) {
        // Each colour gets an independent silhouette so overlapping warnings remain visible.
        Framebuffer target = outline.getFramebufferRaw("final");
        target.bindFramebuffer(true);
        GlStateManager.disableCull();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableAlpha();
        GlStateManager.disableBlend();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        mask.bindFramebufferTexture();
        GL20.glUseProgram(program);
        GL20.glUniform1i(silhouetteUniform, 1);
        GL20.glUniform3f(colorUniform, (rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F);
        drawQuad();
        GL20.glUseProgram(0);
        GlStateManager.depthMask(true);
        outline.render(partial);

        bindDestination(destination);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.disableDepth();
        GlStateManager.disableCull();
        GlStateManager.depthMask(false);
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
        target.bindFramebufferTexture();
        GL20.glUseProgram(program);
        GL20.glUniform1i(silhouetteUniform, 0);
        GL20.glUniform1f(opacityUniform, opacity);
        drawQuad();
        GL20.glUseProgram(0);
    }

    private static void bindDestination(int destination) {
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, destination);
        GlStateManager.viewport(VIEWPORT.get(0), VIEWPORT.get(1), VIEWPORT.get(2), VIEWPORT.get(3));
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
            throw ex;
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
