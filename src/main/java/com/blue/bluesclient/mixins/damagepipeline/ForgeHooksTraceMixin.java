package com.blue.bluesclient.mixins.damagepipeline;

import com.blue.bluesclient.event.forge.damagepipeline.DamageReport;
import com.blue.bluesclient.event.forge.damagepipeline.DamageTrace;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ForgeHooks.class, remap = false)
public abstract class ForgeHooksTraceMixin {
    // Forge returns zero on cancellation, even when the event still carries its original amount.
    @WrapMethod(method = "onLivingHurt")
    private static float blues$hurt(EntityLivingBase target, DamageSource source, float input, Operation<Float> original) {
        if (!DamageTrace.targets(target)) return original.call(target, source, input);
        DamageReport report = DamageTrace.report();
        report.event("LivingHurtEvent");
        float result = original.call(target, source, input);
        report.endEvent(input, Math.max(0F, result));
        return result;
    }

    @WrapMethod(method = "onLivingDamage")
    private static float blues$damage(EntityLivingBase target, DamageSource source, float input, Operation<Float> original) {
        if (!DamageTrace.targets(target)) return original.call(target, source, input);
        DamageReport report = DamageTrace.report();
        report.event("LivingDamageEvent");
        float result = original.call(target, source, input);
        report.endEvent(input, result);
        return result;
    }

    @ModifyReturnValue(method = {"onLivingAttack", "onPlayerAttack"}, at = @At("RETURN"))
    private static boolean blues$onAttack(boolean result, EntityLivingBase target, DamageSource source, float input) {
        if (!result && DamageTrace.targets(target)) DamageTrace.report().rejected("LivingAttackEvent");
        return result;
    }

    @ModifyReturnValue(method = "getCriticalHit", at = @At("RETURN"))
    private static CriticalHitEvent blues$critical(CriticalHitEvent result, EntityPlayer player, Entity target,
                                                   boolean vanillaCritical, float modifier) {
        if (DamageTrace.targets(target)) DamageTrace.report().vanillaCritical(result == null ? 1F : result.getDamageModifier());
        return result;
    }
}
