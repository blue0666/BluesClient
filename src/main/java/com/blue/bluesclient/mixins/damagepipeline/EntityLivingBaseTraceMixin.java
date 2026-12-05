package com.blue.bluesclient.mixins.damagepipeline;

import com.blue.bluesclient.event.forge.damagepipeline.DamageTrace;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.entity.ai.attributes.*;
@Mixin(EntityLivingBase.class)
public abstract class EntityLivingBaseTraceMixin {
    @WrapOperation(method = "applyPotionDamageCalculations", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/CombatRules;getDamageAfterMagicAbsorb(FF)F"))
    private float blues$protection(float damage, float protection, Operation<Float> original) {
        float result = original.call(damage, protection);
        if (DamageTrace.showReduction(damage, result)) DamageTrace.line("保护附魔 " + DamageTrace.number(protection) + "：" + DamageTrace.number(damage) + "->" + DamageTrace.number(result));
        return result;
    }

    @WrapOperation(method = "attackEntityFrom", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;damageEntity(Lnet/minecraft/util/DamageSource;F)V"))
    private void blues$accepted(EntityLivingBase target, DamageSource source, float amount, Operation<Void> original,
                                 @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) float incoming) {
        if (DamageTrace.active()) {
            DamageTrace.line("无敌帧结算：" + DamageTrace.number(incoming) + "->" + DamageTrace.number(amount));
            DamageTrace.summary("damageEntity：" + DamageTrace.number(amount));
        }
        original.call(target, source, amount);
    }

    @WrapOperation(method = "attackEntityFrom", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;canBlockDamageSource(Lnet/minecraft/util/DamageSource;)Z"))
    private boolean blues$shield(EntityLivingBase target, DamageSource source, Operation<Boolean> original) {
        boolean blocked = original.call(target, source);
        if (blocked && DamageTrace.active()) DamageTrace.line("shield blocked");
        return blocked;
    }
    @WrapMethod(method = "attackEntityFrom")
    private boolean blues$hit(DamageSource source, float amount, Operation<Boolean> original) {
        EntityLivingBase target = (EntityLivingBase)(Object)this;
        if (target instanceof EntityPlayer) return original.call(source, amount);
        try (DamageTrace trace = DamageTrace.begin(source.getTrueSource(), target, source.getDamageType())) {
            if (DamageTrace.active()) DamageTrace.summary("attackEntityFrom：" + DamageTrace.number(amount));
            boolean result = original.call(source, amount);
            return result;
        }
    }
    @WrapMethod(method = "applyArmorCalculations")
    private float blues$armor(DamageSource source, float input, Operation<Float> original) {
        float result = original.call(source, input);
        if (DamageTrace.showReduction(input, result)) DamageTrace.line("护甲减伤：" + DamageTrace.number(input) + "->" + DamageTrace.number(result));
        return result;
    }

    @Inject(method = "applyPotionDamageCalculations", at = @At("HEAD"))
    private void blues$beforeResistance(DamageSource source, float damage,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Float> ci,
            @Share("resistanceInput") LocalFloatRef input) {
        input.set(damage);
    }

    // The first store back to the damage argument is the resistance calculation.
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "applyPotionDamageCalculations",
            at = @At(value = "STORE", ordinal = 0), index = 2)
    private float blues$resistance(float result, @Share("resistanceInput") LocalFloatRef input) {
        if (DamageTrace.showReduction(input.get(), Math.max(0F, result))) DamageTrace.line("Buff类减伤（抗性提升）：" + DamageTrace.number(input.get())
                + "->" + DamageTrace.number(Math.max(0F, result)));
        return result;
    }
    @WrapOperation(method = "damageEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;setHealth(F)V"))
    private void blues$Health(EntityLivingBase target, float value, Operation<Void> original) {
        float before = target.getHealth();
        original.call(target, value);
        if (DamageTrace.active()) DamageTrace.line("血量变化：" + DamageTrace.number(before) + "->" + DamageTrace.number(target.getHealth()));
    }
    @Inject(method = "damageEntity", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/entity/EntityLivingBase;getAbsorptionAmount()F"))
    private void blues$beforeAbsorption(DamageSource source, float damage, CallbackInfo ci,
                                        @Share("absorptionInput") LocalFloatRef input) {
        input.set(damage);
    }
    @WrapOperation(method = "damageEntity", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F", remap = false))
    private float blues$absorption(float remainder, float zero, Operation<Float> original,
                                  @Share("absorptionInput") LocalFloatRef damage) {
        float result = original.call(remainder, zero);
        if (DamageTrace.showReduction(damage.get(), result)) DamageTrace.line("伤害吸收：" + DamageTrace.number(damage.get()) + "->" + DamageTrace.number(result));
        return result;
    }
}
