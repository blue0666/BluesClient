package com.blue.bluesclient.feat.blockesp;

import com.blue.bluesclient.mixins.blockesp.BlockStateContainerAccessor;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BitArray;
import net.minecraft.world.chunk.BlockStateContainer;
import net.minecraft.world.chunk.BlockStatePaletteHashMap;
import net.minecraft.world.chunk.BlockStatePaletteLinear;
import net.minecraft.world.chunk.IBlockStatePalette;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import java.util.BitSet;
import java.util.Set;
import java.util.function.IntPredicate;

/** Capture on the client thread. Only detached data is reachable from the worker. */
@FunctionalInterface
interface SectionSnapshot {
    int SIZE = 16 * 16 * 16;
    SectionSnapshot EMPTY = BitSet::new;

    /** Each set bit is a local (y << 8 | z << 4 | x) index. The caller owns the result. */
    BitSet scan();

    static SectionSnapshot capture(ExtendedBlockStorage section, Set<Block> targets) {
        if (section == null || section.isEmpty() || targets.isEmpty()) return EMPTY;

        BlockStateContainer data = section.getData();
        if (section.getClass() == ExtendedBlockStorage.class && data instanceof BlockStateContainerAccessor
                && data.getClass() == BlockStateContainer.class) {
            BlockStateContainerAccessor access = (BlockStateContainerAccessor) data;
            IBlockStatePalette palette = access.bluesclient$getPalette();
            BitArray storage = access.bluesclient$getStorage();
            int bits = access.bluesclient$getBits();
            if (palette != null && storage != null && storage.getClass() == BitArray.class
                    && (palette.getClass() == BlockStatePaletteLinear.class
                    || palette.getClass() == BlockStatePaletteHashMap.class)
                    && bits >= 4 && bits <= 8 && storage.size() == SIZE
                    && storage.getBackingLongArray().length == SIZE * bits / Long.SIZE) {
                return packed(storage, bits, id -> {
                    // idFor would add missing states and could resize this live section.
                    IBlockState state = palette.getBlockState(id);
                    return state != null && targets.contains(state.getBlock());
                });
            }
        }

        // Global IDs may be sparse. Custom containers may also use another layout.
        // Resolve these on the client thread, within the same per-tick capture budget.
        BitSet matches = new BitSet();
        for (int i = 0; i < SIZE; i++) {
            IBlockState state = section.get(i & 15, i >>> 8, (i >>> 4) & 15);
            if (targets.contains(state.getBlock())) matches.set(i);
        }
        return matches.isEmpty() ? EMPTY : () -> (BitSet) matches.clone();
    }

    static SectionSnapshot packed(BitArray storage, int bits, IntPredicate isTarget) {
        // A local palette has at most 256 entries. Check every slot, including past holes.
        int capacity = 1 << bits;
        boolean[] selected = null;
        for (int id = 0; id < capacity; id++) {
            if (isTarget.test(id)) {
                if (selected == null) selected = new boolean[capacity];
                selected[id] = true;
            }
        }
        if (selected == null) return EMPTY;

        // Use the game's own packed reader, including entries spanning two longs in 1.12.
        BitArray copy = new BitArray(bits, SIZE);
        long[] words = storage.getBackingLongArray();
        System.arraycopy(words, 0, copy.getBackingLongArray(), 0, words.length);
        boolean[] table = selected;
        return () -> {
            BitSet matches = new BitSet();
            for (int i = 0; i < SIZE; i++) {
                if (table[copy.getAt(i)]) matches.set(i);
            }
            return matches;
        };
    }
}
