package com.blue.bluesclient.feat.entityglowing;

import atomicstryker.infernalmobs.common.InfernalMobsCore;
import atomicstryker.infernalmobs.common.MobModifier;
import com.blue.bluesclient.config.BCConfig;
import com.google.common.collect.ImmutableList;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import com.blue.bluesclient.feat.gui.ColorListSettings;
import com.blue.bluesclient.feat.gui.ColorListSettings.Entry;
import net.minecraftforge.fml.common.Loader;

import java.util.Arrays;

public final class EliteSettings {
    static final String[] NAMES = ("Sticky Rust 1UP Alchemist Berserk Blastoff Bulwark Choke Cloaking Darkness Ender Exhaust Fiery Ghastly Gravity LifeSteal Ninja Poisonous Quicksand Regen Sapper Sprint Storm Vengeance Weakness Webber Wither").split(" ");
    static final int[] RGB = {0x000000,0x0000AA,0x00AA00,0x00AAAA,0xAA0000,0xAA00AA,0xFFAA00,0xAAAAAA,
            0x555555,0x5555FF,0x55FF55,0x55FFFF,0xFF5555,0xFF55FF,0xFFFF55,0xFFFFFF};
    static final ColorListSettings LIST = new ColorListSettings(() -> BCConfig.HighlightEliteMobList,
            () -> Arrays.asList(NAMES), EliteSettings::initial);

    private static Entry initial(String name) {
        if ("Sticky".equals(name)) return new Entry(true, 14);
        if ("Rust".equals(name)) return new Entry(true, 9);
        return new Entry(false, 15);
    }

    public static ImmutableList<String> defaults() {
        ImmutableList.Builder<String> list = ImmutableList.builder();
        for (String name : NAMES) list.add(initial(name).encode(name));
        return list.build();
    }

    static Integer colorFor(Entity entity) {
        if (!(entity instanceof EntityLivingBase) || !Loader.isModLoaded("infernalmobs")) return null;
        MobModifier mod = InfernalMobsCore.getMobModifiers((EntityLivingBase) entity);
        if (mod == null) return null;
        int r = 0, g = 0, b = 0, count = 0;
        for (String name : mod.getLinkedModNameUntranslated().trim().split("\\s+")) {
            Entry setting = LIST.get(name);
            if (setting == null || !setting.active) continue;
            int rgb = RGB[setting.color];
            r += rgb >> 16;
            g += rgb >> 8 & 255;
            b += rgb & 255;
            count++;
        }
        if (count == 0) return null;
        return (r / count << 16) | (g / count << 8) | (b / count);
    }
}
