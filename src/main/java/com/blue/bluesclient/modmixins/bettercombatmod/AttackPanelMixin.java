package com.blue.bluesclient.modmixins.bettercombatmod;

import com.blue.bluesclient.event.forge.damagepipeline.*;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;

@Pseudo
@Mixin(targets = "bettercombat.mod.util.Helpers", remap = false)
public abstract class AttackPanelMixin {
    // RLCombat 2.2.4 keeps the scaled weapon and enchantment amounts in separate slots.
    @Inject(method = "attackTargetEntityItem", at = @At(value = "NEW",
            target = "bettercombat/mod/event/RLCombatCriticalHitEvent"), require = 0)
    private static void blues$beforeCritical(CallbackInfo ci, @Local(name = "damage") float weapon,
            @Local(name = "cMod") float enchantment) {
        if (DamageTrace.active()) DamageTrace.attackTotal(weapon, enchantment);
    }

    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "attackTargetEntityItem",
            at = @At(value = "INVOKE", target = "Lbettercombat/mod/event/RLCombatCriticalHitEvent;getDamageModifier()F"), require = 0)
    private static float blues$usedMultiplier(float multiplier) {
        if (DamageTrace.active()) DamageTrace.usedCriticalMultiplier(multiplier);
        return multiplier;
    }

    @org.spongepowered.asm.mixin.injection.ModifyArg(method = "attackTargetEntityItem", index = 4, require = 0,
            at = @At(value = "INVOKE", target = "Lbettercombat/mod/event/RLCombatModifyDamageEvent$Post;<init>(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/entity/Entity;ZLnet/minecraft/item/ItemStack;FFDDDLnet/minecraft/util/DamageSource;)V"))
    private static float blues$criticalTotal(float combined) {
        if (DamageTrace.active()) DamageTrace.criticalResult(combined);
        return combined;
    }

    @WrapMethod(method = "attackTargetEntityItem(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/entity/Entity;ZDDD)V", require = 0)
    private static void blues$attack(EntityPlayer player, Entity target, boolean offhand,
                                     double x, double y, double z, Operation<Void> original) {
        try (DamageTrace trace = DamageTrace.begin(player, target, "melee")) {
            original.call(player, target, offhand, x, y, z);
        }
    }

    @WrapOperation(method = "attackTargetEntityItem", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/ai/attributes/IAttributeInstance;getAttributeValue()D", remap = true))
    private static double blues$mainhand(IAttributeInstance attribute, Operation<Double> original,
                                      @Local(argsOnly = true) EntityPlayer player) {
        double value = original.call(attribute);
        if (attribute.getAttribute() == net.minecraft.entity.SharedMonsterAttributes.ATTACK_DAMAGE)
            AttackPanel.record(player, attribute, value, false);
        return value;
    }

    @WrapOperation(method = "getOffhandDamage", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/ai/attributes/IAttributeInstance;getAttributeValue()D", remap = true))
    private static double blues$offhand(IAttributeInstance attribute, Operation<Double> original,
                                      @Local(argsOnly = true) EntityPlayer player) {
        double value = original.call(attribute);
        if (attribute.getAttribute() == net.minecraft.entity.SharedMonsterAttributes.ATTACK_DAMAGE)
            AttackPanel.record(player, attribute, value, true);
        return value;
    }
}
