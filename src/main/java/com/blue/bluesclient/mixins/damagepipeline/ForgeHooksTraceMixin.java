package com.blue.bluesclient.mixins.damagepipeline;

import com.blue.bluesclient.event.forge.damagepipeline.DamageTrace;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
@Mixin(value = ForgeHooks.class, remap = false)
public abstract class ForgeHooksTraceMixin {
    @ModifyReturnValue(method = "onLivingHurt", at = @At("RETURN"))
    private static float blues$onLivingHurt(float result, EntityLivingBase target, DamageSource source, float input) {
        if (DamageTrace.active()) DamageTrace.summary("合计：" + DamageTrace.number(input) + "->" + DamageTrace.number(result));
        return result;
    }
    @ModifyReturnValue(method = "onLivingDamage", at = @At("RETURN"))
    private static float blues$onLivingDamage(float result, EntityLivingBase target, DamageSource source, float input) {
        if (DamageTrace.active()) DamageTrace.summary("合计：" + DamageTrace.number(input) + "->" + DamageTrace.number(result));
        return result;
    }
    @ModifyReturnValue(method = "onLivingAttack", at = @At("RETURN"))
    private static boolean blues$onLivingAttack(boolean result, EntityLivingBase target, DamageSource source, float input) {
        if (DamageTrace.active() && !result) DamageTrace.rejected();
        return result;
    }
    @ModifyReturnValue(method = "onPlayerAttack", at = @At("RETURN"))
    private static boolean blues$onPlayerAttack(boolean result, EntityLivingBase target, DamageSource source, float input) {
        if (DamageTrace.active() && !result) DamageTrace.rejected();
        return result;
    }
    @ModifyReturnValue(method = "getCriticalHit", at = @At("RETURN"))
    private static CriticalHitEvent blues$critical(CriticalHitEvent result) {
        if (DamageTrace.active()) DamageTrace.summary("合计：× " + DamageTrace.number(result == null ? 1F : result.getDamageModifier()));
        return result;
    }

    @ModifyReturnValue(method = "onPlayerAttackTarget", at = @At("RETURN"))
    private static boolean blues$attackAllowed(boolean result) {
        if (DamageTrace.active()) DamageTrace.summary("合计：" + result);
        return result;
    }
}
