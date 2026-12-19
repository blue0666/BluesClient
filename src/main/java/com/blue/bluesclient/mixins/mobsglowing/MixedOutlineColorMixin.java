package com.blue.bluesclient.mixins.mobsglowing;

import com.blue.bluesclient.feat.entityglowing.EntityGlowingRenderer;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Render.class)
public class MixedOutlineColorMixin {
    @ModifyReturnValue(method = "getTeamColor", at = @At("RETURN"))
    private int bluesclient$mixedOutline(int original, Entity entity) {
        return EntityGlowingRenderer.outlineColor(original, entity);
    }
}
