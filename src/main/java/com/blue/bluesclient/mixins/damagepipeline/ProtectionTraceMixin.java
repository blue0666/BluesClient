package com.blue.bluesclient.mixins.damagepipeline;

import com.blue.bluesclient.event.forge.damagepipeline.DamageTrace;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.enchantment.EnchantmentHelper$ModifierDamage")
public abstract class ProtectionTraceMixin {
    @org.spongepowered.asm.mixin.Shadow public int damageModifier;
    @WrapOperation(method = "calculateModifier", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/enchantment/Enchantment;calcModifierDamage(ILnet/minecraft/util/DamageSource;)I"))
    private int blues$protection(Enchantment enchantment, int level, DamageSource source, Operation<Integer> original) {
        int points = original.call(enchantment, level, source);
        if (points != 0 && DamageTrace.active()) {
            DamageTrace.report().protectionLine(enchantment.getRegistryName() + " " + DamageTrace.level(level)
                    + "：EPF " + damageModifier + "->" + (damageModifier + points));
        }
        return points;
    }
}
