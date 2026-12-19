package com.blue.bluesclient.feat.entityglowing;

import com.blue.bluesclient.config.BCConfig;
import fi.dy.masa.malilib.config.options.ConfigBoolean;
import net.minecraft.entity.Entity;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

public class EntityGlowing {
    private static final Map<ConfigBoolean, Function<Entity, Integer>> RULES = new LinkedHashMap<>();

    private static void register(ConfigBoolean toggle, Function<Entity, Integer> rule) {
        RULES.put(toggle, rule);
    }

    static {
        register(BCConfig.BlockFakeLibrarianTrade, entity ->
                com.blue.bluesclient.feat.blockfakevillager.FakeVillagerHandler.isTrapVillager(entity) ? 0xFF5555 : null);
        register(BCConfig.HighlightVillager, VillagerSettings::colorFor);
        register(BCConfig.HighlightEliteMob, EliteSettings::colorFor);
    }

    static boolean enabled() {
        return RULES.keySet().stream().anyMatch(ConfigBoolean::getBooleanValue);
    }

    public static boolean shouldGlow(Entity entity) {
        return getColor(entity) != null;
    }

    static Integer getColor(Entity entity) {
        for (Map.Entry<ConfigBoolean, Function<Entity, Integer>> entry : RULES.entrySet()) {
            if (entry.getKey().getBooleanValue()) {
                Integer color = entry.getValue().apply(entity);
                if (color != null) return color;
            }
        }
        return null;
    }
}
