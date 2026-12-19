package com.blue.bluesclient.feat.blockesp;

import com.blue.bluesclient.config.BCConfig;
import fi.dy.masa.malilib.config.options.ConfigBoolean;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.*;
import java.util.function.Supplier;

/** Rules run in registration order. The first matching colour wins. */
final class BlockEspRules {
    static final int NONE = -1;
    private static final List<Rule> RULES = new ArrayList<>();
    private static final List<Rule> active = new ArrayList<>();
    private static Set<Block> ordinary = Collections.emptySet();
    private static boolean scanTiles;

    @FunctionalInterface
    private interface ColorRule {
        int color(World world, BlockPos pos, Block block, TileEntity tile);
    }

    // Rules without a block list only inspect loaded tile entities.
    private static void register(ConfigBoolean toggle, ColorRule color) {
        register(toggle, null, color);
    }

    private static void register(ConfigBoolean toggle, Supplier<List<String>> blocks, ColorRule color) {
        RULES.add(new Rule(toggle, blocks, color));
    }

    static {
        register(BCConfig.WitherSpawnerEsp, spawner("minecraft:wither", 0xFFFF00));
        register(BCConfig.GorgonSpawnerEsp, spawner("iceandfire:gorgon", 0xFF0000));
        register(BCConfig.ElderGuardianSpawnerEsp, spawner("minecraft:elder_guardian", 0xFFFF00));
        register(BCConfig.TileEntityEsp, () -> BCConfig.TileEntityEspList.getStrings(),
                (world, pos, block, tile) -> tile != null && BCConfig.TileEntityEspSkipOpened.getBooleanValue()
                        && BlockEspStore.isOpenedContainer(world, pos) ? NONE : 0xFFFFFF);
    }

    private static ColorRule spawner(String id, int rgb) {
        ResourceLocation target = new ResourceLocation(id);
        return (world, pos, block, tile) -> {
            if (!(tile instanceof TileEntityMobSpawner)) return NONE;
            Entity mob = ((TileEntityMobSpawner) tile).getSpawnerBaseLogic().getCachedEntity();
            return mob != null && target.equals(EntityList.getKey(mob)) ? rgb : NONE;
        };
    }

    /** Resolve registry names only on a world, toggle or list change. */
    static void refresh(boolean newWorld) {
        boolean changed = newWorld;
        for (Rule rule : RULES) changed |= rule.refresh(newWorld);
        if (!changed) return;

        active.clear();
        scanTiles = false;
        Set<Block> blocks = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Rule rule : RULES) {
            if (!rule.enabled) continue;
            active.add(rule);
            if (rule.names == null) {
                scanTiles = true;
                continue;
            }
            // A modded block may provide a tile entity only in some states.
            for (Block block : rule.filter) {
                for (IBlockState state : block.getBlockState().getValidStates()) {
                    if (block.hasTileEntity(state)) scanTiles = true;
                    else blocks.add(block);
                }
            }
        }
        if (newWorld || !ordinary.equals(blocks)) ordinary = Collections.unmodifiableSet(blocks);
    }

    static boolean needsTiles() {
        return scanTiles;
    }

    static Set<Block> ordinaryBlocks() {
        return ordinary;
    }

    static int color(World world, BlockPos pos, Block block, TileEntity tile) {
        for (int i = 0; i < active.size(); i++) {
            Rule rule = active.get(i);
            if (rule.names == null ? tile == null : !rule.filter.contains(block)) continue;
            int color = rule.color.color(world, pos, block, tile);
            if (color != NONE) return color;
        }
        return NONE;
    }

    private static final class Rule {
        final ConfigBoolean toggle;
        final Supplier<List<String>> names;
        final ColorRule color;
        final Set<Block> filter = Collections.newSetFromMap(new IdentityHashMap<>());
        boolean enabled;
        List<String> previous = Collections.emptyList();

        Rule(ConfigBoolean toggle, Supplier<List<String>> names, ColorRule color) {
            this.toggle = toggle;
            this.names = names;
            this.color = color;
        }

        boolean refresh(boolean newWorld) {
            boolean on = toggle.getBooleanValue();
            List<String> ids = on && names != null ? names.get() : Collections.emptyList();
            if (!newWorld && on == enabled && previous.equals(ids)) return false;
            enabled = on;
            previous = new ArrayList<>(ids);
            filter.clear();
            for (String id : ids) {
                if (id == null || id.trim().isEmpty()) continue;
                Block block = Block.REGISTRY.getObject(new ResourceLocation(id.trim()));
                // The defaulted registry also returns AIR for unknown names.
                if (block != null && block != Blocks.AIR) filter.add(block);
            }
            return true;
        }
    }

    private BlockEspRules() {}
}
