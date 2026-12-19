package com.blue.bluesclient.feat.blockesp.glow;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.util.math.BlockPos;

/** Reusable per-colour coordinates, copied immediately so callers can pass a mutable cursor. */
public final class BlockBatch {
    private final IntArrayList coordinates = new IntArrayList();

    public void add(BlockPos pos) {
        coordinates.add(pos.getX());
        coordinates.add(pos.getY());
        coordinates.add(pos.getZ());
    }

    public void read(int index, BlockPos.MutableBlockPos out) {
        int offset = index * 3;
        out.setPos(coordinates.getInt(offset), coordinates.getInt(offset + 1), coordinates.getInt(offset + 2));
    }

    public int size() {
        return coordinates.size() / 3;
    }

    public boolean isEmpty() {
        return coordinates.isEmpty();
    }

    public void clear() {
        coordinates.clear();
    }
}
