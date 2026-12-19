package com.blue.bluesclient.feat.entityglowing;

import com.blue.bluesclient.config.BCConfig;
import com.google.common.collect.ImmutableList;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.util.ResourceLocation;
import com.blue.bluesclient.feat.gui.ColorListSettings;
import com.blue.bluesclient.feat.gui.ColorListSettings.Entry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class VillagerSettings {
    private static final String LIBRARIAN = "minecraft:librarian";
    static final ColorListSettings LIST = new ColorListSettings(() -> BCConfig.HighlightVillagerList,
            VillagerSettings::professionIds, id -> new Entry(id.equals(LIBRARIAN), 15));

    public static ImmutableList<String> defaults() {
        return ImmutableList.of(LIBRARIAN + "|true|WHITE");
    }

    private static List<String> professionIds() {
        List<String> ids = new ArrayList<>();
        for (ResourceLocation id : ForgeRegistries.VILLAGER_PROFESSIONS.getKeys()) ids.add(id.toString());
        Collections.sort(ids);
        ids.remove(LIBRARIAN);
        ids.add(0, LIBRARIAN);
        return ids;
    }

    static Integer colorFor(Entity entity) {
        if (!(entity instanceof EntityVillager)) return null;
        EntityVillager villager = (EntityVillager) entity;
        Entry setting = LIST.get(villager.getProfessionForge().getRegistryName().toString());
        return setting != null && setting.active ? EliteSettings.RGB[setting.color] : null;
    }
}
