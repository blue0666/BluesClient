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
import com.blue.bluesclient.event.forge.damagepipeline.AttackPanel;
@Mixin(EntityPlayer.class)
public abstract class EntityPlayerTraceMixin {
    @WrapMethod(method = "attackEntityFrom")
    private boolean blues$hit(DamageSource source, float amount, Operation<Boolean> original) {
        EntityLivingBase target = (EntityLivingBase)(Object)this;
        
        try (DamageTrace trace = DamageTrace.begin(source.getTrueSource(), target, source.getDamageType())) {
            if (DamageTrace.active()) DamageTrace.summary("attackEntityFrom：" + DamageTrace.number(amount));
            boolean result = original.call(source, amount);
            return result;
        }
    }
    @WrapMethod(method = "attackTargetEntityWithCurrentItem")
    private void blues$attack(Entity target, Operation<Void> original) {
        try (DamageTrace trace = DamageTrace.begin((EntityPlayer)(Object)this, target, "melee")) {
            original.call(target);
        }
    }

    @WrapOperation(method = "damageEntity", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraftforge/common/ISpecialArmor$ArmorProperties;applyArmor(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/util/NonNullList;Lnet/minecraft/util/DamageSource;D)F"))
    private float blues$armor(EntityLivingBase target, net.minecraft.util.NonNullList<?> armor,
                              DamageSource source, double amount, Operation<Float> original) {
        float result = original.call(target, armor, source, amount);
        if (DamageTrace.showReduction(amount, result)) DamageTrace.line("护甲减伤：" + DamageTrace.number(amount) + "->" + DamageTrace.number(result));
        return result;
    }

    @WrapOperation(method = "attackTargetEntityWithCurrentItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/ai/attributes/IAttributeInstance;getAttributeValue()D"))
    private double blues$panel(IAttributeInstance attribute, Operation<Double> original) {
        double value = original.call(attribute);
        AttackPanel.record((EntityPlayer)(Object)this, attribute, value, false);
        return value;
    }

    @WrapOperation(method = "attackTargetEntityWithCurrentItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/EntityPlayer;getCooledAttackStrength(F)F"))
    private float blues$cooldown(EntityPlayer player, float partial, Operation<Float> original) {
        float value = original.call(player, partial);
        if (DamageTrace.active()) DamageTrace.line("cooldown = " + DamageTrace.number(value));
        return value;
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = "attackTargetEntityWithCurrentItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;resetCooldown()V"))
    private void blues$scaled(Entity target, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci,
                              @com.llamalad7.mixinextras.sugar.Local(ordinal = 0) float base,
                              @com.llamalad7.mixinextras.sugar.Local(ordinal = 1) float enchantment) {
        if (DamageTrace.active()) {
            DamageTrace.attackTotal(base, enchantment);
        }
    }
    @WrapOperation(method = "damageEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/EntityPlayer;setHealth(F)V"))
    private void blues$Health(EntityPlayer target, float value, Operation<Void> original) {
        float before = target.getHealth();
        original.call(target, value);
        if (DamageTrace.active()) DamageTrace.line("血量变化：" + DamageTrace.number(before) + "->" + DamageTrace.number(target.getHealth()));
    }
    @Inject(method = "damageEntity", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/entity/player/EntityPlayer;getAbsorptionAmount()F"))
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
