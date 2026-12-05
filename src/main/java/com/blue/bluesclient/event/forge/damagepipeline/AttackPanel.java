package com.blue.bluesclient.event.forge.damagepipeline;

import java.util.*;
import net.minecraft.entity.ai.attributes.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;

public final class AttackPanel {
    private AttackPanel() {}

    public static void record(EntityPlayer player, IAttributeInstance attribute, double value, boolean offhand) {
        if (DamageTrace.active()) {
            DamageTrace.section("ATTACK_DAMAGE");
            DamageTrace.summary("可暴击：");
            DamageTrace.line("伤害基值：" + DamageTrace.number(attribute.getBaseValue()));
            Map<UUID, String> sources = new HashMap<>();
            for (PotionEffect effect : player.getActivePotionEffects()) {
                AttributeModifier modifier = effect.getPotion().getAttributeModifierMap().get(attribute.getAttribute());
                if (modifier != null) sources.merge(modifier.getID(), effect.getPotion().getRegistryName()
                        + " " + DamageTrace.level(effect.getAmplifier() + 1), (a, b) -> a + " / " + b);
            }
            for (EntityEquipmentSlot slot : EntityEquipmentSlot.values()) {
                if (offhand && slot == EntityEquipmentSlot.MAINHAND) continue;
                ItemStack stack = player.getItemStackFromSlot(slot);
                if (stack.isEmpty()) continue;
                for (AttributeModifier modifier : stack.getAttributeModifiers(offhand && slot == EntityEquipmentSlot.OFFHAND ? EntityEquipmentSlot.MAINHAND : slot).get(attribute.getAttribute().getName())) {
                    sources.merge(modifier.getID(), slot.getName() + " " + stack.getItem().getRegistryName(),
                            (a, b) -> a + " / " + b);
                }
            }
            double running = attribute.getBaseValue();
            for (int op = 0; op <= 2; op++) {
                double stageBase = running;
                for (AttributeModifier mod : attribute.getModifiersByOperation(op)) {
                    double before = running;
                    if (op == 0) running += mod.getAmount();
                    else if (op == 1) running += stageBase * mod.getAmount();
                    else running *= 1 + mod.getAmount();
                    DamageTrace.line(sources.getOrDefault(mod.getID(), mod.getName())
                            + "：" + DamageTrace.number(before) + "->" + DamageTrace.number(running));
                }
            }
            DamageTrace.summary("合计：" + DamageTrace.number(value));
            DamageTrace.summary("不可暴击：");
        }
    }
}
