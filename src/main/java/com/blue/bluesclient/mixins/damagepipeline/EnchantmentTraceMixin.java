package com.blue.bluesclient.mixins.damagepipeline;

import com.blue.bluesclient.event.forge.damagepipeline.DamageTrace;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EnumCreatureAttribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.enchantment.EnchantmentHelper$ModifierLiving")
public abstract class EnchantmentTraceMixin {
    @Shadow public float livingModifier;

    @WrapOperation(method = "calculateModifier", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/enchantment/Enchantment;calcDamageByCreature(ILnet/minecraft/entity/EnumCreatureAttribute;)F"))
    private float blues$bonus(Enchantment ench, int level, EnumCreatureAttribute type, Operation<Float> original) {
        float value = original.call(ench, level, type);
        if (DamageTrace.active() && value != 0) DamageTrace.report().bonusLine(ench.getRegistryName() + " " + DamageTrace.level(level)
                + "：" + DamageTrace.number(livingModifier) + "->" + DamageTrace.number(livingModifier + value));
        return value;
    }
}
