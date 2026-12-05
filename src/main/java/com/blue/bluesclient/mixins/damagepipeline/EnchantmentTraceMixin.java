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
import net.minecraft.enchantment.Enchantment;
@Mixin(targets = "net.minecraft.enchantment.EnchantmentHelper$ModifierLiving")
public abstract class EnchantmentTraceMixin {
    @org.spongepowered.asm.mixin.Shadow public float livingModifier;
    @WrapOperation(method = "calculateModifier", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/enchantment/Enchantment;calcDamageByCreature(ILnet/minecraft/entity/EnumCreatureAttribute;)F"))
    private float blues$bonus(Enchantment ench, int level, EnumCreatureAttribute type, Operation<Float> original) {
        float value = original.call(ench, level, type);
        if (DamageTrace.active() && value != 0) DamageTrace.line(ench.getRegistryName() + " " + DamageTrace.level(level)
                + "：" + DamageTrace.number(livingModifier) + "->" + DamageTrace.number(livingModifier + value));
        return value;
    }
}
