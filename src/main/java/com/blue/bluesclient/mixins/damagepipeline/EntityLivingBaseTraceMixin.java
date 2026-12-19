package com.blue.bluesclient.mixins.damagepipeline;

import com.blue.bluesclient.event.forge.damagepipeline.DamageTrace;
import com.blue.bluesclient.event.forge.damagepipeline.DamageReport;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;

@Mixin(EntityLivingBase.class)
public abstract class EntityLivingBaseTraceMixin {
    @WrapOperation(method = "applyPotionDamageCalculations", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/CombatRules;getDamageAfterMagicAbsorb(FF)F"))
    private float blues$protection(float damage, float protection, Operation<Float> original) {
        float result = original.call(damage, protection);
        if (DamageTrace.active()) DamageTrace.report().protectionResult(damage, result, protection);
        return result;
    }

    // A fully resisted hit returns false before either damageEntity call.
    @Inject(method = "attackEntityFrom", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, ordinal = 0,
            target = "Lnet/minecraft/entity/EntityLivingBase;lastDamage:F"))
    private void blues$iframeCheck(DamageSource source, float amount, CallbackInfoReturnable<Boolean> ci) {
        if (DamageTrace.targets((EntityLivingBase) (Object) this)) DamageTrace.report().iframe(amount);
    }

    @WrapOperation(method = "attackEntityFrom", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;damageEntity(Lnet/minecraft/util/DamageSource;F)V"))
    private void blues$accepted(EntityLivingBase target, DamageSource source, float amount, Operation<Void> original,
                                 @Local(argsOnly = true) float incoming) {
        if (!DamageTrace.targets(target)) {
            original.call(target, source, amount);
            return;
        }
        DamageReport report = DamageTrace.report();
        report.accepted(incoming, amount);
        try {
            original.call(target, source, amount);
        } finally {
            report.finishDamage();
        }
    }

    @WrapMethod(method = "attackEntityFrom")
    private boolean blues$hit(DamageSource source, float amount, Operation<Boolean> original) {
        EntityLivingBase target = (EntityLivingBase)(Object)this;
        if (target instanceof EntityPlayer) return original.call(source, amount);
        try (DamageTrace trace = DamageTrace.hit(target, source, amount)) {
            boolean result = original.call(source, amount);
            if (DamageTrace.targets(target)) DamageTrace.report().finishAttack(result);
            return result;
        }
    }

    // MixinExtras wraps the actual call, including SME's @Redirect. Its piercing
    // branch skips applyArmorCalculations, while its fallback still calls it.
    @WrapOperation(method = "damageEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;applyArmorCalculations(Lnet/minecraft/util/DamageSource;F)F"),
            require = 0)
    private float blues$armorCall(EntityLivingBase target, DamageSource source, float input, Operation<Float> original) {
        int passes = DamageTrace.armorPasses();
        float result = original.call(target, source, input);
        if (DamageTrace.armorPasses() == passes) DamageTrace.armorReduction(input, result);
        return result;
    }

    // Keep direct calls from mobs with their own damageEntity implementation.
    @WrapMethod(method = "applyArmorCalculations")
    private float blues$armor(DamageSource source, float input, Operation<Float> original) {
        float result = original.call(source, input);
        DamageTrace.armorReduction(input, result);
        return result;
    }

    @Inject(method = "applyPotionDamageCalculations", at = @At("HEAD"))
    private void blues$beforeResistance(DamageSource source, float damage,
            CallbackInfoReturnable<Float> ci,
            @Share("resistanceInput") LocalFloatRef input) {
        input.set(damage);
    }

    // The first store back to the damage argument is the resistance calculation.
    @ModifyVariable(method = "applyPotionDamageCalculations",
            at = @At(value = "STORE", ordinal = 0), index = 2)
    private float blues$resistance(float result, @Share("resistanceInput") LocalFloatRef input) {
        if (DamageTrace.showReduction(input.get(), Math.max(0F, result))) DamageTrace.line("Buff类减伤（抗性提升）：" + DamageTrace.number(input.get())
                + "->" + DamageTrace.number(Math.max(0F, result)));
        return result;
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
        if (DamageTrace.active()) DamageTrace.report().damageResult(result);
        if (DamageTrace.showReduction(damage.get(), result)) DamageTrace.line("伤害吸收：" + DamageTrace.number(damage.get()) + "->" + DamageTrace.number(result));
        return result;
    }
}
