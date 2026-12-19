package com.blue.bluesclient.feat.entityglowing;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Mod.EventBusSubscriber(modid = "bluesclient", value = Side.CLIENT)
public class EntityGlowingRenderer {
    private static final Map<TextFormatting, ScorePlayerTeam> teams = new EnumMap<>(TextFormatting.class);
    private static Scoreboard scoreboard;

    private static final Map<Entity, Integer> mixedColors = new IdentityHashMap<>();

    public static int outlineColor(int original, Entity entity) {
        Integer mixed = mixedColors.get(entity);
        return mixed != null && teams.containsValue(entity.getTeam()) ? mixed : original;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        mixedColors.clear();
        World world = Minecraft.getMinecraft().world;
        Scoreboard current = world == null ? null : world.getScoreboard();
        boolean enabled = EntityGlowing.enabled();
        if (current != scoreboard || !enabled) {
            for (ScorePlayerTeam team : teams.values()) {
                if (scoreboard.getTeam(team.getName()) == team) scoreboard.removeTeam(team);
            }
            teams.clear();
            scoreboard = current;
        }
        if (!enabled || world == null) return;

        EliteSettings.LIST.refresh();
        VillagerSettings.LIST.refresh();
        Set<String> highlighted = new HashSet<>();
        for (Entity entity : world.loadedEntityList) {
            Integer rgb = EntityGlowing.getColor(entity);
            if (rgb == null) continue;
            TextFormatting color = TextFormatting.WHITE;
            boolean mixed = true;
            for (int i = 0; i < EliteSettings.RGB.length; i++) {
                if (EliteSettings.RGB[i] == rgb) {
                    color = TextFormatting.fromColorIndex(i);
                    mixed = false;
                    break;
                }
            }
            String entry = entity.getCachedUniqueIdString();
            ScorePlayerTeam existing = scoreboard.getPlayersTeam(entry);
            // Preserve teams assigned by the server or another mod.
            if (existing != null && !teams.containsValue(existing)) continue;
            ScorePlayerTeam team = teams.get(color);
            if (team == null || scoreboard.getTeam(team.getName()) != team) {
                String name = "bc_glow_" + color.getColorIndex();
                if (scoreboard.getTeam(name) != null) continue;
                team = scoreboard.createTeam(name);
                team.setPrefix(color.toString());
                team.setColor(color);
                teams.put(color, team);
            }
            if (existing != team) scoreboard.addPlayerToTeam(entry, team.getName());
            if (mixed) mixedColors.put(entity, rgb);
            highlighted.add(entry);
        }
        for (ScorePlayerTeam team : teams.values()) {
            for (String entry : new HashSet<>(team.getMembershipCollection())) {
                if (!highlighted.contains(entry) && scoreboard.getPlayersTeam(entry) == team) {
                    scoreboard.removePlayerFromTeam(entry, team);
                }
            }
        }
    }
}
