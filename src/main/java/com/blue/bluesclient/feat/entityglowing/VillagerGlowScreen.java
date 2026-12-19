package com.blue.bluesclient.feat.entityglowing;

import com.blue.bluesclient.feat.gui.ColorListScreen;
import com.blue.bluesclient.mixins.mobsglowing.VillagerProfessionAccessor;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerProfession;
import net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerCareer;

import java.util.StringJoiner;

public final class VillagerGlowScreen extends ColorListScreen {
    public VillagerGlowScreen(GuiScreen parent) {
        super(parent, VillagerSettings.LIST);
    }

    @Override
    protected String name(String key) {
        if ("minecraft:smith".equals(key)) return "Blacksmith";
        String path = key.substring(key.indexOf(':') + 1);
        StringJoiner title = new StringJoiner(" ");
        for (String word : path.split("[_/.-]+")) {
            if (!word.isEmpty()) title.add(Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }
        return title.toString();
    }

    @Override
    protected String nameTooltip(String key) {
        VillagerProfession profession = ForgeRegistries.VILLAGER_PROFESSIONS.getValue(new ResourceLocation(key));
        if (profession == null) return "";
        StringJoiner names = new StringJoiner(";");
        for (VillagerCareer career : ((VillagerProfessionAccessor) profession).bluesclient$getCareers()) {
            String id = career.getName();
            String translation = "entity.Villager." + id;
            names.add(I18n.hasKey(translation) ? I18n.format(translation) : id);
        }
        return names.toString();
    }
}
